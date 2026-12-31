package com.tutupai.newnana.data

/** 格式/大小校验结果。 */
sealed interface ValidationResult {
    data class Accepted(
        val format: AudioFormat,
    ) : ValidationResult

    data class Rejected(
        val reason: String,
    ) : ValidationResult
}

/** 音频入库校验：格式白名单 + 体积上限。纯函数，可单测。 */
object AudioImportValidator {
    const val MAX_SIZE_MB: Long = 50L
    private const val BYTES_PER_MEGABYTE = 1024L * 1024L
    const val MAX_SIZE_BYTES: Long = MAX_SIZE_MB * BYTES_PER_MEGABYTE

    private const val ALLOWED_FORMATS_LABEL = "MP3 / WAV / FLAC / AAC / M4A / OGG"

    val supportedFormatsDescription: String
        get() = "支持 $ALLOWED_FORMATS_LABEL，单个不超过 ${MAX_SIZE_MB}MB"

    fun validate(
        fileName: String,
        sizeBytes: Long,
    ): ValidationResult {
        val format =
            AudioFormat.fromFileName(fileName)
                ?: return ValidationResult.Rejected(
                    "不支持的音频格式：${fileName.substringAfterLast('.', "(无扩展名)")}",
                )
        if (sizeBytes <= 0L) return ValidationResult.Rejected("文件为空或无法读取大小")
        if (sizeBytes > MAX_SIZE_BYTES) {
            return ValidationResult.Rejected("文件超过 ${MAX_SIZE_BYTES / BYTES_PER_MEGABYTE}MB 上限")
        }
        return ValidationResult.Accepted(format)
    }
}
