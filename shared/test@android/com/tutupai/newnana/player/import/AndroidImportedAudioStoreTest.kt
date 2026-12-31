package com.tutupai.newnana.player.import

import com.tutupai.newnana.data.AudioFormat
import com.tutupai.newnana.data.ImportedTrack
import com.tutupai.newnana.testing.AndroidAtomicFileRenameShadow
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Real private-directory/index behavior; no audio engine or system picker is launched. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, shadows = [AndroidAtomicFileRenameShadow::class])
class AndroidImportedAudioStoreTest {
    @get:Rule val temporary = TemporaryFolder()

    private fun track(
        id: String,
        storedRef: String,
    ) = ImportedTrack(
        id = id,
        fileName = "$id.mp3",
        format = AudioFormat.MP3,
        sizeBytes = 4L,
        contentHash = id,
        title = "标题$id",
        artist = "艺术家",
        durationMs = 125_000L,
        bitrateBps = 128_000,
        sampleRateHz = 44_100,
        storedRef = storedRef,
    )

    @Test
    fun successfulDeleteRemovesOnlyTheSelectedFileAndIndexRow() =
        runBlocking {
            val directory = temporary.newFolder("imports")
            val store = AndroidImportedAudioStore(directory)
            val first = track("a", store.saveAudio(byteArrayOf(1, 2), "a.mp3", AudioFormat.MP3))
            val second = track("b", store.saveAudio(byteArrayOf(3, 4), "b.mp3", AudioFormat.MP3))
            store.upsert(first)
            store.upsert(second)
            assertEquals(first, store.delete(first.id))
            assertFalse(File(first.storedRef).exists())
            assertTrue(File(second.storedRef).isFile)
            assertEquals(listOf(second), AndroidImportedAudioStore(directory).all())
            val row = JSONArray(File(directory, "index.json").readText()).getJSONObject(0)
            assertEquals(
                setOf(
                    "id",
                    "fileName",
                    "format",
                    "sizeBytes",
                    "contentHash",
                    "title",
                    "artist",
                    "durationMs",
                    "bitrateBps",
                    "sampleRateHz",
                    "storedRef",
                ),
                row.keys().asSequence().toSet(),
            )
        }

    @Test
    fun notFoundLeavesExistingFileAndIndexUnchanged() =
        runBlocking {
            val directory = temporary.newFolder("imports")
            val store = AndroidImportedAudioStore(directory)
            val retained = track("a", store.saveAudio(byteArrayOf(1), "a.mp3", AudioFormat.MP3))
            store.upsert(retained)
            val before = File(directory, "index.json").readText()
            assertNull(store.delete("missing"))
            assertTrue(File(retained.storedRef).exists())
            assertEquals(before, File(directory, "index.json").readText())
        }

    @Test
    fun corruptIndexCannotBeOverwrittenOrPresentedAsAnEmptyLibrary() =
        runBlocking {
            val directory = temporary.newFolder("imports")
            val store = AndroidImportedAudioStore(directory)
            val ref = store.saveAudio(byteArrayOf(1), "a.mp3", AudioFormat.MP3)
            val index = File(directory, "index.json").apply { writeText("invalid-json") }
            assertFailsWith<IOException> { store.delete("a") }
            assertFailsWith<IOException> { store.all() }
            assertTrue(File(ref).exists())
            assertEquals("invalid-json", index.readText())
        }

    @Test
    fun outsideFileAndIndexReferencesAreRejectedWithoutDeletion() =
        runBlocking {
            val directory = temporary.newFolder("imports")
            val store = AndroidImportedAudioStore(directory)
            val outside = temporary.newFile("outside.mp3").apply { writeBytes(byteArrayOf(1)) }
            val outsideRecord = track("outside", outside.absolutePath)
            store.upsert(outsideRecord)
            assertFailsWith<IOException> { store.delete(outsideRecord.id) }
            assertTrue(outside.exists())
            val indexRecord = track("index", File(directory, "index.json").absolutePath)
            store.upsert(indexRecord)
            assertFailsWith<IOException> { store.delete(indexRecord.id) }
            assertEquals(setOf("outside", "index"), store.all().map { it.id }.toSet())
        }

    @Test
    fun directoryReferenceCannotTriggerRecursiveDeletion() =
        runBlocking {
            val directory = temporary.newFolder("imports")
            val nested = File(directory, "not-an-audio-file").apply { mkdir() }
            val retained = track("directory", nested.absolutePath)
            val store = AndroidImportedAudioStore(directory)
            store.upsert(retained)
            assertFailsWith<IOException> { store.delete(retained.id) }
            assertTrue(nested.isDirectory)
            assertEquals(listOf(retained), store.all())
        }

