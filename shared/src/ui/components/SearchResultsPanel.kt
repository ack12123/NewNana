package com.tutupai.newnana.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.tutupai.newnana.data.Track
import com.tutupai.newnana.player.PlayerController
import com.tutupai.newnana.ui.PlayerDockSpec
import com.tutupai.newnana.ui.UiRadius
import com.tutupai.newnana.ui.UiSpacing
import com.tutupai.newnana.ui.handCursor
import com.tutupai.newnana.ui.rememberGlassMaterial
import com.tutupai.newnana.ui.rememberGlassPanel
import com.tutupai.newnana.ui.rememberGlassStroke
import com.tutupai.newnana.ui.rememberGlassStyle
import com.tutupai.newnana.util.AppLog
import com.tutupai.newnana.util.AppLogTag
import top.yukonga.miuix.kmp.anim.folmeSpring
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val PANEL_SPRING_DAMPING = 0.85f
private const val PANEL_SPRING_RESPONSE = 0.28f
private val SearchResultsPanelMaxHeight = 320.dp
private val SearchResultsPanelShape = GlassShape(PlayerDockSpec.SearchResultsCorner)
private val SearchResultsPanelEnter =
    expandVertically(folmeSpring<IntSize>(damping = PANEL_SPRING_DAMPING, response = PANEL_SPRING_RESPONSE)) +
        fadeIn(folmeSpring<Float>(damping = PANEL_SPRING_DAMPING, response = PANEL_SPRING_RESPONSE))
private val SearchResultsPanelExit =
    shrinkVertically(folmeSpring<IntSize>(damping = PANEL_SPRING_DAMPING, response = PANEL_SPRING_RESPONSE)) +
        fadeOut(folmeSpring<Float>(damping = PANEL_SPRING_DAMPING, response = PANEL_SPRING_RESPONSE))

private val HeaderPadding = PaddingValues(horizontal = UiSpacing.Md, vertical = UiSpacing.Md)
private val EmptyResultPadding = PaddingValues(horizontal = UiSpacing.Md, vertical = UiSpacing.Md)

/** 在页面内容 overlay 槽中定位搜索结果玻璃面板：悬浮于停靠栏/播放条上方且不改变页面布局高度。 */
@Composable
internal fun SearchResultsOverlay(
    query: TextFieldState,
    expanded: Boolean,
    fuzzy: Boolean,
    onFuzzyChange: (Boolean) -> Unit,
    resultCount: Int,
    totalCount: Int,
    matches: List<Track>,
    controller: PlayerController?,
    padding: PaddingValues,
    backdrop: Backdrop?,
) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val text = query.text.toString()
    val hasQuery = text.isNotBlank()
    val summary = if (totalCount != resultCount) "$resultCount / $totalCount 条" else "$resultCount 条"
    val style = rememberGlassStyle()
    val material = rememberGlassMaterial()
    val stroke = rememberGlassStroke()

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding() + UiSpacing.Sm,
                ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        SearchResultsPanel(
            visible = expanded && hasQuery,
            summary = summary,
            fuzzy = fuzzy,
            onFuzzyChange = { enabled ->
                AppLog.i(AppLogTag.BEHAVIOR) { "搜索面板模糊匹配开关 → $enabled" }
                onFuzzyChange(enabled)
            },
            resultCount = resultCount,
            matches = if (hasQuery) matches else emptyList(),
            controller = controller,
            onPlayResult = { track ->
                AppLog.i(AppLogTag.SEARCH) { "点击搜索结果播放：${track.name}" }
                focus.clearFocus()
                keyboard?.hide()
                controller?.toggle(track)
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = UiSpacing.Md),
            backdrop = backdrop,
            style = style,
            material = material,
            stroke = stroke,
        )
    }
}

/** 可展开的搜索结果面板：与 mini 播放器同款 Miuix 液态玻璃背景，内部显示全部匹配音频按钮。 */
@Composable
private fun SearchResultsPanel(
    visible: Boolean,
    summary: String,
    fuzzy: Boolean,
    onFuzzyChange: (Boolean) -> Unit,
    resultCount: Int,
    matches: List<Track>,
    controller: PlayerController?,
    onPlayResult: (Track) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop?,
    style: GlassStyle,
    material: GlassMaterial,
    stroke: EdgeStroke?,
) {
    val colors = MiuixTheme.colorScheme
    val panelBackground =
        rememberGlassPanel(
            backdrop = backdrop,
            shape = SearchResultsPanelShape,
            style = style,
            material = material,
            stroke = stroke,
            shadow = GlassShadows.Regular,
            fallbackColor = colors.surfaceContainerHigh,
            fallbackCornerRadius = PlayerDockSpec.SearchResultsCorner,
        )

    AnimatedVisibility(visible = visible, enter = SearchResultsPanelEnter, exit = SearchResultsPanelExit, modifier = modifier) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentDescription = "搜索结果建议"
                        isTraversalGroup = true
                    },
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = SearchResultsPanelMaxHeight)
                        .then(panelBackground),
            ) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    Row(
                        Modifier.fillMaxWidth().padding(HeaderPadding),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            summary,
                            Modifier.weight(1f),
                            style = MiuixTheme.textStyles.footnote1,
                            color = colors.onSurfaceVariantSummary,
                        )
                        Text(
                            "模糊匹配",
                            style = MiuixTheme.textStyles.footnote1,
                            color = if (fuzzy) colors.primary else colors.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.width(UiSpacing.Sm))
                        Switch(
                            checked = fuzzy,
                            onCheckedChange = onFuzzyChange,
                            modifier = Modifier.handCursor().semantics { contentDescription = "模糊匹配开关" },
                        )
                    }
                    if (resultCount == 0) {
                        Text(
                            "未找到匹配的音频",
                            Modifier.padding(EmptyResultPadding),
                            style = MiuixTheme.textStyles.footnote1,
                            color = colors.onSurfaceVariantSummary,
                        )
                    } else if (controller != null) {
                        TrackGrid(
                            tracks = matches,
                            modifier = Modifier.padding(start = UiSpacing.Md, end = UiSpacing.Md, bottom = UiSpacing.Md),
                        ) { track, itemModifier ->
                            val isCurrent by remember(track.path, controller) {
                                derivedStateOf { controller.isCurrent(track) }
                            }
                            TrackTileCard(
                                track = track,
                                isCurrent = isCurrent,
                                isPlaying = isCurrent && controller.isPlaying,
                                onClick = { onPlayResult(track) },
                                modifier = itemModifier,
                                // 外层面板圆角 24dp - 内边距 12dp = 12dp，保持严格同心圆角。
                                cornerRadius = UiRadius.Tile,
                            )
                        }
                    }
                }
            }
        }
    }
}
