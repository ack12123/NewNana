package com.tutupai.newnana.player.import

import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.util.AtomicFile
import com.tutupai.newnana.data.AudioFormat
import com.tutupai.newnana.data.AudioMetadata
import com.tutupai.newnana.data.ImportedTrack
import com.tutupai.newnana.platform.PlatformContext
import com.tutupai.newnana.util.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID

actual fun createFileHasher(): FileHasher = Sha256Hasher()

private inline fun bestEffort(block: () -> Unit) {
    try {
        block()
    } catch (_: Exception) {
        // 释放失败不影响后续状态收敛。
    }
}

private class Sha256Hasher : FileHasher {
    override fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return buildString(digest.size * 2) {
            for (b in digest) append("%02x".format(b.toInt() and 0xFF))
        }
    }
}

actual fun createAudioMetadataReader(): AudioMetadataReader = AndroidMetadataReader()

private class AndroidMetadataReader : AudioMetadataReader {
    override suspend fun read(
        storedRef: String,
        format: AudioFormat,
    ): AudioMetadata =
        withContext(Dispatchers.IO) {
            var title: String? = null
            var artist: String? = null
            var durationMs = 0L
            var bitrate = 0
            var sampleRate = 0

            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(storedRef)
                title = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                artist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                mmr
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                    ?.let { durationMs = it }
                mmr
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                    ?.toIntOrNull()
                    ?.let { bitrate = it }
            } catch (e: Exception) {
                AppLog.w("MetaReader", "MediaMetadataRetriever 失败", e)
            } finally {
                bestEffort { mmr.release() }
            }

            try {
                val extractor = MediaExtractor()
                try {
                    extractor.setDataSource(storedRef)
                    for (i in 0 until extractor.trackCount) {
                        val fmt = extractor.getTrackFormat(i)
                        val mime = fmt.getString(MediaFormat.KEY_MIME)
                        if (mime != null && mime.startsWith("audio/")) {
                            if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            if (bitrate == 0 && fmt.containsKey(MediaFormat.KEY_BIT_RATE)) {
                                bitrate = fmt.getInteger(MediaFormat.KEY_BIT_RATE)
                            }
                            break
                        }
                    }
                } finally {
                    extractor.release()
                }
            } catch (e: Exception) {
                // 读取失败不致命，保留 MediaMetadataRetriever 已取到的元数据。
                AppLog.w("MetaReader", "MediaExtractor 失败", e)
            }

            AudioMetadata(title, artist, durationMs, bitrate, sampleRate)
        }
}

actual fun createImportedAudioStore(): ImportedAudioStore = AndroidImportedAudioStore()

