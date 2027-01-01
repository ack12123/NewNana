// About page layout follows compose-miuix-ui/miuix official example AboutPage (Apache-2.0).
// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(ExperimentalScrollBarApi::class)

package com.tutupai.newnana.feature.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.overscroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.tutupai.newnana.settings.LocalAppSettings
import com.tutupai.newnana.ui.AppLayoutSpec
import com.tutupai.newnana.ui.LocalBottomOverlayInset
import com.tutupai.newnana.ui.PlayerDockSpec
import com.tutupai.newnana.ui.WheelOverscrollState
import com.tutupai.newnana.ui.handCursor
import com.tutupai.newnana.ui.mouseDragScroll
import com.tutupai.newnana.ui.rememberGlassMaterial
import com.tutupai.newnana.ui.rememberGlassStroke
import com.tutupai.newnana.ui.rememberGlassStyle
import com.tutupai.newnana.ui.rememberStableScrollBarAdapter
import com.tutupai.newnana.ui.wheelOverscroll
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBarColors
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private val ContentMaxWidth = PlayerDockSpec.MaxWidth
private val HeaderBottomGap = 126.dp
private val ScrollBarThumbWidth = 6.dp
private val ScrollBarCornerRadius = 3.dp
private val ScrollBarMinLength = 48.dp
private val ScrollBarEndPadding = 4.dp
private const val SCROLL_BAR_THUMB_ALPHA = 0.55f
private const val SCROLL_BAR_TRACK_ALPHA = 0.10f
private const val TITLE_SHOW_PROGRESS = 0.45f

/**
 * 关于页：按 Miuix 官方 AboutPage 版式实现。
 * 首屏为彩色流光背景上的悬浮应用标识，下方以 GlassCard 分组承载开源许可与相关链接；
 * 滚动时标识分段淡出、背景淡出、顶栏标题淡入。
 */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onOpenLicenses: () -> Unit = {},
    onOpenCredits: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val uri = LocalUriHandler.current
    val glass = LocalAppSettings.current.glass
    val blurEnabled = glass.enableBlur
    val shaderSupported = remember { isAboutFlowingBackgroundHostAllowed() && isRuntimeShaderSupported() }

    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val scope = rememberCoroutineScope()
    val dragDispatcher = remember { NestedScrollDispatcher() }
    val passThroughConnection = remember { object : NestedScrollConnection {} }
    val wheelOverscroll =
        remember(listState, dragDispatcher, scope) {
            WheelOverscrollState(listState, dragDispatcher, scope)
        }

    val contentScrolled by remember(listState) {
        derivedStateOf { listState.canScrollBackward }
    }
    val headerBlockHeightPx = remember { mutableIntStateOf(0) }
    val scrollProgress by remember(listState) {
        derivedStateOf {
            when {
                listState.firstVisibleItemIndex > 0 -> {
                    1f
                }

                else -> {
                    val headerHeight = headerBlockHeightPx.intValue.coerceAtLeast(1)
                    (listState.firstVisibleItemScrollOffset.toFloat() / headerHeight).coerceIn(0f, 1f)
                }
            }
        }
    }
    val showTitle by remember { derivedStateOf { scrollProgress >= TITLE_SHOW_PROGRESS } }
    val titleAlpha by animateFloatAsState(
        targetValue = if (showTitle) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
    )

    val pageBackdrop = if (blurEnabled) rememberLayerBackdrop(backgroundColor = colors.surface) else null
    val bgBackdrop = if (blurEnabled && shaderSupported) rememberLayerBackdrop(backgroundColor = colors.surface) else null

    Box(modifier.fillMaxSize().background(colors.surface)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val padLayout = maxWidth >= AppLayoutSpec.RailBreakpoint
            // 顶栏背景铺满整页，只收缩前景内容，避免大屏上滑时两侧留出未被顶栏模糊/遮罩覆盖的缺口。
            val topBarGutter = ((maxWidth - ContentMaxWidth) / 2).coerceAtLeast(0.dp)
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                        GlassTopAppBar(
                            modifier = Modifier.fillMaxWidth(),
                            contentModifier = Modifier.padding(horizontal = topBarGutter),
                            title = "关于",
                            expandable = false,
                            progressiveBlur = blurEnabled && glass.enableProgressiveBlur,
                            backdrop = pageBackdrop,
                            scrollBehavior = scrollBehavior,
                            isContentScrolled = contentScrolled,
                            style = rememberGlassStyle(),
                            material = rememberGlassMaterial(),
                            stroke = rememberGlassStroke(),
                            titleAlpha = { titleAlpha },
                            navigationIcon = {
                                GlassIconButton(onClick = onBack, modifier = Modifier.handCursor()) {
                                    Icon(
                                        MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                                        contentDescription = "返回",
                                        tint = colors.onSurface,
                                    )
                                }
                            },
                        )
                    }
                },
            ) { innerPadding ->
                val topInset = innerPadding.calculateTopPadding()
                val bottomObstruction = LocalBottomOverlayInset.current
                val listBottomPadding = bottomObstruction + AppLayoutSpec.ContentBottomGap

                Box(
                    Modifier
                        .fillMaxSize()
                        .then(if (pageBackdrop != null) Modifier.layerBackdrop(pageBackdrop) else Modifier),
                ) {
                    AboutFlowingBackground(
                        padLayout = padLayout,
                        modifier = Modifier.fillMaxSize(),
                        bgModifier = if (bgBackdrop != null) Modifier.layerBackdrop(bgBackdrop) else Modifier,
                        alpha = { 1f - scrollProgress },
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            Box(Modifier.widthIn(max = ContentMaxWidth).fillMaxSize()) {
                                LazyColumn(
                                    state = listState,
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .scrollEndHaptic()
                                            .mouseDragScroll(listState, dragDispatcher, scope)
                                            .overscroll(wheelOverscroll.effect)
                                            .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                                            .nestedScroll(scrollBehavior.nestedScrollConnection)
                                            .nestedScroll(passThroughConnection, dragDispatcher)
                                            .wheelOverscroll(wheelOverscroll),
                                    overscrollEffect = null,
                                    contentPadding = PaddingValues(bottom = listBottomPadding),
                                ) {
                                    item(key = "aboutHeader") {
                                        Column(
                                            Modifier
                                                .fillMaxWidth()
                                                .onSizeChanged { headerBlockHeightPx.intValue = it.height },
                                        ) {
                                            AboutHeader(
                                                topPadding = topInset,
                                                scrollProgressProvider = { scrollProgress },
                                                backdrop = bgBackdrop,
                                            )
                                            Spacer(Modifier.height(HeaderBottomGap))
                                        }
                                    }
                                    item(key = "about") {
                                        AboutLinks(
                                            onOpenLicenses = onOpenLicenses,
                                            onOpenCredits = onOpenCredits,
                                            onOpenRepo = { uri.openUri(AppAboutInfo.REPO_URL) },
                                            onOpenMiuix = { uri.openUri(AppAboutInfo.MIUIX_URL) },
                                            onOpenFont = { uri.openUri(AppAboutInfo.MISANS_URL) },
                                        )
                                    }
                                }
                                VerticalScrollBar(
                                    adapter = rememberStableScrollBarAdapter(listState),
                                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                                    trackPadding = PaddingValues(top = topInset, bottom = bottomObstruction),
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
                }
            }
        }
    }
}
