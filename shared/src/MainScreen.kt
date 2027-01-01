package com.tutupai.newnana

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.zIndex
import com.tutupai.newnana.data.toPlayableTrack
import com.tutupai.newnana.feature.player.LocalOpenPlayerSheet
import com.tutupai.newnana.feature.player.PlayerPopupHost
import com.tutupai.newnana.feature.player.rememberPlayerPopupState
import com.tutupai.newnana.feature.settings.warmUpAboutBackgroundPainter
import com.tutupai.newnana.navigation.BackGestureBridge
import com.tutupai.newnana.navigation.MainRouteHost
import com.tutupai.newnana.navigation.Route
import com.tutupai.newnana.navigation.RouteActions
import com.tutupai.newnana.navigation.ShellDestination
import com.tutupai.newnana.navigation.ShellGlassNavigationHost
import com.tutupai.newnana.navigation.mouseDragPager
import com.tutupai.newnana.navigation.rememberShellSelection
import com.tutupai.newnana.navigation.routeLabel
import com.tutupai.newnana.player.import.rememberImportedAudioManager
import com.tutupai.newnana.player.rememberPlayerController
import com.tutupai.newnana.settings.LocalAppSettings
import com.tutupai.newnana.ui.AppLayoutSpec
import com.tutupai.newnana.ui.GlassWarmup
import com.tutupai.newnana.ui.LocalBottomDockHeightReporter
import com.tutupai.newnana.ui.LocalBottomOverlayInset
import com.tutupai.newnana.ui.rememberBottomChromeState
import com.tutupai.newnana.ui.rememberGlassMaterial
import com.tutupai.newnana.ui.rememberGlassStroke
import com.tutupai.newnana.ui.rememberGlassStyle
import com.tutupai.newnana.util.AppLog
import com.tutupai.newnana.util.AppLogTag
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.nav.core.NavCornerClipMode
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.navBackStackOf
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 根壳：持有顶层状态、根 Backdrop 与底部几何；路由分发在 [MainRouteHost]，玻璃导航挂载在 [ShellGlassNavigationHost]。
 */
