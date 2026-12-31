package com.tutupai.newnana.player.import

import com.tutupai.newnana.data.AudioFormat
import com.tutupai.newnana.data.AudioMetadata
import com.tutupai.newnana.data.ImportResult
import com.tutupai.newnana.data.ImportedTrack
import com.tutupai.newnana.testing.FakeAudioMetadataReader
import com.tutupai.newnana.testing.FakeFileHasher
import com.tutupai.newnana.testing.FakeImportedAudioStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * ImportedAudioRepository 单测：编排链路（校验 → 哈希 → 去重 → 保存 → 元数据 → 记录）。
 * AppLog 走 android.util.Log，需 Robolectric；suspend 用 runBlocking 驱动。
 */
@RunWith(RobolectricTestRunner::class)
class ImportedAudioRepositoryTest {
    private fun repo(
        reader: FakeAudioMetadataReader = FakeAudioMetadataReader(),
        store: FakeImportedAudioStore = FakeImportedAudioStore(),
        hasher: FakeFileHasher = FakeFileHasher(),
    ) = ImportedAudioRepository(reader = reader, store = store, hasher = hasher) to
        Triple(reader, store, hasher)

    private fun bytes(size: Int = 64) = ByteArray(size) { it.toByte() }

    @Test
    fun importSuccessBuildsTrackAndPersists() =
        runBlocking {
            val (repository, infra) = repo()
            val (reader, store, _) = infra
            reader.metadata =
                AudioMetadata(
                    title = "娜娜金曲",
                    artist = "娜娜",
                    durationMs = 1234L,
                    bitrateBps = 128000,
                    sampleRateHz = 44100,
                )
            val result = repository.import("娜娜.mp3", bytes())
            assertIs<ImportResult.Success>(result)
            val t = result.track
            assertEquals("娜娜金曲", t.title)
            assertEquals("娜娜", t.artist)
            assertEquals(AudioFormat.MP3, t.format)
            assertEquals(64L, t.sizeBytes)
            assertEquals(1234L, t.durationMs)
            assertEquals(128000, t.bitrateBps)
            assertEquals(44100, t.sampleRateHz)
            assertEquals("fake://storage/娜娜.mp3", t.storedRef)
            assertTrue(t.contentHash.startsWith("sha256:"), "id/contentHash 应来自 hasher")
            assertEquals(t.contentHash, t.id)
            assertEquals(1, store.upserted.size)
            assertEquals(1, store.savedBytes.size)
            assertEquals(listOf("fake://storage/娜娜.mp3"), reader.readRefs)
        }

    @Test
    fun importFallsBackToFileNameWhenTitleBlank() =
        runBlocking {
            val (repository, infra) = repo()
            infra.first.metadata = AudioMetadata(title = "   ", artist = "")
            val result = repository.import("我的文件.mp3", bytes())
            assertIs<ImportResult.Success>(result)
            assertEquals("我的文件", result.track.title)
            assertEquals(null, result.track.artist, "空白 artist 应归一为 null")
        }

    @Test
    fun importRejectsInvalidFilesBeforeTouchingStore() =
        runBlocking {
            val (repository, infra) = repo()
            val (_, store, _) = infra
            assertIs<ImportResult.Rejected>(repository.import("notes.txt", bytes()))
            val empty = repository.import("empty.mp3", ByteArray(0))
            val rejected = assertIs<ImportResult.Rejected>(empty)
            assertTrue(rejected.reason.contains("空"), rejected.reason)
            assertTrue(store.savedBytes.isEmpty(), "拒绝的导入不应写存储")
            assertTrue(store.upserted.isEmpty())
        }

    @Test
    fun importDuplicateReturnsExistingFileNameWithoutSaving() =
        runBlocking {
            val (repository, infra) = repo()
            val (_, store, hasher) = infra
            val content = bytes()
            store.preSeed(
                ImportedTrack(
                    id = "old",
                    fileName = "旧版.mp3",
                    format = AudioFormat.MP3,
                    sizeBytes = 10L,
                    contentHash = hasher.sha256(content),
                    title = "旧版",
                    artist = null,
                    durationMs = 0L,
                    bitrateBps = 0,
                    sampleRateHz = 0,
                    storedRef = "fake://storage/旧版.mp3",
                ),
            )
            val result = repository.import("新版.mp3", content)
            assertIs<ImportResult.Duplicate>(result)
            assertEquals("旧版.mp3", result.existingFileName)
            assertTrue(store.savedBytes.isEmpty(), "重复内容不应重复落盘")
            assertTrue(store.upserted.isEmpty())
        }

    @Test
    fun importMetadataReadFailureFallsBackToFileNameTitle() =
        runBlocking {
            val (repository, infra) = repo()
            infra.first.throwOnRead = RuntimeException("读不了")
            val result = repository.import("fallback.mp3", bytes())
            assertIs<ImportResult.Success>(result, "元数据失败不应阻断入库")
            assertEquals("fallback", result.track.title)
        }

    @Test
    fun importStoreSaveFailureReturnsError() =
        runBlocking {
            val (repository, infra) = repo()
            infra.second.throwOnSave = RuntimeException("磁盘满了")
            val result = repository.import("x.mp3", bytes())
            assertIs<ImportResult.Error>(result)
            assertEquals("磁盘满了", result.message)
        }

    @Test
    fun importHashFailureReturnsError() =
        runBlocking {
            val (repository, infra) = repo()
            infra.third.throwOnHash = RuntimeException("hash 炸了")
            val result = repository.import("x.mp3", bytes())
            val error = assertIs<ImportResult.Error>(result)
            assertEquals("hash 炸了", error.message)
        }

    @Test
    fun deleteRemovesExistingTrackAndReturnsItsPlaybackReference() =
        runBlocking {
            val (repository, infra) = repo()
            val imported = assertIs<ImportResult.Success>(repository.import("keep.mp3", bytes())).track
            val result = assertIs<ImportedAudioDeleteResult.Deleted>(repository.delete(imported.id))
            assertEquals(imported, result.track)
            assertTrue(repository.loadAll().isEmpty())
            assertEquals(listOf(imported.id), infra.second.deleteCalls)
        }

    @Test
    fun failedIndexWriteReclaimsOnlyTheUnindexedFile() =
        runBlocking {
            val (repository, infra) = repo()
            infra.second.throwOnUpsert = IllegalStateException("索引无法写入")
            assertIs<ImportResult.Error>(repository.import("failed.mp3", bytes()))
            assertEquals(listOf("fake://storage/failed.mp3"), infra.second.discardedRefs)
            assertTrue(repository.loadAll().isEmpty())
        }

    @Test
    fun metadataCancellationIsNotSwallowedAsSuccessfulFallback() =
        runBlocking {
            val (repository, infra) = repo()
            infra.first.throwOnRead = CancellationException("cancel")
            var cancelled = false
            try {
                repository.import("cancel.mp3", bytes())
            } catch (_: CancellationException) {
                cancelled = true
            }
            assertTrue(cancelled)
            assertTrue(infra.second.upserted.isEmpty())
            assertEquals(listOf("fake://storage/cancel.mp3"), infra.second.discardedRefs)
        }
}
