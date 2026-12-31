package com.tutupai.newnana.player.import

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class ImportedAudioManagerCancellationTest {
    @Test
    fun importCancellationKeepsCompletedTracksAndStopsRemainingFiles() =
        runBlocking {
            val (repo, store, _) = importTestInfra()
            val manager = ImportedAudioManager(repo)
            store.onUpsert = { manager.requestImportCancellation() }
            manager.importFiles(listOf(pickedAudio("first.mp3"), pickedAudio("second.mp3")))
            assertEquals(listOf("first"), manager.tracks.map { it.title })
            assertEquals(1, store.upserted.size)
            assertTrue(manager.message.orEmpty().startsWith("已取消导入"))
            assertFalse(manager.busy)
        }

    @Test
    fun externalCancellationResetsBusyWithoutReportingSuccess() =
        runBlocking {
            val (repo, _, hasher) = importTestInfra()
            hasher.throwOnHash = CancellationException("cancel")
            val manager = ImportedAudioManager(repo)
            assertFailsWith<CancellationException> { manager.importFiles(listOf(pickedAudio("cancel.mp3"))) }
            assertFalse(manager.busy)
            assertTrue(manager.message.orEmpty().startsWith("已取消导入"))
        }

    @Test
    fun refreshFailurePreservesAlreadyLoadedTracksAndExposesRetryError() =
        runBlocking {
            val (repo, store, _) = importTestInfra()
            val kept = importTestTrack("a", "a.mp3", "甲")
            store.preSeed(kept)
            val manager = ImportedAudioManager(repo)
            manager.refresh()
            store.throwOnAll = IllegalStateException("索引损坏")
            manager.refresh()
            assertEquals(listOf(kept), manager.tracks)
            assertEquals("读取已导入音频失败：索引损坏", manager.loadError)
            assertFalse(manager.busy)
            store.throwOnAll = null
            manager.refresh()
            assertNull(manager.loadError)
        }

    @Test
    fun deletionCannotInterleaveWithAnImport() =
        runBlocking {
            val (repo, store, _) = importTestInfra()
            val manager = ImportedAudioManager(repo)
            var attempted: ImportedAudioDeleteResult? = null
            store.onUpsert = { attempted = manager.deleteTrack("missing") }
            manager.importFiles(listOf(pickedAudio("a.mp3")))
            assertIs<ImportedAudioDeleteResult.Busy>(attempted)
            assertTrue(store.deleteCalls.isEmpty())
            assertFalse(manager.busy)
        }

    @Test
    fun cancelledPickerAndReadingFailureHaveVisibleReceipts() {
        val (repo, _, _) = importTestInfra()
        val manager = ImportedAudioManager(repo)
        assertTrue(manager.beginPicking())
        assertTrue(manager.busy)
        manager.cancelPicking()
        assertEquals("已取消选择音频", manager.message)
        assertFalse(manager.busy)
        manager.beginPicking()
        manager.reportReading("failed.mp3", 1, 2)
        manager.pickerFailed("权限被拒绝")
        assertEquals("选择或读取音频失败：权限被拒绝", manager.message)
        assertTrue(manager.messageIsError)
        assertFalse(manager.busy)
    }

    @Test
    fun unreadableAndRejectedSelectionsAreCountedInsteadOfSilentlyDropped() =
        runBlocking {
            val (repo, _, _) = importTestInfra()
            val manager = ImportedAudioManager(repo)
            manager.importFiles(
                emptyList(),
                listOf(
                    AudioImportIssue("large.mp3", "文件超过 50MB 上限", rejected = true),
                    AudioImportIssue("locked.mp3", "无法读取"),
                ),
            )
            assertEquals("导入完成：成功 0，重复 0，拒绝 1，失败 1", manager.message)
            assertEquals(listOf("large.mp3：文件超过 50MB 上限", "locked.mp3：无法读取"), manager.details)
            assertTrue(manager.messageIsError)
            assertFalse(manager.busy)
        }

    @Test
    fun streamedSelectionPersistsOneFileBeforeReadingTheNext() =
        runBlocking {
            val (repo, store, _) = importTestInfra()
            val manager = ImportedAudioManager(repo)
            val events = mutableListOf<String>()
            store.onUpsert = { events += "saved:${it.fileName}" }
            manager.importSelection(
                flow {
                    events += "read:a.mp3"
                    emit(AudioImportSelectionItem.File(pickedAudio("a.mp3")))
                    events += "read:b.mp3"
                    emit(AudioImportSelectionItem.File(pickedAudio("b.mp3")))
                },
                2,
            )
            assertEquals(listOf("read:a.mp3", "saved:a.mp3", "read:b.mp3", "saved:b.mp3"), events)
            assertEquals("成功导入 2 个音频", manager.message)
        }

    @Test
    fun softCancelAbortsUpstreamBeforeOpeningNextFile() =
        runBlocking {
            val (repo, store, _) = importTestInfra()
            val manager = ImportedAudioManager(repo)
            var readSecond = false
            store.onUpsert = { manager.requestImportCancellation() }
            manager.importSelection(
                flow {
                    emit(AudioImportSelectionItem.File(pickedAudio("a.mp3")))
                    readSecond = true
                    emit(AudioImportSelectionItem.File(pickedAudio("b.mp3")))
                },
                2,
            )
            assertFalse(readSecond)
            assertEquals(1, manager.tracks.size)
            assertEquals(1, manager.processedFiles)
            assertFalse(manager.busy)
        }
}
