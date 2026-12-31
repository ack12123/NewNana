package com.tutupai.newnana.data

import com.tutupai.newnana.feature.player.trackLibraryLabel
import kotlin.test.Test
import kotlin.test.assertEquals

/** trackLibraryLabel：不同语音库与本机导入音频的来源文案映射。 */
class TrackLibraryLabelTest {
    @Test
    fun resolvesSourceByTrackOrigin() {
        assertEquals("开心姐语音库", trackLibraryLabel(Track(name = "a", path = "开心姐/段子/a.mp3")))
        assertEquals("三梦语音库", trackLibraryLabel(Track(name = "b", path = "三梦/b.mp3")))
        assertEquals("娜娜语音库", trackLibraryLabel(Track(name = "c", path = "娜娜/失去了力气和手段/c.mp3")))
        assertEquals(
            "本机导入音频",
            trackLibraryLabel(Track(name = "d", path = "${IMPORTED_PATH_PREFIX}local.mp3", source = TrackSource.Imported)),
        )
        assertEquals("内置音频 · 离线可播", trackLibraryLabel(null))
        assertEquals("请返回列表重新选择", trackLibraryLabel(null, errorText = "播放失败"))
    }
}
