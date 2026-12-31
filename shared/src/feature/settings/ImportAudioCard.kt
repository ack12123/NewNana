package com.tutupai.newnana.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tutupai.newnana.data.AudioImportValidator
import com.tutupai.newnana.player.import.AudioImportOperation
import com.tutupai.newnana.player.import.ImportedAudioManager
import com.tutupai.newnana.player.import.platformSupportsAudioImport
import com.tutupai.newnana.player.import.rememberAudioImportLauncher
import com.tutupai.newnana.ui.UiSpacing
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

private val PrimaryButtonVerticalPadding = 13.dp
private val PrimaryButtonPadding = PaddingValues(horizontal = UiSpacing.Lg, vertical = PrimaryButtonVerticalPadding)
private val StandardButtonPadding = PaddingValues(horizontal = UiSpacing.Lg, vertical = UiSpacing.SmPlus)
private val CardContentPadding = PaddingValues(start = UiSpacing.Lg, end = UiSpacing.Lg, bottom = UiSpacing.Lg)

/** 本地音频导入入口、进度状态与已导入列表；分组标题由外层提供。 */
@Composable
fun ImportAudioCard(
    manager: ImportedAudioManager,
    modifier: Modifier = Modifier,
    onImportedTrackDeleted: (String) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val launcher =
        rememberAudioImportLauncher(
            onPicked = { selection, total -> manager.importSelection(selection, total) },
            onCancelled = manager::cancelPicking,
            onError = manager::pickerFailed,
            onReading = manager::reportReading,
        )
    var showDetails by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(manager) { manager.refresh() }
    val colors = MiuixTheme.colorScheme
    val secondary = colors.onSurfaceVariantSummary
    val transparentText = transparentTextButtonColors(colors.primary)
    val rowPadding = PaddingValues(horizontal = UiSpacing.Lg, vertical = UiSpacing.None)

    if (!platformSupportsAudioImport) {
        Text(
            "Web 端暂不支持导入本地音频，可在 Android 版中使用。",
            modifier = modifier.fillMaxWidth().padding(horizontal = UiSpacing.Lg, vertical = UiSpacing.MdPlus),
            color = secondary,
            style = MiuixTheme.textStyles.body2,
        )
        return
    }

    Column(
        modifier.fillMaxWidth().padding(CardContentPadding),
        verticalArrangement = Arrangement.spacedBy(UiSpacing.Sm),
    ) {
        Text(
            AudioImportValidator.supportedFormatsDescription,
            color = secondary,
            style = MiuixTheme.textStyles.footnote1,
        )
        val importLabel =
            when (manager.operation) {
                AudioImportOperation.Idle -> {
                    "选择音频导入"
                }

                AudioImportOperation.Loading -> {
                    "读取中…"
                }

                AudioImportOperation.Picking -> {
                    "等待选择…"
                }

                AudioImportOperation.Reading, AudioImportOperation.Importing -> {
                    if (manager.cancellationRequested) "正在取消…" else "导入中…"
                }

                AudioImportOperation.Deleting -> {
                    "删除中…"
                }
            }
        Button(
            onClick = {
                if (manager.beginPicking()) launcher.launch()
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !manager.busy,
            minHeight = ImportPrimaryMinHeight,
            colors = ButtonDefaults.buttonColorsPrimary(),
            insideMargin = PrimaryButtonPadding,
        ) {
            Text(importLabel, style = MiuixTheme.textStyles.button)
        }
        manager.activeFileName?.let { name ->
            Text(
                "${(manager.processedFiles + 1).coerceAtMost(manager.totalFiles)} / ${manager.totalFiles} · $name",
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = secondary,
                style = MiuixTheme.textStyles.footnote1,
            )
        }
        if (manager.operation == AudioImportOperation.Picking || manager.operation == AudioImportOperation.Reading ||
            manager.operation == AudioImportOperation.Importing
        ) {
            TextButton(
                text = if (manager.operation == AudioImportOperation.Picking) "取消选择" else "取消导入",
                onClick = {
                    if (manager.operation == AudioImportOperation.Importing) manager.requestImportCancellation() else launcher.cancel()
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !manager.cancellationRequested,
                minHeight = ImportActionMinHeight,
                colors = transparentText,
                insideMargin = StandardButtonPadding,
            )
            if (manager.operation == AudioImportOperation.Importing) {
                Text(
                    "取消会停止后续文件；已入库音频会保留",
                    color = secondary,
                    style = MiuixTheme.textStyles.footnote2,
                )
            }
        }
        manager.loadError?.let { error ->
            Text(
                error,
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = colors.error,
                style = MiuixTheme.textStyles.footnote1,
            )
            TextButton(
                text = "重试读取",
                onClick = { scope.launch { manager.refresh() } },
                modifier = Modifier.fillMaxWidth(),
                enabled = !manager.busy,
                minHeight = ImportActionMinHeight,
                colors = transparentText,
                insideMargin = rowPadding,
            )
        }
        manager.message?.let { message ->
            Text(
                message,
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = if (manager.messageIsError) colors.error else secondary,
                style = MiuixTheme.textStyles.footnote1,
            )
        }
        if (manager.details.isNotEmpty()) {
            val detailsListState = rememberLazyListState()
            TextButton(
                text = if (showDetails) "收起详情" else "查看 ${manager.details.size} 项提示",
                onClick = { showDetails = !showDetails },
                modifier = Modifier.fillMaxWidth(),
                minHeight = ImportActionMinHeight,
                colors = transparentText,
                insideMargin = rowPadding,
            )
            if (showDetails) {
                LazyColumn(
                    state = detailsListState,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = ImportDetailsMaxHeight)
                            .overScrollVertical(),
                    overscrollEffect = null,
                ) {
                    items(manager.details) { detail ->
                        Text(
                            detail,
                            Modifier.padding(vertical = UiSpacing.Xs),
                            color = secondary,
                            style = MiuixTheme.textStyles.footnote1,
                        )
                    }
                }
            }
        }
        ImportedAudioTrackList(
            manager = manager,
            onImportedTrackDeleted = onImportedTrackDeleted,
        )
    }
}