    @Test
    fun indexWriteFailureRollsTheAudioFileBack() =
        runBlocking {
            val directory = temporary.newFolder("imports")
            val store = AndroidImportedAudioStore(directory)
            val retained = track("a", store.saveAudio(byteArrayOf(1), "a.mp3", AudioFormat.MP3))
            store.upsert(retained)
            val before = File(directory, "index.json").readText()
            // Android 33 AtomicFile writes .new; a nonempty directory deterministically blocks the write.
            val blocked = File(directory, "index.json.new").apply { mkdir() }
            File(blocked, "block").writeText("block")
            assertFailsWith<IOException> { store.delete(retained.id) }
            assertTrue(File(retained.storedRef).isFile)
            assertFalse(File(retained.storedRef + ".pending-delete").exists())
            assertEquals(before, File(directory, "index.json").readText())
        }

    @Test
    fun interruptedDeletionBeforeIndexCommitIsRecovered() =
        runBlocking {
            val directory = temporary.newFolder("imports")
            val store = AndroidImportedAudioStore(directory)
            val retained = track("a", store.saveAudio(byteArrayOf(1), "a.mp3", AudioFormat.MP3))
            store.upsert(retained)
            val original = File(retained.storedRef).canonicalFile
            val pending = File(original.absolutePath + ".pending-delete").canonicalFile
            assertEquals(directory.canonicalFile, original.parentFile)
            assertEquals(directory.canonicalFile, pending.parentFile)
            assertTrue(original.renameTo(pending))
            assertEquals(listOf(retained), AndroidImportedAudioStore(directory).all())
            assertTrue(original.isFile)
            assertFalse(pending.exists())
        }

    @Test
    fun interruptedDeletionAfterIndexCommitIsCompleted() =
        runBlocking {
            val directory = temporary.newFolder("imports")
            val store = AndroidImportedAudioStore(directory)
            val ref = store.saveAudio(byteArrayOf(1), "a.mp3", AudioFormat.MP3)
            val original = File(ref).canonicalFile
            val pending = File(ref + ".pending-delete").canonicalFile
            assertEquals(directory.canonicalFile, original.parentFile)
            assertEquals(directory.canonicalFile, pending.parentFile)
            assertTrue(original.renameTo(pending))
            File(directory, "index.json").writeText("[]")
            assertTrue(AndroidImportedAudioStore(directory).all().isEmpty())
            assertFalse(original.exists())
            assertFalse(pending.exists())
        }

    @Test
    fun sharedReferenceIsKeptUntilTheLastIndexRowIsDeleted() =
        runBlocking {
            val directory = temporary.newFolder("imports")
            val store = AndroidImportedAudioStore(directory)
            val ref = store.saveAudio(byteArrayOf(1), "same.mp3", AudioFormat.MP3)
            val first = track("a", ref)
            val second = track("b", ref)
            store.upsert(first)
            store.upsert(second)
            assertEquals(first, store.delete("a"))
            assertTrue(File(ref).isFile)
            assertEquals(listOf(second), store.all())
            assertEquals(second, store.delete("b"))
            assertFalse(File(ref).exists())
        }

    @Test
    fun legacyJsonMetadataAndNullableArtistRoundTripWithoutMigration() =
        runBlocking {
            val directory = temporary.newFolder("imports")
            val original = track("legacy", File(directory, "legacy.mp3").absolutePath).copy(artist = null)
            val legacy =
                JSONObject().apply {
                    put("id", original.id)
                    put("fileName", original.fileName)
                    put("format", "MP3")
                    put("sizeBytes", original.sizeBytes)
                    put("contentHash", original.contentHash)
                    put("title", original.title)
                    put("artist", JSONObject.NULL)
                    put("durationMs", original.durationMs)
                    put("bitrateBps", original.bitrateBps)
                    put("sampleRateHz", original.sampleRateHz)
                    put("storedRef", original.storedRef)
                }
            File(directory, "index.json").writeText(JSONArray().put(legacy).toString())
            val store = AndroidImportedAudioStore(directory)
            assertEquals(listOf(original), store.all())
            store.upsert(original)
            assertEquals(listOf(original), AndroidImportedAudioStore(directory).all())
            assertTrue(JSONArray(File(directory, "index.json").readText()).getJSONObject(0).isNull("artist"))
        }
}
