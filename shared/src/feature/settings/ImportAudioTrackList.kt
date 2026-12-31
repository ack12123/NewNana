package com.tutupai.newnana.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import com.tutupai.newnana.data.importedTrackPath
import com.tutupai.newnana.player.import.ImportedAudioDeleteResult
import com.tutupai.newnana.player.import.ImportedAudioManager
import com.tutupai.newnana.ui.UiSpacing
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

private val TrackRowPadding = PaddingValues(vertical = UiSpacing.Sm)
private val DeleteButtonPadding = PaddingValues(horizontal = UiSpacing.SmPlus, vertical = UiSpacing.None)
private val ConfirmButtonPadding = PaddingValues(horizontal = UiSpacing.Md, vertical = UiSpacing.None)

/** 已导入音频列表：行内删除需二次确认，列表高度受限并走官方越界滚动。 */
@Composable
internal fun ImportedAudioTrackList(
    manager: ImportedAudioManager,
    onImportedTrackDeleted: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val currentOnDeleted by rememberUpdatedState(onImportedTrackDeleted)
    var confirmingId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(manager.tracks, confirmingId) {
        if (confirmingId != null && manager.tracks.none { it.id == confirmingId }) confirmingId = null
    }
    val colors = MiuixTheme.colorScheme
    val secondary = colors.onSurfaceVariantSummary
    val transparentDanger = transparentTextButtonColors(colors.error)
    val transparentNeutral = transparentTextButtonColors(colors.onSurface)

    if (manager.tracks.isEmpty()) {
        if (!manager.busy && manager.loadError == null) {
            Text("尚未导入音频", color = secondary, style = MiuixTheme.textStyles.footnote1)
        }
        return
    }

    Text("已导入 ${manager.tracks.size} 个音频", color = secondary, style = MiuixTheme.textStyles.footnote1)
    val tracksListState = rememberLazyListState()
    LazyColumn(
        state = tracksListState,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(max = ImportTrackListMaxHeight)
                .overScrollVertical(),
        overscrollEffect = null,
    ) {
        items(manager.tracks, key = { it.id }) { track ->
            val title = track.title.ifBlank { track.fileName.substringBeforeLast('.') }
            Column(Modifier.fillMaxWidth().padding(TrackRowPadding)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            title,
                            style = MiuixTheme.textStyles.body1,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            listOfNotNull(
                                track.artist?.takeIf { it.isNotBlank() },
                                importedAudioMetadataSummary(track),
                            ).joinToString(" · "),
                            color = secondary,
                            style = MiuixTheme.textStyles.footnote1,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(
                        text = "删除",
                        onClick = { confirmingId = track.id },
                        modifier = Modifier.semantics { contentDescription = "删除已导入音频：$title" },
                        enabled = !manager.busy,
                        minWidth = UiSpacing.None,
                        minHeight = ImportActionMinHeight,
                        colors = transparentDanger,
                        insideMargin = DeleteButtonPadding,
                    )
                }
                if (manager.deletingId == track.id) {
                    Text(
                        "正在删除「$title」…",
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MiuixTheme.textStyles.footnote1,
                    )
                }
                if (confirmingId == track.id) {
                    Column(Modifier.fillMaxWidth().semantics { stateDescription = "正在确认删除" }) {
                        Text(
                            "确认删除「$title」？此操作无法撤销。",
                            color = secondary,
                            style = MiuixTheme.textStyles.footnote1,
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(
                                text = "取消",
                                onClick = {
                                    confirmingId = null
                                    manager.showDeleteCancelled()
                                },
                                enabled = !manager.busy,
                                minWidth = UiSpacing.None,
                                minHeight = ImportActionMinHeight,
                                colors = transparentNeutral,
                                insideMargin = ConfirmButtonPadding,
                            )
                            TextButton(
                                text = "确认删除",
                                onClick = {
                                    confirmingId = null
                                    scope.launch {
                                        val result = manager.deleteTrack(track.id)
                                        if (result is ImportedAudioDeleteResult.Deleted) {
                                            currentOnDeleted(importedTrackPath(result.track.storedRef))
                                        }
                                    }
                                },
                                modifier = Modifier.semantics { contentDescription = "确认删除已导入音频：$title" },
                                enabled = !manager.busy,
                                minWidth = UiSpacing.None,
                                minHeight = ImportActionMinHeight,
                                colors = transparentDanger,
                                insideMargin = ConfirmButtonPadding,
                            )
                        }
                    }
                }
            }
        }
    }
}
