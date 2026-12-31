package com.tutupai.newnana.player.import

import com.tutupai.newnana.data.AudioFormat
import com.tutupai.newnana.data.AudioImportValidator
import com.tutupai.newnana.data.AudioMetadata
import com.tutupai.newnana.data.ImportResult
import com.tutupai.newnana.data.ImportedTrack
import com.tutupai.newnana.data.ValidationResult
import com.tutupai.newnana.util.AppLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * 音频入库编排：校验 → 哈希去重 → 保存 → 提取元数据 → 记录。
 * 依赖以接口注入，可用假实现单测；平台能力经 expect 工厂提供。
 */
class ImportedAudioRepository(
    private val reader: AudioMetadataReader = createAudioMetadataReader(),
    private val store: ImportedAudioStore = createImportedAudioStore(),
    private val hasher: FileHasher = createFileHasher(),
) {
    suspend fun import(
        fileName: String,
        bytes: ByteArray,
    ): ImportResult =
        try {
            when (val v = AudioImportValidator.validate(fileName, bytes.size.toLong())) {
                is ValidationResult.Rejected -> {
                    AppLog.w(TAG, "拒绝 $fileName：${v.reason}", null)
                    ImportResult.Rejected(v.reason)
                }

                is ValidationResult.Accepted -> {
                    importAccepted(fileName, bytes, v.format)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.e(TAG, "导入失败：$fileName", e)
            ImportResult.Error(e.message ?: "导入失败")
        }

    private suspend fun importAccepted(
        fileName: String,
        bytes: ByteArray,
        format: AudioFormat,
    ): ImportResult {
        val hash = withContext(Dispatchers.Default) { hasher.sha256(bytes) }
        store.findByHash(hash)?.let { existing ->
            return ImportResult.Duplicate(existing.fileName)
        }
        // 已落盘到一半的写入必须先写完或回滚再响应取消，避免留下无索引的孤儿文件。
        return withContext(NonCancellable) {
            val storedRef = store.saveAudio(bytes, fileName, format)
            try {
                val meta: AudioMetadata =
                    try {
                        reader.read(storedRef, format)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        AppLog.w(TAG, "元数据读取失败：$fileName", e)
                        AudioMetadata()
                    }
                val track =
                    ImportedTrack(
                        id = hash,
                        fileName = fileName,
                        format = format,
                        sizeBytes = bytes.size.toLong(),
                        contentHash = hash,
                        title = meta.title?.takeIf { it.isNotBlank() } ?: fileName.substringBeforeLast('.'),
                        artist = meta.artist?.takeIf { it.isNotBlank() },
                        durationMs = meta.durationMs,
                        bitrateBps = meta.bitrateBps,
                        sampleRateHz = meta.sampleRateHz,
                        storedRef = storedRef,
                    )
                store.upsert(track)
                ImportResult.Success(track)
            } catch (e: Exception) {
                try {
                    store.discardUnindexedAudio(storedRef)
                } catch (cleanup: Exception) {
                    AppLog.e(TAG, "回收未入库音频失败：$storedRef", cleanup)
                }
                throw e
            }
        }
    }

    suspend fun loadAll(): List<ImportedTrack> = store.all()

    suspend fun delete(id: String): ImportedAudioDeleteResult =
        try {
            store.delete(id)?.let { ImportedAudioDeleteResult.Deleted(it) } ?: ImportedAudioDeleteResult.NotFound
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.e(TAG, "删除失败：$id", e)
            ImportedAudioDeleteResult.Error(e.message ?: "无法删除音频")
        }

    private companion object {
        const val TAG = "ImportRepo"
    }
}
