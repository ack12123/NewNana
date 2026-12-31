package com.tutupai.newnana.player

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.tutupai.newnana.data.importedTrackPath
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * 真实 AndroidAudioEngine + 真实 MediaPlayer 子类的 Robolectric 测试。
 *
 * 用可控的 [ManualExecutor] 代表后台数据源解析线程、用真实主线程 Looper 的 Handler 派发准备回调，
 * 从而可重复地验证准备/暂停/恢复/停止竞态以及远程/本地数据源选择。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE)
class AndroidAudioEngineTest {
    private lateinit var context: Context
    private lateinit var executor: ManualExecutor

    @BeforeTest
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        executor = ManualExecutor()
    }

    @AfterTest
    fun tearDown() {
        PlaybackHost.stopPlayback(context)
    }

    private fun newEngine(player: FakeMediaPlayer): AndroidAudioEngine =
        AndroidAudioEngine(
            context = context,
            createPlayer = { player },
            prepareExecutor = executor,
            mainHandler = Handler(Looper.getMainLooper()),
        )

    private fun idleMain() = shadowOf(Looper.getMainLooper()).idle()

    private fun runBackgroundAndMain() {
        executor.runAll()
        idleMain()
    }

    @Test
    fun playResolvesRemoteUrlOnBackgroundAndPreparesOnMain() {
        val player = FakeMediaPlayer()
        val engine = newEngine(player)
        try {
            val path = "娜娜/恢复了力气和手段/道歉.mp3"
            engine.play(path, "道歉")

            assertEquals(1, executor.pending)
            assertEquals(0, player.prepareAsyncCalls, "play 返回前不应在主线程 prepare")
            assertEquals(0, player.startCalls)
            assertEquals(null, player.loadedPath)

            executor.runAll()
            assertEquals(0, player.prepareAsyncCalls, "后台解析完成后应等待主线程 Handler")
            idleMain()
            assertEquals(1, player.prepareAsyncCalls, "后台解析完成后应通过主 Handler 发起 prepareAsync")
            assertEquals(audioUrl(path), player.loadedPath)
            assertTrue(PlaybackHost.isPlaying, "prepareAsync 后应已同步前台服务状态")

            player.completePrepare()
            assertEquals(1, player.startCalls)
            assertTrue(engine.isPlaying)
        } finally {
            engine.release()
        }
    }

    @Test
    fun pauseDuringPreparePreventsStartUntilResume() {
        val player = FakeMediaPlayer()
        val engine = newEngine(player)
        try {
            engine.play("track.mp3", "测试曲目")
            runBackgroundAndMain()
            assertEquals(1, player.prepareAsyncCalls)

            engine.pause()
            player.completePrepare()
            assertEquals(0, player.startCalls, "准备完成时用户已暂停，不应出声")
            assertFalse(engine.isPlaying)

            engine.resume()
            assertEquals(1, player.startCalls)
            assertTrue(engine.isPlaying)
        } finally {
            engine.release()
        }
    }

    @Test
    fun resumeBeforePrepareWaitsForPreparedCallback() {
        val player = FakeMediaPlayer()
        val engine = newEngine(player)
        try {
            engine.play("track.mp3", "测试曲目")
            runBackgroundAndMain()
            engine.pause()
            engine.resume()
            assertEquals(0, player.startCalls, "仍在准备中，resume 不能直接 start")

            player.completePrepare()
            assertEquals(1, player.startCalls)
            assertTrue(engine.isPlaying)
        } finally {
            engine.release()
        }
    }

    @Test
    fun pauseBeforePrepareSkipsFocusAndServiceUntilResume() {
        val player = FakeMediaPlayer()
        val engine = newEngine(player)
        try {
            engine.play("track.mp3", "测试曲目")
            engine.pause()
            runBackgroundAndMain()
            assertEquals(1, player.prepareAsyncCalls)
            player.completePrepare()
            assertEquals(0, player.startCalls)
            assertFalse(PlaybackHost.isPlaying)

            engine.resume()
            assertEquals(1, player.startCalls)
            assertTrue(PlaybackHost.isPlaying)
        } finally {
            engine.release()
        }
    }

    @Test
    fun stopBeforePrepareDropsStaleRequest() {
        val player = FakeMediaPlayer()
        val engine = newEngine(player)
        try {
            engine.play("track.mp3", "测试曲目")
            engine.stop()
            runBackgroundAndMain()

            assertEquals(0, player.prepareAsyncCalls)
            assertEquals(null, player.loadedPath)
            assertFalse(PlaybackHost.isPlaying)
        } finally {
            engine.release()
        }
    }

    @Test
    fun mediaPlayerErrorReportsErrorAndStopsService() {
        val player = FakeMediaPlayer()
        val engine = newEngine(player)
        try {
            var error: String? = null
            engine.onError = { error = it }
            engine.play("track.mp3", "测试曲目")
            runBackgroundAndMain()
            assertEquals(1, player.prepareAsyncCalls)

            player.triggerError(MediaPlayer.MEDIA_ERROR_UNKNOWN, -1004)
            assertTrue(assertNotNull(error).contains("测试曲目"))
            assertFalse(engine.isPlaying)
            assertFalse(PlaybackHost.isPlaying)
        } finally {
            engine.release()
        }
    }

    @Test
    fun missingImportedFileReportsErrorWithoutPreparing() {
        val player = FakeMediaPlayer()
        val engine = newEngine(player)
        try {
            var error: String? = null
            engine.onError = { error = it }
            val missing = File(context.filesDir, "missing-imported-audio.mp3")
            engine.play(importedTrackPath(missing.absolutePath), "缺失曲目")
            runBackgroundAndMain()

            assertNotNull(error)
            assertEquals(0, player.prepareAsyncCalls)
            assertEquals(0, player.startCalls)
            assertFalse(PlaybackHost.isPlaying)
        } finally {
            engine.release()
        }
    }

    @Test
    fun importedAudioUsesLocalFilePath() {
        val player = FakeMediaPlayer()
        val engine = newEngine(player)
        val file = File(context.filesDir, "imported-audio-test.mp3")
        try {
            file.writeText("fake-audio")
            engine.play(importedTrackPath(file.absolutePath), "导入曲目")
            runBackgroundAndMain()

            assertEquals(1, player.prepareAsyncCalls)
            assertEquals(file.absolutePath, player.loadedPath)
            player.completePrepare()
            assertEquals(1, player.startCalls)
            assertTrue(engine.isPlaying)
        } finally {
            engine.release()
            file.delete()
        }
    }
}