internal class AndroidImportedAudioStore(
    directory: File = File(PlatformContext.appContext.filesDir, "imported_audio"),
) : ImportedAudioStore {
    private val dir =
        directory.canonicalFile.apply {
            if (!isDirectory && !mkdirs()) throw IOException("无法创建导入目录")
        }
    private val indexFile = File(dir, "index.json")
    private val atomicIndex = AtomicFile(indexFile)

    private companion object {
        val lock = Any() // 同时串行化重建的存储实例与仍在执行中的旧实例。
        const val PENDING_DELETE_SUFFIX = ".pending-delete"
    }

    override suspend fun saveAudio(
        bytes: ByteArray,
        fileName: String,
        format: AudioFormat,
    ): String =
        withContext(Dispatchers.IO) {
            val safe = fileName.replace(Regex("[^\\p{L}\\p{N}._-]"), "_")
            val target = managedFile(File(dir, "${System.currentTimeMillis()}_${UUID.randomUUID()}_$safe").absolutePath)
            try {
                target.outputStream().use { stream ->
                    stream.write(bytes)
                    stream.fd.sync()
                }
                target.absolutePath
            } catch (e: Exception) {
                if (target.exists() && !target.delete()) AppLog.e("ImportStore", "清理未写完音频失败：$target", null)
                throw e
            }
        }

    override suspend fun upsert(track: ImportedTrack) {
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val list = readIndex().toMutableList()
                list.removeAll { it.id == track.id }
                list.add(0, track)
                writeIndex(list)
            }
        }
    }

    override suspend fun all(): List<ImportedTrack> =
        withContext(Dispatchers.IO) {
            synchronized(lock) { readIndex() }
        }

    override suspend fun findByHash(hash: String): ImportedTrack? =
        withContext(Dispatchers.IO) {
            synchronized(lock) { readIndex().firstOrNull { it.contentHash == hash } }
        }

    override suspend fun delete(id: String): ImportedTrack? =
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val previous = readIndex()
                val deleted = previous.firstOrNull { it.id == id } ?: return@synchronized null
                val target = managedFile(deleted.storedRef)
                val next = previous.filterNot { it.id == id }
                // 异常或旧索引可能共用同一个存储文件，不能删掉其他条目的字节。
                if (next.any { File(it.storedRef).canonicalFile == target }) {
                    writeIndex(next)
                    return@synchronized deleted
                }
                if (target.exists() && !target.isFile) throw IOException("导入引用不是音频文件")
                val pending = managedFile(target.absolutePath + PENDING_DELETE_SUFFIX)
                if (pending.exists()) throw IOException("存在尚未恢复的删除文件")
                val moved = target.exists()
                if (moved && !target.renameTo(pending)) throw IOException("无法删除音频文件")
                var indexCommitted = false
                try {
                    writeIndex(next)
                    indexCommitted = true
                    if (moved && !pending.delete()) throw IOException("无法删除音频文件")
                    deleted
                } catch (e: Exception) {
                    // 在旧索引提交和文件删除都完成前，重命名操作可以回滚。
                    try {
                        if (moved && pending.exists() && !pending.renameTo(target)) throw IOException("恢复音频文件失败")
                    } catch (rollback: Exception) {
                        e.addSuppressed(rollback)
                    }
                    if (indexCommitted) {
                        try {
                            writeIndex(previous)
                        } catch (rollback: Exception) {
                            e.addSuppressed(rollback)
                        }
                    }
                    throw e
                }
            }
        }

    override suspend fun discardUnindexedAudio(storedRef: String) {
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val target = managedFile(storedRef)
                if (readIndex().any { File(it.storedRef).canonicalFile == target }) return@synchronized
                if (target.exists() && (!target.isFile || !target.delete())) throw IOException("无法回收未入库音频")
            }
        }
    }

    /** 所有移动/删除目标都必须是应用自有的直接子文件，不能是目录、索引或目录外的路径。 */
    private fun managedFile(storedRef: String): File {
        val target = File(storedRef).canonicalFile
        if (target.parentFile != dir || target.name == indexFile.name || target.name.startsWith("${indexFile.name}.")) {
            throw IOException("拒绝操作导入目录以外或索引文件")
        }
        return target
    }

    private fun readIndex(): List<ImportedTrack> =
        try {
            val list =
                if (!indexFile.exists() && !File(indexFile.absolutePath + ".bak").exists()) {
                    emptyList()
                } else {
                    val text = atomicIndex.openRead().bufferedReader().use { it.readText() }
                    val array = JSONArray(text)
                    (0 until array.length()).map { index -> fromJson(array.getJSONObject(index)) }
                }
            // 索引提交前崩溃：恢复被引用的文件；提交后崩溃：继续完成删除。
            recoverPendingDeletes(list)
            list
        } catch (e: Exception) {
            AppLog.e("ImportStore", "读取索引失败", e)
            throw IOException("导入索引无法读取：${e.message ?: "索引损坏"}", e)
        }

    private fun recoverPendingDeletes(list: List<ImportedTrack>) {
        val references = list.map { File(it.storedRef).canonicalFile }.toSet()
        dir.listFiles()?.filter { it.name.endsWith(PENDING_DELETE_SUFFIX) }?.forEach { candidate ->
            val pending = managedFile(candidate.absolutePath)
            val original = managedFile(candidate.absolutePath.removeSuffix(PENDING_DELETE_SUFFIX))
            if (!pending.isFile) throw IOException("删除恢复引用不是文件")
            if (original in references) {
                if (original.exists() || !pending.renameTo(original)) throw IOException("无法恢复未完成的删除")
            } else if (!pending.delete()) {
                throw IOException("无法清理已删除音频")
            }
        }
    }

    private fun writeIndex(list: List<ImportedTrack>) {
        val array = JSONArray()
        list.forEach { array.put(toJson(it)) } // 保持旧版 JSON 结构与键名不变。
        val text = array.toString()
        val stream = atomicIndex.startWrite()
        try {
            stream.write(text.toByteArray(Charsets.UTF_8))
            stream.fd.sync()
            atomicIndex.finishWrite(stream)
            // 部分 Android 版本上 AtomicFile 只记录重命名失败而不抛异常，这里主动复核提交结果。
            if (!indexFile.isFile || indexFile.readText() != text) throw IOException("导入索引无法写入")
        } catch (e: Exception) {
            atomicIndex.failWrite(stream)
            AppLog.e("ImportStore", "写入索引失败", e)
            throw e
        }
    }

    private fun toJson(t: ImportedTrack): JSONObject =
        JSONObject().apply {
            put("id", t.id)
            put("fileName", t.fileName)
            put("format", t.format.name)
            put("sizeBytes", t.sizeBytes)
            put("contentHash", t.contentHash)
            put("title", t.title)
            put("artist", t.artist ?: JSONObject.NULL)
            put("durationMs", t.durationMs)
            put("bitrateBps", t.bitrateBps)
            put("sampleRateHz", t.sampleRateHz)
            put("storedRef", t.storedRef)
        }

    private fun fromJson(o: JSONObject): ImportedTrack =
        ImportedTrack(
            id = o.getString("id"),
            fileName = o.getString("fileName"),
            format = AudioFormat.valueOf(o.getString("format")),
            sizeBytes = o.getLong("sizeBytes"),
            contentHash = o.getString("contentHash"),
            title = o.getString("title"),
            artist = if (o.isNull("artist")) null else o.getString("artist"),
            durationMs = o.getLong("durationMs"),
            bitrateBps = o.getInt("bitrateBps"),
            sampleRateHz = o.getInt("sampleRateHz"),
            storedRef = o.getString("storedRef"),
        )
}
