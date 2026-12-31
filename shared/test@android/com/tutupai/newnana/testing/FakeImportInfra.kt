package com.tutupai.newnana.testing

import com.tutupai.newnana.data.AudioFormat
import com.tutupai.newnana.data.AudioMetadata
import com.tutupai.newnana.data.ImportedTrack
import com.tutupai.newnana.player.import.AudioMetadataReader
import com.tutupai.newnana.player.import.FileHasher
import com.tutupai.newnana.player.import.ImportedAudioStore

/** 假元数据读取器：默认全空元数据；可编排抛错。 */
class FakeAudioMetadataReader(
    var metadata: AudioMetadata = AudioMetadata(),
    var throwOnRead: Exception? = null,
) : AudioMetadataReader {
    val readRefs = mutableListOf<String>()

    override suspend fun read(
        storedRef: String,
        format: AudioFormat,
    ): AudioMetadata {
        readRefs += storedRef
        throwOnRead?.let { throw it }
        return metadata
    }
}

/** 假存储：内存表按 contentHash 去重；可编排 saveAudio 抛错。 */
class FakeImportedAudioStore(
    var throwOnSave: Exception? = null,
) : ImportedAudioStore {
    val savedBytes = mutableListOf<ByteArray>()
    val upserted = mutableListOf<ImportedTrack>()
    private val byHash = LinkedHashMap<String, ImportedTrack>()

    /** upsert 入口回调（先于落库执行），供测试观察执行中状态。 */
    var onUpsert: (suspend (ImportedTrack) -> Unit)? = null
    var onDelete: (suspend (String) -> Unit)? = null
    var throwOnDelete: Exception? = null
    var throwOnAll: Exception? = null
    var throwOnUpsert: Exception? = null
    val deleteCalls = mutableListOf<String>()
    val discardedRefs = mutableListOf<String>()

    override suspend fun saveAudio(
        bytes: ByteArray,
        fileName: String,
        format: AudioFormat,
    ): String {
        throwOnSave?.let { throw it }
        savedBytes += bytes
        return "fake://storage/" + fileName
    }

    override suspend fun upsert(track: ImportedTrack) {
        onUpsert?.invoke(track)
        throwOnUpsert?.let { throw it }
        upserted += track
        byHash[track.contentHash] = track
    }

    override suspend fun all(): List<ImportedTrack> {
        throwOnAll?.let { throw it }
        return byHash.values.toList()
    }

    override suspend fun findByHash(hash: String): ImportedTrack? = byHash[hash]

    override suspend fun delete(id: String): ImportedTrack? {
        deleteCalls += id
        onDelete?.invoke(id)
        throwOnDelete?.let { throw it }
        val entry = byHash.entries.firstOrNull { it.value.id == id } ?: return null
        return byHash.remove(entry.key)
    }

    override suspend fun discardUnindexedAudio(storedRef: String) {
        check(byHash.values.none { it.storedRef == storedRef }) { "仍被索引引用" }
        discardedRefs += storedRef
    }

    /** 预置已存在记录，驱动 Duplicate 分支。 */
    fun preSeed(track: ImportedTrack) {
        byHash[track.contentHash] = track
    }
}

/** 假哈希：内容相关（大小加 contentHashCode），同内容同哈希、异内容异哈希。 */
class FakeFileHasher : FileHasher {
    /** 非空时 sha256() 抛出，用于驱动哈希失败分支。 */
    var throwOnHash: Exception? = null

    override fun sha256(bytes: ByteArray): String {
        throwOnHash?.let { throw it }
        return "sha256:" + bytes.size + ":" + bytes.contentHashCode()
    }
}
