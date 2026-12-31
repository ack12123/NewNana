package com.tutupai.newnana.player.import

import com.tutupai.newnana.data.AudioFormat
import com.tutupai.newnana.data.ImportedTrack
import com.tutupai.newnana.data.PickedAudio
import com.tutupai.newnana.testing.FakeAudioMetadataReader
import com.tutupai.newnana.testing.FakeFileHasher
import com.tutupai.newnana.testing.FakeImportedAudioStore

internal fun importTestInfra(
    throwOnSave: Exception? = null,
    onUpsert: (suspend (ImportedTrack) -> Unit)? = null,
): Triple<ImportedAudioRepository, FakeImportedAudioStore, FakeFileHasher> {
    val store =
        FakeImportedAudioStore(throwOnSave = throwOnSave).apply {
            this.onUpsert = onUpsert
        }
    val hasher = FakeFileHasher()
    val repo =
        ImportedAudioRepository(
            reader = FakeAudioMetadataReader(),
            store = store,
            hasher = hasher,
        )
    return Triple(repo, store, hasher)
}

internal fun pickedAudio(
    name: String,
    content: Int = name.hashCode(),
) = PickedAudio(fileName = name, bytes = ByteArray(16) { (content + it).toByte() })

/** 同文件名的另一份实例（内容一致 → 同哈希 → 重复分支）。 */
internal fun samePickedAgain(name: String) = pickedAudio(name)

internal fun importTestTrack(
    id: String,
    fileName: String,
    title: String,
) = ImportedTrack(
    id = id,
    fileName = fileName,
    format = AudioFormat.MP3,
    sizeBytes = 1L,
    contentHash = id,
    title = title,
    artist = null,
    durationMs = 0L,
    bitrateBps = 0,
    sampleRateHz = 0,
    storedRef = "fake://storage/$fileName",
)
