package com.tutupai.newnana.data

/** 支持的音频格式（按扩展名识别，大小写不敏感）。 */
enum class AudioFormat(
    val ext: String,
) {
    MP3("mp3"),
    WAV("wav"),
    FLAC("flac"),
    AAC("aac"),
    M4A("m4a"),
    OGG("ogg"),
    ;

    companion object {
        fun fromFileName(fileName: String): AudioFormat? {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return entries.firstOrNull { it.ext == ext }
        }
    }
}

/** 从音频文件中提取的元数据。 */
data class AudioMetadata(
    val title: String? = null,
    val artist: String? = null,
    val durationMs: Long = 0L,
    val bitrateBps: Int = 0,
    val sampleRateHz: Int = 0,
)

/** 已入库的音频记录。id 即内容哈希，天然去重。 */
data class ImportedTrack(
    val id: String,
    val fileName: String,
    val format: AudioFormat,
    val sizeBytes: Long,
    val contentHash: String,
    val title: String,
    val artist: String?,
    val durationMs: Long,
    val bitrateBps: Int,
    val sampleRateHz: Int,
    val storedRef: String,
)

/** 用户从系统选择器选中的待导入文件。 */
class PickedAudio(
    val fileName: String,
    val bytes: ByteArray,
)

/** 单个文件导入结果。 */
sealed interface ImportResult {
    data class Success(
        val track: ImportedTrack,
    ) : ImportResult

    data class Duplicate(
        val existingFileName: String,
    ) : ImportResult

    data class Rejected(
        val reason: String,
    ) : ImportResult

    data class Error(
        val message: String,
    ) : ImportResult
}
