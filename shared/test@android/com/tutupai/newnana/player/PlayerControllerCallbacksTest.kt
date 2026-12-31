package com.tutupai.newnana.player

import com.tutupai.newnana.testing.FakeAudioEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlayerControllerCallbacksTest {
    @Test
    fun refreshProgressPullsFromEngineAndClamps() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        c.play(playerTestTrack())
        engine.durationMs = 5000L
        engine.positionMs = 1200L
        c.refreshProgress()
        assertEquals(5000L, c.durationMs)
        assertEquals(1200L, c.positionMs)
        engine.positionMs = 99999L
        c.refreshProgress()
        assertEquals(5000L, c.positionMs, "进度应被钳制到时长以内")
    }

    @Test
    fun refreshProgressToleratesNegativeEngineValues() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        c.play(playerTestTrack())
        engine.durationMs = -1L
        engine.positionMs = -1L
        c.refreshProgress()
        assertEquals(0L, c.durationMs)
        assertEquals(0L, c.positionMs)
    }

    @Test
    fun interruptionPausesWhenPlaying() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        c.play(playerTestTrack())
        engine.emitInterrupted()
        assertEquals(PlaybackStatus.Paused, c.status)
        engine.emitInterrupted()
        assertEquals(PlaybackStatus.Paused, c.status, "重复中断不应改状态")
    }

    @Test
    fun interruptionIgnoredWhenNotPlaying() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        engine.emitInterrupted()
        assertEquals(PlaybackStatus.Idle, c.status)
    }

    @Test
    fun completionStopsAndClears() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        c.play(playerTestTrack())
        engine.emitCompleted()
        assertEquals(1, engine.stopCalls, "自然播完要让出焦点，应 stop 引擎")
        assertEquals(PlaybackStatus.Idle, c.status)
        assertNull(c.currentTrack)
        assertEquals(0L, c.positionMs)
    }

    @Test
    fun engineErrorResetsWithMessage() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        c.play(playerTestTrack())
        engine.emitError("文件不存在")
        assertEquals("文件不存在", c.error)
        assertEquals(PlaybackStatus.Idle, c.status)
        assertNull(c.currentTrack)
        assertEquals(0L, c.positionMs)
        assertEquals(0L, c.durationMs)
    }

    @Test
    fun transportCommandPlaySyncsStatus() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        c.play(playerTestTrack())
        c.pause()
        engine.emitTransportCommand(true)
        assertEquals(PlaybackStatus.Playing, c.status)
    }

    @Test
    fun transportCommandPauseSyncsStatus() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        c.play(playerTestTrack())
        engine.emitTransportCommand(false)
        assertEquals(PlaybackStatus.Paused, c.status)
    }

    @Test
    fun transportCommandPauseIgnoredWhenNotPlaying() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        c.play(playerTestTrack())
        c.pause()
        engine.emitTransportCommand(false)
        assertEquals(PlaybackStatus.Paused, c.status, "已暂停时再收暂停指令不应改变状态")
    }

    @Test
    fun transportCommandPlayIgnoredWithoutTrack() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        engine.emitTransportCommand(true)
        assertEquals(PlaybackStatus.Idle, c.status, "无当前曲目时播放指令不应激活 UI")
        assertNull(c.currentTrack)
    }

    @Test
    fun isCurrentComparesByPath() {
        val c = PlayerController(FakeAudioEngine())
        val t = playerTestTrack()
        assertFalse(c.isCurrent(t))
        c.play(t)
        assertTrue(c.isCurrent(t))
        assertTrue(c.isCurrent(t.copy(name = "改名")))
        assertFalse(c.isCurrent(playerTestTrack("另一个", "other.mp3")))
    }

    @Test
    fun errorClearedOnNextPlay() {
        val engine = FakeAudioEngine().apply { throwOnPlay = RuntimeException("boom") }
        val c = PlayerController(engine)
        c.play(playerTestTrack())
        assertNotNull(c.error)
        engine.throwOnPlay = null
        c.play(playerTestTrack())
        assertNull(c.error, "新一轮播放应清除上一次的错误")
        assertEquals(PlaybackStatus.Playing, c.status)
    }
}
