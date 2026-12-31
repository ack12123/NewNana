package com.tutupai.newnana.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AudioEndpointTest {
    @Test
    fun audioUrlEncodesChinesePathAndKeepsSeparators() {
        val url = audioUrl("娜娜/恢复了力气和手段/道歉.mp3", "https://audio.example.com/")
        assertEquals(
            "https://audio.example.com/" +
                "%E5%A8%9C%E5%A8%9C/%E6%81%A2%E5%A4%8D%E4%BA%86%E5%8A%9B%E6%B0%94%E5%92%8C%E6%89%8B%E6%AE%B5/" +
                "%E9%81%93%E6%AD%89.mp3",
            url,
        )
    }

    @Test
    fun audioUrlEncodesSpacesAndPreservesUnreservedCharacters() {
        val url = audioUrl("/开心姐/AZaz09-._~ 空 格.mp3", "https://pub-test.r2.dev")
        assertEquals("https://pub-test.r2.dev/%E5%BC%80%E5%BF%83%E5%A7%90/AZaz09-._~%20%E7%A9%BA%20%E6%A0%BC.mp3", url)
    }

    @Test
    fun audioUrlUsesConfiguredBucketBaseByDefault() {
        val url = audioUrl("三梦/成天滋味.mp3")
        assertTrue(url.startsWith(AUDIO_BASE_URL.trimEnd('/') + "/"))
        assertEquals(1, Regex("https?://").findAll(url).count())
        assertTrue(url.endsWith("/%E4%B8%89%E6%A2%A6/%E6%88%90%E5%A4%A9%E6%BB%8B%E5%91%B3.mp3"))
    }
}
