package com.tutupai.newnana.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 导入曲目路径编解码与格式识别：纯函数，直接单测。 */
class TrackReferenceTest {
    private fun imported(
        title: String = "曲名",
        fileName: String = "曲名.mp3",
        storedRef: String = "/sdcard/曲名.mp3",
    ) = ImportedTrack(
        id = "content-hash",
        fileName = fileName,
        format = AudioFormat.MP3,
        sizeBytes = 1_024L,
        contentHash = "content-hash",
        title = title,
        artist = null,
        durationMs = 1_000L,
        bitrateBps = 128_000,
        sampleRateHz = 44_100,
        storedRef = storedRef,
    )

    @Test
    fun importedPathCarriesPrefixAndRoundTrips() {
        assertEquals("imported:/sdcard/曲名.mp3", importedTrackPath("/sdcard/曲名.mp3"))
        val imported = Track(name = "x", path = importedTrackPath("/sdcard/曲名.mp3"), source = TrackSource.Imported)
        assertTrue(imported.isImported())
        assertEquals("/sdcard/曲名.mp3", importedStoredRef(imported.path))
    }

    @Test
    fun bundledTrackIsNotImportedAndHasNoStoredRef() {
        val bundled = Track(name = "内置", path = "娜娜/曲.mp3")
        assertFalse(bundled.isImported())
        assertEquals("", importedStoredRef(bundled.path))
    }

    @Test
    fun importedTrackConvertsToPlayableTrackWithTitleFallback() {
        val track = imported(title = "我的曲名").toPlayableTrack()
        assertEquals("我的曲名", track.name)
        assertEquals(TrackSource.Imported, track.source)
        assertEquals("imported:/sdcard/曲名.mp3", track.path)

        val fallback = imported(title = "", fileName = "未命名录音.m4a").toPlayableTrack()
        assertEquals("未命名录音", fallback.name)
    }

    @Test
    fun audioFormatRecognizesKnownExtensionsCaseInsensitively() {
        assertEquals(AudioFormat.MP3, AudioFormat.fromFileName("song.mp3"))
        assertEquals(AudioFormat.MP3, AudioFormat.fromFileName("SONG.MP3"))
        assertEquals(AudioFormat.FLAC, AudioFormat.fromFileName("song.Flac"))
        assertEquals(AudioFormat.M4A, AudioFormat.fromFileName("song.m4a"))
    }

    @Test
    fun audioFormatRejectsUnknownMissingAndDoubleExtensions() {
        assertNull(AudioFormat.fromFileName("notes.txt"))
        assertNull(AudioFormat.fromFileName("README"))
        // 末段扩展名 gz 不在白名单内，不回退到前一段。
        assertNull(AudioFormat.fromFileName("archive.tar.gz"))
    }
}
