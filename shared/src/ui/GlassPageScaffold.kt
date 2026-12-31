package com.tutupai.newnana.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.overscroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tutupai.newnana.settings.LocalAppSettings
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBarColors
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private val ScrollBarThumbWidth = 6.dp
private val ScrollBarCornerRadius = 3.dp
private val ScrollBarMinLength = 48.dp
private val ScrollBarEndPadding = 4.dp
private const val SCROLL_BAR_THUMB_ALPHA = 0.55f
private const val SCROLL_BAR_TRACK_ALPHA = 0.10f
private val ContentTopInset = 4.dp
private const val CONTENT_SCROLLED_THRESHOLD = -1f

/** 带折叠大标题与背景模糊的 Miuix 页面壳；各页面只在内容槽里排版 Miuix 分组。 */
@OptIn(ExperimentalScrollBarApi::class)
@Composable
internal fun GlassPageScaffold(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    contentMaxWidth: Dp = PlayerDockSpec.MaxWidth,
    listState: LazyListState = rememberLazyListState(),
    scrollBehavior: ScrollBehavior = MiuixScrollBehavior(),
    contentAlpha: Float = 1f,
    topBarBottom: @Composable (Backdrop?) -> Unit = {},
    bottomBar: @Composable (Backdrop?) -> Unit = {},
    overlay: @Composable BoxScope.(PaddingValues, Backdrop?) -> Unit = { _, _ -> },
    content: LazyListScope.(Backdrop?) -> Unit,
) {
    val glass = LocalAppSettings.current.glass
    val colors = MiuixTheme.colorScheme
    val blur = glass.enableBlur
    val backdrop = if (blur) rememberLayerBackdrop(backgroundColor = colors.surface) else null
    val surfaceModifier =
        if (backdrop != null) {
            Modifier.layerBackdrop(backdrop)
        } else {
            Modifier.background(colors.surface)
        }
    val bottomInset = LocalBottomOverlayInset.current
    val scope = rememberCoroutineScope()

    // 按压/拖拽与短列表越界统一交给官方 overScrollVertical，并关闭默认 overscrollEffect 避免双层位移。
    // 滚轮/触控板没有松手信号，官方 overScrollVertical 也不接收滚轮：边界越界交给同包 WheelOverscroll，
    // 复用它同款的官方 MiuixOverscrollEffect 做阻尼拉伸，静默后由官方弹簧收回。
    val dragDispatcher = remember { NestedScrollDispatcher() }
    val passThroughConnection = remember { object : NestedScrollConnection {} }
    val wheelOverscroll =
        remember(listState, dragDispatcher, scope) {
            WheelOverscrollState(listState, dragDispatcher, scope)
        }
    // 标题折叠与渐进模糊以官方 scrollBehavior 状态为准。
    val contentScrolled by remember(listState, scrollBehavior) {
        derivedStateOf {
            listState.canScrollBackward || scrollBehavior.state.heightOffset < CONTENT_SCROLLED_THRESHOLD
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                GlassTopAppBar(
                    modifier = Modifier.widthIn(max = contentMaxWidth).fillMaxWidth(),
                    title = title,
                    largeTitle = title,
                    expandable = true,
                    progressiveBlur = blur && glass.enableProgressiveBlur,
                    backdrop = backdrop,
                    scrollBehavior = scrollBehavior,
                    isContentScrolled = contentScrolled,
                    style = rememberGlassStyle(),
                    material = rememberGlassMaterial(),
                    stroke = rememberGlassStroke(),
                    navigationIcon = {
                        if (onBack != null) {
                            GlassIconButton(onClick = onBack, modifier = Modifier.handCursor()) {
                                Icon(
                                    MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                                    contentDescription = "返回",
                                    tint = colors.onSurface,
                                )
                            }
                        }
                    },
                    bottomContent = { topBarBottom(backdrop) },
                )
            }
        },
        bottomBar = { bottomBar(backdrop) },
    ) { padding ->
        // Scaffold bottom padding 只含页面自有底栏；bottomInset 是顶层壳按实测底栏/播放条算出的额外遮挡。
        val bottomObstruction = padding.calculateBottomPadding() + bottomInset
        val overlayPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = bottomObstruction)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = contentMaxWidth).fillMaxSize()) {
                Box(Modifier.fillMaxSize().then(surfaceModifier)) {
                    LazyColumn(
                        state = listState,
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = contentAlpha }
                                .scrollEndHaptic()
                                .mouseDragScroll(listState, dragDispatcher, scope)
                                .overscroll(wheelOverscroll.effect)
                                .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                                .nestedScroll(scrollBehavior.nestedScrollConnection)
                                .nestedScroll(passThroughConnection, dragDispatcher)
                                .wheelOverscroll(wheelOverscroll),
                        overscrollEffect = null,
                        contentPadding =
                            PaddingValues(
                                top = padding.calculateTopPadding() + ContentTopInset,
                                bottom = bottomObstruction + AppLayoutSpec.ContentBottomGap,
                            ),
                    ) {
                        content(backdrop)
                    }
                }
                overlay(overlayPadding, backdrop)
            }
            // Miuix 官方纵向滚动条：不自动淡出，轨道与拖柄常驻可见，支持点击与拖拽。
            // 拖柄静止宽度与官方拖拽宽度统一为 6dp，避免悬停/拖拽时反而缩细；轨道也提高可见度，便于发现和抓取。
            VerticalScrollBar(
                adapter = rememberStableScrollBarAdapter(listState),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                trackPadding =
                    PaddingValues(
                        top = padding.calculateTopPadding(),
                        bottom = bottomObstruction,
                    ),
                colors =
                    ScrollBarColors(
                        thumbColor = colors.onSurfaceVariantSummary.copy(alpha = SCROLL_BAR_THUMB_ALPHA),
                        trackColor = colors.onSurface.copy(alpha = SCROLL_BAR_TRACK_ALPHA),
                    ),
                thumbWidth = ScrollBarThumbWidth,
                cornerRadius = ScrollBarCornerRadius,
                thumbMinLength = ScrollBarMinLength,
                endPadding = ScrollBarEndPadding,
                isFadeEnabled = false,
                interactive = true,
                topAppBarScrollBehavior = scrollBehavior,
            )
        }
    }
}
