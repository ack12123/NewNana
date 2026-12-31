package com.tutupai.newnana.player

import com.tutupai.newnana.data.Track
import com.tutupai.newnana.data.TrackSource
import com.tutupai.newnana.testing.FakeAudioEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal fun playerTestTrack(
    name: String = "曲目",
    path: String = "$name.mp3",
) = Track(name = name, path = path, source = TrackSource.Bundled)

class PlayerControllerTest {
    @Test
    fun initialStateIsIdle() {
        val c = PlayerController(FakeAudioEngine())
        assertEquals(PlaybackStatus.Idle, c.status)
        assertNull(c.currentTrack)
        assertEquals(0L, c.positionMs)
        assertEquals(0L, c.durationMs)
        assertNull(c.error)
        assertFalse(c.isPlaying)
    }

    @Test
    fun playSetsTrackStatusAndCallsEngine() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        val t = playerTestTrack()
        c.play(t)
        assertEquals(listOf(FakeAudioEngine.PlayCall(t.path, t.name)), engine.playCalls)
        assertEquals(t, c.currentTrack)
        assertEquals(PlaybackStatus.Playing, c.status)
        assertTrue(c.isPlaying)
        assertNull(c.error)
    }

    @Test
    fun playSameTrackWhilePausedResumesInsteadOfReplaying() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        val t = playerTestTrack()
        c.play(t)
        c.pause()
        c.play(t)
        assertEquals(1, engine.resumeCalls)
        assertEquals(1, engine.playCalls.size, "暂停中重播同一首应 resume，不应再次 play")
        assertEquals(PlaybackStatus.Playing, c.status)
    }

    @Test
    fun playDifferentTrackSwitches() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        val a = playerTestTrack("A", "a.mp3")
        val b = playerTestTrack("B", "b.mp3")
        c.play(a)
        c.play(b)
        assertEquals(2, engine.playCalls.size)
        assertEquals(b, c.currentTrack)
    }

    @Test
    fun togglePlayingPauses() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        val t = playerTestTrack()
        c.play(t)
        c.toggle(t)
        assertEquals(1, engine.pauseCalls)
        assertEquals(PlaybackStatus.Paused, c.status)
    }

    @Test
    fun togglePausedResumes() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        val t = playerTestTrack()
        c.play(t)
        c.pause()
        c.toggle(t)
        assertEquals(1, engine.resumeCalls)
        assertEquals(PlaybackStatus.Playing, c.status)
    }

    @Test
    fun toggleDifferentTrackPlaysNew() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        val a = playerTestTrack("A", "a.mp3")
        val b = playerTestTrack("B", "b.mp3")
        c.play(a)
        c.toggle(b)
        assertEquals(2, engine.playCalls.size)
        assertEquals(b, c.currentTrack)
        assertEquals(PlaybackStatus.Playing, c.status)
    }

    @Test
    fun playFailureSetsErrorAndResets() {
        val engine = FakeAudioEngine().apply { throwOnPlay = IllegalStateException("解码失败") }
        val c = PlayerController(engine)
        c.play(playerTestTrack())
        assertNull(c.currentTrack)
        assertEquals(PlaybackStatus.Idle, c.status)
        assertEquals("解码失败", c.error)
        assertEquals(0L, c.positionMs)
        assertTrue(engine.playCalls.isEmpty())
    }

    @Test
    fun pauseIgnoredWhenNotPlaying() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        c.pause()
        assertEquals(0, engine.pauseCalls)
        assertEquals(PlaybackStatus.Idle, c.status)
    }

    @Test
    fun resumeIgnoredWhenNotPaused() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        c.resume()
        assertEquals(0, engine.resumeCalls)
        c.play(playerTestTrack())
        c.resume()
        assertEquals(0, engine.resumeCalls, "播放中 resume 应是空操作")
    }

    @Test
    fun stopResetsEverything() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        c.play(playerTestTrack())
        c.stop()
        assertEquals(1, engine.stopCalls)
        assertNull(c.currentTrack)
        assertEquals(PlaybackStatus.Idle, c.status)
        assertEquals(0L, c.positionMs)
        assertEquals(0L, c.durationMs)
        assertNull(c.error)
    }

    @Test
    fun deletedCurrentPathStopsEvenWhenPaused() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        val imported = Track("导入音频", "imported://kept-ref.mp3")
        c.play(imported)
        c.pause()
        assertTrue(c.stopIfCurrent(imported.path))
        assertEquals(1, engine.stopCalls)
        assertNull(c.currentTrack)
        assertEquals(PlaybackStatus.Idle, c.status)
    }

    @Test
    fun deletionOfAnotherPathCannotInterruptPlayback() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        val playing = playerTestTrack()
        c.play(playing)
        assertFalse(c.stopIfCurrent("imported://other-ref.mp3"))
        assertEquals(0, engine.stopCalls)
        assertTrue(c.isCurrent(playing))
        assertEquals(PlaybackStatus.Playing, c.status)
    }

    @Test
    fun releaseResetsAndReleasesEngine() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        c.play(playerTestTrack())
        c.release()
        assertEquals(1, engine.releaseCalls)
        assertNull(c.currentTrack)
        assertEquals(PlaybackStatus.Idle, c.status)
        assertNull(c.error)
    }

    @Test
    fun releaseSwallowsEngineException() {
        val engine = FakeAudioEngine().apply { throwOnRelease = RuntimeException("release 炸了") }
        val c = PlayerController(engine)
        c.play(playerTestTrack())
        c.release() // 不应抛出
        assertEquals(PlaybackStatus.Idle, c.status)
    }

    @Test
    fun seekIgnoredWhenIdle() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        c.seekTo(1000L)
        assertTrue(engine.seekCalls.isEmpty())
        assertEquals(0L, c.positionMs)
    }

    @Test
    fun seekClampsToDuration() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        c.play(playerTestTrack())
        engine.durationMs = 5000L
        c.refreshProgress()
        c.seekTo(99999L)
        assertEquals(listOf(5000L), engine.seekCalls)
        assertEquals(5000L, c.positionMs)
        c.seekTo(-5L)
        assertEquals(listOf(5000L, 0L), engine.seekCalls)
        assertEquals(0L, c.positionMs)
    }

    @Test
    fun seekWithoutDurationUsesTargetAsUpper() {
        val engine = FakeAudioEngine()
        val c = PlayerController(engine)
        c.play(playerTestTrack())
        c.seekTo(3000L)
        assertEquals(listOf(3000L), engine.seekCalls)
        assertEquals(3000L, c.positionMs)
    }
}
