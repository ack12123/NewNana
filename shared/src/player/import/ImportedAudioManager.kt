package com.tutupai.newnana.player.import

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tutupai.newnana.data.ImportResult
import com.tutupai.newnana.data.ImportedTrack
import com.tutupai.newnana.data.PickedAudio
import com.tutupai.newnana.util.AppLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

/** 单一导入状态宿主；持久化操作互斥，取消只停止后续文件，已完成入库保留。 */
class ImportedAudioManager(
    private val repo: ImportedAudioRepository,
) {
    private val mutations = Mutex()
    private var selectionWaitingForRefresh = false

    private class CancelledByUser : RuntimeException()

    var tracks by mutableStateOf<List<ImportedTrack>>(emptyList())
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var messageIsError by mutableStateOf(false)
        private set
    var details by mutableStateOf<List<String>>(emptyList())
        private set
    var loadError by mutableStateOf<String?>(null)
        private set
    var operation by mutableStateOf(AudioImportOperation.Idle)
        private set
    val busy: Boolean get() = operation != AudioImportOperation.Idle
    var processedFiles by mutableStateOf(0)
        private set
    var totalFiles by mutableStateOf(0)
        private set
    var activeFileName by mutableStateOf<String?>(null)
        private set
    var deletingId by mutableStateOf<String?>(null)
        private set
    var cancellationRequested by mutableStateOf(false)
        private set

    fun beginPicking(): Boolean {
        if (busy || mutations.isLocked) return false
        clearMessage()
        processedFiles = 0
        totalFiles = 0
        activeFileName = null
        cancellationRequested = false
        operation = AudioImportOperation.Picking
        return true
    }

    fun reportReading(
        fileName: String,
        position: Int,
        total: Int,
    ) {
        if (operation !in listOf(AudioImportOperation.Idle, AudioImportOperation.Picking, AudioImportOperation.Reading, AudioImportOperation.Importing)) return
        operation = AudioImportOperation.Reading
        activeFileName = fileName
        processedFiles = (position - 1).coerceAtLeast(0)
        totalFiles = total.coerceAtLeast(0)
    }

    fun cancelPicking() {
        if (operation != AudioImportOperation.Picking && operation != AudioImportOperation.Reading) return
        if (mutations.isLocked) {
            // 读取与收集由当前操作独占，完成文件在其 finally 中统一发布。
            cancellationRequested = true
            return
        }
        message = if (operation == AudioImportOperation.Picking) "已取消选择音频" else "已取消读取音频"
        messageIsError = false
        activeFileName = null
        operation = AudioImportOperation.Idle
    }

    fun pickerFailed(reason: String) {
        if (operation == AudioImportOperation.Importing || operation == AudioImportOperation.Deleting || operation == AudioImportOperation.Loading) return
        message = "选择或读取音频失败：$reason"
        messageIsError = true
        activeFileName = null
        operation = AudioImportOperation.Idle
    }

    fun requestImportCancellation() {
        if (operation == AudioImportOperation.Importing) cancellationRequested = true
    }

    suspend fun importFiles(
        files: List<PickedAudio>,
        readIssues: List<AudioImportIssue> = emptyList(),
    ) {
        if (files.isEmpty() && readIssues.isEmpty()) return
        importSelection(
            flow {
                readIssues.forEach { emit(AudioImportSelectionItem.Issue(it)) }
                files.forEach { emit(AudioImportSelectionItem.File(it)) }
            },
            files.size + readIssues.size,
        )
    }

    /** 依次读取 → 校验 → 去重 → 入库，多选时不常驻全部文件字节。 */
    suspend fun importSelection(
        selection: Flow<AudioImportSelectionItem>,
        total: Int,
    ) {
        if (operation == AudioImportOperation.Loading) {
            // Activity 重建后的结果可能早于根部的首次刷新到达。
            // 等待当前批次期间不收集新冷流，避免重复入队。
            if (selectionWaitingForRefresh) return
            selectionWaitingForRefresh = true
            try {
                mutations.lock()
            } finally {
                selectionWaitingForRefresh = false
            }
        } else {
            if (busy && operation != AudioImportOperation.Picking && operation != AudioImportOperation.Reading) return
            if (!mutations.tryLock()) return
        }
        operation = AudioImportOperation.Importing
        cancellationRequested = false
        totalFiles = total.coerceAtLeast(0)
        processedFiles = 0
        details = emptyList()
        message = null
        messageIsError = false
        var ok = 0
        var dup = 0
        var rej = 0
        var err = 0
        val added = ArrayList<ImportedTrack>()

        try {
            selection.collect { item ->
                if (cancellationRequested) throw CancelledByUser()
                currentCoroutineContext().ensureActive()
                when (item) {
                    is AudioImportSelectionItem.Issue -> {
                        val issue = item.issue
                        activeFileName = issue.fileName
                        if (issue.rejected) rej++ else err++
                        details = details + "${issue.fileName}：${issue.reason}"
                    }

                    is AudioImportSelectionItem.File -> {
                        operation = AudioImportOperation.Importing
                        val file = item.audio
                        activeFileName = file.fileName
                        when (val result = repo.import(file.fileName, file.bytes)) {
                            is ImportResult.Success -> {
                                ok++
                                added.add(result.track)
                            }

                            is ImportResult.Duplicate -> {
                                dup++
                                details = details + "${file.fileName}：已存在（${result.existingFileName}）"
                            }

                            is ImportResult.Rejected -> {
                                rej++
                                details = details + "${file.fileName}：${result.reason}"
                            }

                            is ImportResult.Error -> {
                                err++
                                details = details + "${file.fileName}：${result.message}"
                                AppLog.e("ImportMgr", result.message, null)
                            }
                        }
                    }
                }
                processedFiles++
                // 先中断上游，避免继续打开并读取下一个所选文件。
                if (cancellationRequested) throw CancelledByUser()
            }
            message = buildImportSummary(ok, dup, rej, err)
            messageIsError = err > 0 || rej > 0
        } catch (_: CancelledByUser) {
            message = cancelledImportSummary(ok, dup, rej, err)
        } catch (e: CancellationException) {
            message = cancelledImportSummary(ok, dup, rej, err)
            throw e
        } catch (e: Exception) {
            err++
            details = details + (e.message ?: "导入失败")
            message = buildImportSummary(ok, dup, rej, err)
            messageIsError = true
        } finally {
            if (added.isNotEmpty()) {
                val newIds = added.map { it.id }.toSet()
                tracks = added.distinctBy { it.id } + tracks.filterNot { it.id in newIds }
            }
            activeFileName = null
            cancellationRequested = false
            operation = AudioImportOperation.Idle
            mutations.unlock()
        }
    }

    suspend fun refresh() {
        if (busy || !mutations.tryLock()) return
        operation = AudioImportOperation.Loading
        try {
            tracks = repo.loadAll()
            loadError = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 索引损坏是错误而不是空库，不能因此擦掉界面上的最后一次列表。
            loadError = "读取已导入音频失败：${e.message ?: "无法读取索引"}"
            AppLog.e("ImportMgr", loadError.orEmpty(), e)
        } finally {
            operation = AudioImportOperation.Idle
            mutations.unlock()
        }
    }

    suspend fun deleteTrack(id: String): ImportedAudioDeleteResult {
        if (busy || !mutations.tryLock()) return ImportedAudioDeleteResult.Busy
        operation = AudioImportOperation.Deleting
        deletingId = id
        message = null
        messageIsError = false
        details = emptyList()
        try {
            currentCoroutineContext().ensureActive()
            // 已确认的文件/索引变更必须完成，即使设置页条目离开了组合。
            return withContext(NonCancellable) {
                val result = repo.delete(id)
                when (result) {
                    is ImportedAudioDeleteResult.Deleted -> {
                        tracks = tracks.filterNot { it.id == id }
                        val title = result.track.title.ifBlank { result.track.fileName }
                        message = "已删除「$title」"
                    }

                    ImportedAudioDeleteResult.NotFound -> {
                        tracks = tracks.filterNot { it.id == id }
                        message = "该音频已不存在"
                    }

                    is ImportedAudioDeleteResult.Error -> {
                        message = "删除失败：${result.message}"
                        messageIsError = true
                    }

                    ImportedAudioDeleteResult.Busy -> {}
                }
                result
            }
        } finally {
            deletingId = null
            operation = AudioImportOperation.Idle
            mutations.unlock()
        }
    }

    fun showDeleteCancelled() {
        if (busy) return
        clearMessage()
        message = "已取消删除"
    }

    fun clearMessage() {
        message = null
        messageIsError = false
        details = emptyList()
    }

    fun showWebUnsupported() {
        message = "Web 端暂不支持导入本地音频"
        messageIsError = false
    }
}
