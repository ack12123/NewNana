package com.tutupai.newnana.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** AudioImportValidator：格式白名单 + 体积上限的纯函数单测。 */
class AudioImportValidatorTest {
    private fun validate(
        fileName: String,
        size: Long,
    ) = AudioImportValidator.validate(fileName, size)

    @Test
    fun acceptsAllSupportedFormats() {
        val cases =
            mapOf(
                "song.mp3" to AudioFormat.MP3,
                "song.wav" to AudioFormat.WAV,
                "song.flac" to AudioFormat.FLAC,
                "song.aac" to AudioFormat.AAC,
                "song.m4a" to AudioFormat.M4A,
                "song.ogg" to AudioFormat.OGG,
            )
        for ((name, format) in cases) {
            val result = validate(name, 1024L)
            assertIs<ValidationResult.Accepted>(result, "$name 应被接受")
            assertEquals(format, result.format)
        }
    }

    @Test
    fun extensionMatchIsCaseInsensitive() {
        val result = validate("SONG.MP3", 1024L)
        assertIs<ValidationResult.Accepted>(result)
        assertEquals(AudioFormat.MP3, result.format)
    }

    @Test
    fun acceptsExactlyMaxSize() {
        val result = validate("big.mp3", AudioImportValidator.MAX_SIZE_BYTES)
        assertIs<ValidationResult.Accepted>(result)
    }

    @Test
    fun rejectsOversizeFile() {
        val result = validate("big.mp3", AudioImportValidator.MAX_SIZE_BYTES + 1)
        assertIs<ValidationResult.Rejected>(result)
        assertTrue(result.reason.contains("上限"), "拒绝原因应说明超限：${result.reason}")
    }

    @Test
    fun rejectsEmptyFile() {
        val result = validate("empty.mp3", 0L)
        assertIs<ValidationResult.Rejected>(result)
        assertTrue(result.reason.contains("空"), "拒绝原因应说明为空：${result.reason}")
    }

    @Test
    fun rejectsNegativeSize() {
        val result = validate("weird.mp3", -1L)
        assertIs<ValidationResult.Rejected>(result)
    }

    @Test
    fun rejectsUnsupportedExtension() {
        val result = validate("notes.txt", 1024L)
        assertIs<ValidationResult.Rejected>(result)
        assertTrue(result.reason.contains("txt"), "拒绝原因应带出扩展名：${result.reason}")
    }

    @Test
    fun rejectsFileWithoutExtension() {
        val result = validate("README", 1024L)
        assertIs<ValidationResult.Rejected>(result)
        assertTrue(result.reason.contains("不支持的音频格式"), result.reason)
    }
}
