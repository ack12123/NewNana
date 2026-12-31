package com.tutupai.newnana.player.import

import androidx.compose.runtime.Composable
import com.tutupai.newnana.data.AudioFormat
import com.tutupai.newnana.data.AudioMetadata
import com.tutupai.newnana.data.ImportedTrack
import com.tutupai.newnana.data.PickedAudio
import kotlinx.coroutines.flow.Flow

/** 元数据读取器：从已保存文件读取标题/艺术家/时长/比特率/采样率。 */
interface AudioMetadataReader {
    suspend fun read(
        storedRef: String,
        format: AudioFormat,
    ): AudioMetadata
}

/** 入库存储：音频字节 + 元数据索引的持久化。 */
interface ImportedAudioStore {
    suspend fun saveAudio(
        bytes: ByteArray,
        fileName: String,
        format: AudioFormat,
    ): String

    suspend fun upsert(track: ImportedTrack)

    suspend fun all(): List<ImportedTrack>

    suspend fun findByHash(hash: String): ImportedTrack?

    /** 删除音频文件及旧格式索引记录；仅逻辑 ID 不存在时返回 null，失败必须抛出。 */
    suspend fun delete(id: String): ImportedTrack?

    /** 回收尚未写入索引的导入文件；不得删除任何仍被索引引用的音频。 */
    suspend fun discardUnindexedAudio(storedRef: String)
}

sealed interface ImportedAudioDeleteResult {
    data class Deleted(
        val track: ImportedTrack,
    ) : ImportedAudioDeleteResult

    data object NotFound : ImportedAudioDeleteResult

    data class Error(
        val message: String,
    ) : ImportedAudioDeleteResult

    data object Busy : ImportedAudioDeleteResult
}

/** 选择/读取失败与校验拒绝不可静默丢弃；与正常导入结果一起汇总。 */
data class AudioImportIssue(
    val fileName: String,
    val reason: String,
    val rejected: Boolean = false,
)

/** 冷流逐个读取、校验并落盘，避免一次把所选文件全部读进内存。 */
sealed interface AudioImportSelectionItem {
    data class File(
        val audio: PickedAudio,
    ) : AudioImportSelectionItem

    data class Issue(
        val issue: AudioImportIssue,
    ) : AudioImportSelectionItem
}

enum class AudioImportOperation { Idle, Loading, Picking, Reading, Importing, Deleting }

/** cancel 取消读取或忽略尚未返回的系统选择结果，不承诺关闭平台文件选择器。 */
class AudioImportLauncher(
    val launch: () -> Unit,
    val cancel: () -> Unit,
)

/** 内容哈希：用于重复检测。 */
interface FileHasher {
    fun sha256(bytes: ByteArray): String
}

expect fun createAudioMetadataReader(): AudioMetadataReader

expect fun createImportedAudioStore(): ImportedAudioStore

expect fun createFileHasher(): FileHasher

/** 当前平台是否支持“选择本地音频导入”（Android 支持，Web 暂不支持）。 */
expect val platformSupportsAudioImport: Boolean

/** 注册系统选择器；取消、读取进度及每个失败文件均有明确回执。 */
@Composable
expect fun rememberAudioImportLauncher(
    onPicked: suspend (Flow<AudioImportSelectionItem>, Int) -> Unit,
    onCancelled: () -> Unit = {},
    onError: (String) -> Unit = {},
    onReading: (String, Int, Int) -> Unit = { _, _, _ -> },
): AudioImportLauncher
