package com.tutupai.newnana.player.import

import androidx.compose.runtime.Composable
import com.tutupai.newnana.data.AudioFormat
import com.tutupai.newnana.data.AudioMetadata
import com.tutupai.newnana.data.ImportedTrack
import com.tutupai.newnana.util.AppLog
import kotlinx.coroutines.flow.Flow

actual val platformSupportsAudioImport: Boolean = false

@Composable
actual fun rememberAudioImportLauncher(
    onPicked: suspend (Flow<AudioImportSelectionItem>, Int) -> Unit,
    onCancelled: () -> Unit,
    onError: (String) -> Unit,
    onReading: (String, Int, Int) -> Unit,
): AudioImportLauncher {
    // 不把内存引用占位当作可播放、可持久化的 Web 导入支持。
    return AudioImportLauncher(launch = { onError("Web 端暂不支持导入本地音频") }, cancel = {})
}

actual fun createFileHasher(): FileHasher = WebFingerprintHasher()

/** Web 无 java.security：用 128 位 FNV-1a 变体生成内容指纹（去重够用，非加密强度）。 */
private class WebFingerprintHasher : FileHasher {
    override fun sha256(bytes: ByteArray): String {
        var h1 = 0xcbf29ce484222325uL
        var h2 = 0x9e3779b97f4a7c15uL
        val prime = 0x100000001b3uL
        for (b in bytes) {
            h1 = (h1 xor b.toULong()) * prime
            h2 = (h2 + b.toULong()) * prime
        }
        h2 = h2 xor bytes.size.toULong()
        return buildString {
            append(h1.toString(16).padStart(16, '0'))
            append(h2.toString(16).padStart(16, '0'))
        }
    }
}

actual fun createAudioMetadataReader(): AudioMetadataReader = WebMetadataReader()

/** Web 端无法可靠解析比特率/采样率；标题由上层回退为文件名，时长置 0。 */
private class WebMetadataReader : AudioMetadataReader {
    override suspend fun read(
        storedRef: String,
        format: AudioFormat,
    ): AudioMetadata {
        AppLog.w("MetaReader", "Web 端元数据提取受限：$storedRef", null)
        return AudioMetadata()
    }
}

actual fun createImportedAudioStore(): ImportedAudioStore = WebImportedAudioStore()

/** Web 端仅内存保存（会话级），不持久化音频字节与索引。 */
private class WebImportedAudioStore : ImportedAudioStore {
    private val items = mutableListOf<ImportedTrack>()

    override suspend fun saveAudio(
        bytes: ByteArray,
        fileName: String,
        format: AudioFormat,
    ): String {
        // Web 端不持久化音频字节，仅返回引用占位
        return "mem://$fileName"
    }

    override suspend fun upsert(track: ImportedTrack) {
        items.removeAll { it.id == track.id }
        items.add(0, track)
    }

    override suspend fun all(): List<ImportedTrack> = items.toList()

    override suspend fun findByHash(hash: String): ImportedTrack? = items.firstOrNull { it.contentHash == hash }

    override suspend fun delete(id: String): ImportedTrack? = throw UnsupportedOperationException("Web 端暂不支持删除本地音频")

    override suspend fun discardUnindexedAudio(storedRef: String) = Unit // 本来就没有保存字节
}
