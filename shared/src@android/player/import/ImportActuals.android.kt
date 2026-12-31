package com.tutupai.newnana.player.import

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.tutupai.newnana.data.AudioImportValidator
import com.tutupai.newnana.data.PickedAudio
import com.tutupai.newnana.data.ValidationResult
import com.tutupai.newnana.util.AppLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

actual val platformSupportsAudioImport: Boolean = true

private const val INITIAL_BUFFER_BYTES = 32_768L
private const val READ_BUFFER_BYTES = 16_384
private const val UNKNOWN_SIZE_BYTES = 1L

@Composable
actual fun rememberAudioImportLauncher(
    onPicked: suspend (Flow<AudioImportSelectionItem>, Int) -> Unit,
    onCancelled: () -> Unit,
    onError: (String) -> Unit,
    onReading: (String, Int, Int) -> Unit,
): AudioImportLauncher {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnPicked by rememberUpdatedState(onPicked)
    val currentOnCancelled by rememberUpdatedState(onCancelled)
    val currentOnError by rememberUpdatedState(onError)
    val currentOnReading by rememberUpdatedState(onReading)
    var awaitingResult by rememberSaveable { mutableStateOf(false) }
    var ignoreResult by rememberSaveable { mutableStateOf(false) }
    var readingJob by remember { mutableStateOf<Job?>(null) }
    var generation by remember { mutableIntStateOf(0) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
            awaitingResult = false
            if (ignoreResult) {
                ignoreResult = false
            } else if (uris.isEmpty()) {
                currentOnCancelled()
            } else {
                val session = generation
                readingJob =
                    scope.launch {
                        try {
                            val selection: Flow<AudioImportSelectionItem> =
                                flow {
                                    uris.forEachIndexed { index, uri ->
                                        currentCoroutineContext().ensureActive()
                                        var name = "音频 ${index + 1}"
                                        val item =
                                            try {
                                                currentOnReading(name, index + 1, uris.size)
                                                val info = withContext(Dispatchers.IO) { queryAudioInfo(context, uri) }
                                                name = info.first
                                                currentOnReading(name, index + 1, uris.size)
                                                // 先按格式与已知大小拦截，避免无效分配；缺失或虚报的 SIZE 交给后续有界读取兜底。
                                                val early = AudioImportValidator.validate(name, info.second ?: UNKNOWN_SIZE_BYTES)
                                                if (early is ValidationResult.Rejected) {
                                                    AudioImportSelectionItem.Issue(AudioImportIssue(name, early.reason, rejected = true))
                                                } else {
                                                    val bytes =
                                                        withContext(Dispatchers.IO) {
                                                            context.contentResolver.openInputStream(uri)?.use { readAudioBytesBounded(it) }
                                                                ?: throw IOException("无法打开音频文件")
                                                        }
                                                    when (val checked = AudioImportValidator.validate(name, bytes.size.toLong())) {
                                                        is ValidationResult.Accepted -> AudioImportSelectionItem.File(PickedAudio(name, bytes))
                                                        is ValidationResult.Rejected -> AudioImportSelectionItem.Issue(AudioImportIssue(name, checked.reason, rejected = true))
                                                    }
                                                }
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (e: AudioReadLimitException) {
                                                AudioImportSelectionItem.Issue(AudioImportIssue(name, e.message.orEmpty(), rejected = true))
                                            } catch (e: Exception) {
                                                AppLog.e("ImportLauncher", "读取失败：$uri", e)
                                                AudioImportSelectionItem.Issue(AudioImportIssue(name, e.message ?: "无法读取音频"))
                                            }
                                        // emit 放在读取错误处理之外，让收集方的取消与异常原样传播。
                                        emit(item)
                                    }
                                }
                            if (session == generation) currentOnPicked(selection, uris.size)
                        } catch (e: CancellationException) {
                            if (session == generation) currentOnCancelled()
                            throw e
                        } catch (e: Exception) {
                            if (session == generation) currentOnError(e.message ?: "无法读取所选音频")
                        } finally {
                            if (session == generation) readingJob = null
                        }
                    }
            }
        }
    DisposableEffect(Unit) {
        onDispose {
            generation++
            readingJob?.cancel()
            currentOnCancelled()
        }
    }
    return remember(launcher, scope) {
        AudioImportLauncher(launch = {
            if (awaitingResult) {
                currentOnError("请先关闭当前文件选择器")
            } else if (readingJob?.isActive != true) {
                generation++
                ignoreResult = false
                awaitingResult = true
                try {
                    launcher.launch(arrayOf("audio/*"))
                } catch (e: Exception) {
                    awaitingResult = false
                    currentOnError(e.message ?: "无法打开文件选择器")
                }
            }
        }, cancel = {
            generation++ // 已取消的旧读取任务不能再把结果写进下一次选择。
            if (awaitingResult) ignoreResult = true
            readingJob?.cancel()
            currentOnCancelled()
        })
    }
}

private fun queryAudioInfo(
    context: Context,
    uri: Uri,
): Pair<String, Long?> {
    var name: String? = null
    var size: Long? = null
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeColumn = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (nameColumn >= 0 && !cursor.isNull(nameColumn)) name = cursor.getString(nameColumn)
            if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) size = cursor.getLong(sizeColumn).takeIf { it >= 0L }
        }
    }
    return (name?.takeIf { it.isNotBlank() } ?: "audio_${System.currentTimeMillis()}") to size
}

internal class AudioReadLimitException(
    message: String,
) : IOException(message)

/** 即使 SIZE 缺失或虚报，也不能把无界的提供方输入流直接读进内存。 */
internal suspend fun readAudioBytesBounded(
    input: InputStream,
    maxBytes: Long = AudioImportValidator.MAX_SIZE_BYTES,
): ByteArray {
    require(maxBytes in 1L..Int.MAX_VALUE.toLong())
    val output = ByteArrayOutputStream(minOf(maxBytes, INITIAL_BUFFER_BYTES).toInt())
    val buffer = ByteArray(READ_BUFFER_BYTES)
    var total = 0L
    while (true) {
        currentCoroutineContext().ensureActive()
        val count = input.read(buffer, 0, minOf(buffer.size.toLong(), maxBytes - total + 1L).toInt())
        if (count < 0) break
        if (count == 0) continue
        total += count
        if (total > maxBytes) throw AudioReadLimitException("文件超过 ${AudioImportValidator.MAX_SIZE_MB}MB 上限")
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}