@Composable
fun MainScreen() {
    val settings = LocalAppSettings.current
    val glass = settings.glass
    val behavior = settings.behavior
    val controller = rememberPlayerController()
    val importManager = rememberImportedAudioManager()
    val importedTracks = remember(importManager.tracks) { importManager.tracks.map { it.toPlayableTrack() } }
    val stack = remember { navBackStackOf(Route.Shell) }
    val current = stack.lastOrNull() as? Route ?: Route.Shell
    val colors = MiuixTheme.colorScheme
    val glassStyle = rememberGlassStyle()
    val glassMaterial = rememberGlassMaterial()
    val stroke = rememberGlassStroke()
    var warmupVisible by remember { mutableStateOf(glass.enableBlur) }
    val hasPlayerContent = controller.currentTrack != null || controller.error != null
    val isShell = stack.size == 1 && current == Route.Shell
    val playerInPage = current is Route.AudioLibrary
    val swipe = if (behavior.enableSwipeDismiss) NavSwipeDirection.LeftToRight else NavSwipeDirection.None

    val pagerState = rememberPagerState(pageCount = { ShellDestination.entries.size })
    val scope = rememberCoroutineScope()
    val selection = rememberShellSelection(pagerState, scope)
    val navCornerRadius = rememberNavSystemCornerRadius()
    val navEffects =
        remember(navCornerRadius, colors.surface) {
            // 对齐 Miuix 官方 NavTransitions.MiuixDefault 规范：仅裁切前导边、跟随平台系统圆角。
            NavDisplayEffects(
                enableCornerClip = true,
                cornerClipRadius = navCornerRadius,
                cornerClipMode = NavCornerClipMode.Leading,
                blockInputDuringTransition = true,
                backdropColor = colors.surface,
            )
        }

    val routes = remember(stack) { RouteActions(stack) }

    LaunchedEffect(current, stack.size) {
        AppLog.i(AppLogTag.NAV) { "路由变化 current=${routeLabel(current)} depth=${stack.size} playerInPage=$playerInPage" }
    }
    LaunchedEffect(Unit) {
        // 首屏交互与字体稳定后再后台预编译关于页着色器，避免与开屏帧和分片加载争抢主线程。
        withFrameNanos { }
        delay(600L)
        warmUpAboutBackgroundPainter()
    }

    val playerPopupState = rememberPlayerPopupState()
    val openPlayerSheet = remember(playerPopupState) { { playerPopupState.expand() } }

    CompositionLocalProvider(LocalOpenPlayerSheet provides openPlayerSheet) {
        BackGestureBridge(
            enabled = {
                stack.size > 1 ||
                    (playerPopupState.isExpanded && (controller.currentTrack != null || controller.error != null))
            },
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)),
            ) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    // 大屏（含侧栏后剩余空间仍充足）启用左侧液态玻璃导航栏，窄屏保留底部悬浮玻璃底栏。
                    val useRail = maxWidth >= AppLayoutSpec.RailBreakpoint
                    // 仅当侧栏、玻璃预热或悬浮播放条确实采样根背景时才挂 rootBackdrop，避免手机端空闲浏览多跑一层全屏离屏 FBO。
                    val needRootBackdrop =
                        glass.enableBlur && (useRail || warmupVisible || (glass.enableFloatingBarBlur && hasPlayerContent))
                    val rootBackdrop =
                        if (needRootBackdrop) {
                            rememberLayerBackdrop(backgroundColor = colors.surface)
                        } else {
                            null
                        }
                    if (warmupVisible && rootBackdrop != null) {
                        GlassWarmup(
                            onFinished = { warmupVisible = false },
                            modifier = Modifier.align(Alignment.TopStart),
                        )
                    }
                    val backdropModifier =
                        if (rootBackdrop != null) {
                            Modifier.layerBackdrop(rootBackdrop)
                        } else {
                            Modifier.background(colors.surface)
                        }
                    LaunchedEffect(useRail) {
                        AppLog.i(AppLogTag.NAV) { "导航形态：${if (useRail) "侧栏" else "底栏"}（maxWidth=$maxWidth）" }
                    }
                    val chromeState =
                        rememberBottomChromeState(
                            useRail = useRail,
                            isShell = isShell,
                            isPlayerPage = playerInPage,
                            hasPlayer = controller.currentTrack != null,
                        )
                    val railReserveStart = chromeState.railReserveStart
                    CompositionLocalProvider(
                        LocalBottomOverlayInset provides chromeState.overlayInset,
                        LocalBottomDockHeightReporter provides chromeState.reportPageDockHeight,
                    ) {
                        Box(Modifier.fillMaxSize().then(backdropModifier)) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .padding(start = railReserveStart)
                                    .clipToBounds()
                                    .then(
                                        if (isShell && !useRail) {
                                            Modifier.mouseDragPager(pagerState, selection, scope)
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                MainRouteHost(
                                    stack = stack,
                                    pagerState = pagerState,
                                    selection = selection,
                                    routes = routes,
                                    navEffects = navEffects,
                                    swipeDismiss = swipe,
                                    useRail = useRail,
                                    glassStyle = glassStyle,
                                    glassMaterial = glassMaterial,
                                    stroke = stroke,
                                    onNavHeightChanged = chromeState.reportNavHeight,
                                    controller = controller,
                                    importManager = importManager,
                                    importedTracks = importedTracks,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }

                        ShellGlassNavigationHost(
                            current = current,
                            useRail = useRail,
                            selection = selection,
                            routes = routes,
                            backdrop = rootBackdrop,
                            style = glassStyle,
                            material = glassMaterial,
                            stroke = stroke,
                            railModifier = Modifier.align(Alignment.TopStart),
                        )

                        PlayerPopupHost(
                            controller = controller,
                            state = playerPopupState,
                            bottomAnchor = chromeState.miniBottomAnchor,
                            startPadding = railReserveStart,
                            backdrop = if (glass.enableBlur && glass.enableFloatingBarBlur) rootBackdrop else null,
                            style = glassStyle,
                            material = glassMaterial,
                            stroke = stroke,
                            modifier = Modifier.zIndex(AppLayoutSpec.PLAYER_Z_INDEX),
                        )
                    }
                }
            }
        }
    }
}
