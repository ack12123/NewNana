package com.tutupai.newnana.player.import

import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class ImportedAudioManagerTest {
    @Test
    fun importFilesSingleSuccess() =
        runBlocking {
            val (repo, _, _) = importTestInfra()
            val m = ImportedAudioManager(repo)
            m.importFiles(listOf(pickedAudio("a.mp3")))
            assertEquals(1, m.tracks.size)
            assertEquals("a", m.tracks[0].title)
            assertEquals("成功导入 1 个音频", m.message)
            assertFalse(m.busy)
        }

    @Test
    fun importFilesSummaryWithError() =
        runBlocking {
            val (repo, _, _) = importTestInfra(throwOnSave = RuntimeException("磁盘满了"))
            val m = ImportedAudioManager(repo)
            m.importFiles(listOf(pickedAudio("x.mp3")))
            assertTrue(m.tracks.isEmpty())
            assertEquals("导入完成：成功 0，重复 0，拒绝 0，失败 1", m.message)
        }

    @Test
    fun importFilesMixedResults() =
        runBlocking {
            val (repo, _, _) = importTestInfra()
            val m = ImportedAudioManager(repo)
            val dup = pickedAudio("dup.mp3")
            m.importFiles(
                listOf(
                    pickedAudio("ok.mp3"),
                    dup,
                    pickedAudio("bad.txt"),
                    samePickedAgain("dup.mp3"),
                ),
            )
            // ok.mp3 与 dup.mp3 内容不同，双双成功；第二次 dup.mp3 撞哈希走重复；
            // bad.txt 被校验拒绝。单次调用内 added 保持文件顺序（跨调用才新在前）。
            assertEquals(listOf("ok", "dup"), m.tracks.map { it.title })
            assertEquals("导入完成：成功 2，重复 1，拒绝 1", m.message)
        }

    @Test
    fun importFilesPrependsNewTracks() =
        runBlocking {
            val (repo, _, _) = importTestInfra()
            val m = ImportedAudioManager(repo)
            m.importFiles(listOf(pickedAudio("first.mp3")))
            m.importFiles(listOf(pickedAudio("second.mp3")))
            assertEquals(listOf("second", "first"), m.tracks.map { it.title }, "新导入应排在前面")
        }

    @Test
    fun busyIsTrueDuringExecution() =
        runBlocking {
            var busyDuringUpsert: Boolean? = null
            lateinit var manager: ImportedAudioManager
            val (repo, _, _) = importTestInfra(onUpsert = { busyDuringUpsert = manager.busy })
            manager = ImportedAudioManager(repo)
            manager.importFiles(listOf(pickedAudio("a.mp3")))
            assertEquals(true, busyDuringUpsert, "入库执行期间 busy 应为 true")
            assertFalse(manager.busy, "完成后 busy 应复位")
        }

    @Test
    fun refreshLoadsFromRepo() =
        runBlocking {
            val (repo, store, _) = importTestInfra()
            store.preSeed(importTestTrack("h1", "a.mp3", "A"))
            store.preSeed(importTestTrack("h2", "b.mp3", "B"))
            val m = ImportedAudioManager(repo)
            m.refresh()
            assertEquals(listOf("A", "B"), m.tracks.map { it.title })
        }

    @Test
    fun showWebUnsupportedSetsMessage() {
        val (repo, _, _) = importTestInfra()
        val m = ImportedAudioManager(repo)
        m.showWebUnsupported()
        assertEquals("Web 端暂不支持导入本地音频", m.message)
        assertTrue(m.tracks.isEmpty())
    }

    @Test
    fun deleteSuccessUpdatesListAndResetsBusy() =
        runBlocking {
            val (repo, store, _) = importTestInfra()
            val kept = importTestTrack("a", "a.mp3", "甲")
            store.preSeed(kept)
            val manager = ImportedAudioManager(repo)
            manager.refresh()
            var busyDuringDelete = false
            store.onDelete = { busyDuringDelete = manager.busy }
            assertIs<ImportedAudioDeleteResult.Deleted>(manager.deleteTrack(kept.id))
            assertTrue(busyDuringDelete)
            assertTrue(manager.tracks.isEmpty())
            assertEquals("已删除「甲」", manager.message)
            assertFalse(manager.busy)
        }

    @Test
    fun deleteMissingRemovesStaleUiEntryButDoesNotClaimSuccess() =
        runBlocking {
            val (repo, store, _) = importTestInfra()
            store.preSeed(importTestTrack("a", "a.mp3", "甲"))
            val manager = ImportedAudioManager(repo)
            manager.refresh()
            store.delete("a")
            assertIs<ImportedAudioDeleteResult.NotFound>(manager.deleteTrack("a"))
            assertTrue(manager.tracks.isEmpty())
            assertEquals("该音频已不存在", manager.message)
            assertFalse(manager.busy)
        }

    @Test
    fun deleteFailureKeepsEntryAndShowsError() =
        runBlocking {
            val (repo, store, _) = importTestInfra()
            val kept = importTestTrack("a", "a.mp3", "甲")
            store.preSeed(kept)
            val manager = ImportedAudioManager(repo)
            manager.refresh()
            store.throwOnDelete = IllegalStateException("文件被占用")
            assertIs<ImportedAudioDeleteResult.Error>(manager.deleteTrack("a"))
            assertEquals(listOf(kept), manager.tracks)
            assertEquals("删除失败：文件被占用", manager.message)
            assertTrue(manager.messageIsError)
            assertFalse(manager.busy)
        }
}
