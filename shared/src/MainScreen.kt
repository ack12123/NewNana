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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.zIndex
import com.tutupai.newnana.data.AudioLibraryCatalog
import com.tutupai.newnana.data.toPlayableTrack
import com.tutupai.newnana.feature.home.HomeScreen
import com.tutupai.newnana.feature.library.AudioLibraryScreen
import com.tutupai.newnana.feature.player.LocalOpenPlayerSheet
import com.tutupai.newnana.feature.player.PlayerPopupHost
import com.tutupai.newnana.feature.player.rememberPlayerPopupState
import com.tutupai.newnana.feature.settings.AboutScreen
import com.tutupai.newnana.feature.settings.CreditsScreen
import com.tutupai.newnana.feature.settings.LicenseDetailScreen
import com.tutupai.newnana.feature.settings.LicensesScreen
import com.tutupai.newnana.feature.settings.SettingsScreen
import com.tutupai.newnana.feature.settings.ThemeScreen
import com.tutupai.newnana.navigation.BackGestureBridge
import com.tutupai.newnana.navigation.GlassNavigationBarHost
import com.tutupai.newnana.navigation.GlassNavigationRailHost
import com.tutupai.newnana.navigation.Route
import com.tutupai.newnana.navigation.RouteActions
import com.tutupai.newnana.navigation.ShellDestination
import com.tutupai.newnana.navigation.ShellPager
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
import com.tutupai.newnana.ui.handCursor
import com.tutupai.newnana.ui.rememberBottomChromeState
import com.tutupai.newnana.ui.rememberGlassMaterial
import com.tutupai.newnana.ui.rememberGlassStroke
import com.tutupai.newnana.ui.rememberGlassStyle
import com.tutupai.newnana.util.AppLog
import com.tutupai.newnana.util.AppLogTag
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.navBackStackOf
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 根导航：NavDisplay 管二级页面栈，首页/设置在 ShellPager 内横向翻页；底部统一为悬浮玻璃导航。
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
    val rootBackdrop =
        if (glass.enableBlur) {
            rememberLayerBackdrop(backgroundColor = colors.surface)
        } else {
            null
        }
    val glassStyle = rememberGlassStyle()
    val glassMaterial = rememberGlassMaterial()
    val stroke = rememberGlassStroke()
    var warmupVisible by remember { mutableStateOf(glass.enableBlur) }
    val isShell = stack.size == 1 && current == Route.Shell
    val playerInPage = current is Route.AudioLibrary
    val swipe = if (behavior.enableSwipeDismiss) NavSwipeDirection.LeftToRight else NavSwipeDirection.None

    val pagerState = rememberPagerState(pageCount = { ShellDestination.entries.size })
    val scope = rememberCoroutineScope()
    val selection = rememberShellSelection(pagerState, scope)
    val navCornerRadius = rememberNavSystemCornerRadius()
    val navEffects =
        remember(navCornerRadius) {
            NavDisplayEffects(
                cornerClipRadius = navCornerRadius,
                blockInputDuringTransition = true,
            )
        }

    val routes = remember(stack) { RouteActions(stack) }

    LaunchedEffect(current, stack.size) {
        AppLog.i(AppLogTag.NAV) { "路由变化 current=${routeLabel(current)} depth=${stack.size} playerInPage=$playerInPage" }
    }

    val playerPopupState = rememberPlayerPopupState()
    val randomPool = remember { AudioLibraryCatalog.entries.flatMap { it.allTracks } }

    CompositionLocalProvider(LocalOpenPlayerSheet provides { playerPopupState.expand() }) {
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
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    // 大屏（含侧栏后剩余空间仍充足）启用左侧液态玻璃导航栏，窄屏保留底部悬浮玻璃底栏。
                    val useRail = maxWidth >= AppLayoutSpec.RailBreakpoint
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
                    val navVisible = chromeState.navVisible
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
                                NavDisplay(stack, modifier = Modifier.fillMaxSize(), effects = navEffects) {
                                    entry<Route.Shell>(swipeDismiss = NavSwipeDirection.None) {
                                        ShellPager(pagerState, selection, Modifier.fillMaxSize()) { destination ->
                                            when (destination) {
                                                ShellDestination.Home -> {
                                                    HomeScreen(
                                                        onOpenAudioLibrary = { personId -> routes.push(Route.AudioLibrary(personId)) },
                                                        onRandomPlay = {
                                                            randomPool.randomOrNull()?.let { track -> controller.play(track) }
                                                        },
                                                    )
                                                }

                                                ShellDestination.Settings -> {
                                                    SettingsScreen(
                                                        importManager = importManager,
                                                        onOpenTheme = { routes.push(Route.Theme) },
                                                        onOpenAbout = { routes.push(Route.About) },
                                                        onOpenCredits = { routes.push(Route.Credits) },
                                                        onImportedTrackDeleted = controller::stopIfCurrent,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    entry<Route.AudioLibrary>(swipeDismiss = swipe) { route ->
                                        AudioLibraryScreen(
                                            personId = route.personId,
                                            controller = controller,
                                            importedTracks = importedTracks,
                                            onBack = { routes.pop(route) },
                                        )
                                    }
                                    entry<Route.Theme>(swipeDismiss = swipe) { route ->
                                        ThemeScreen(onBack = { routes.pop(route) })
                                    }
                                    entry<Route.About>(swipeDismiss = swipe) { route ->
                                        AboutScreen(
                                            onBack = { routes.pop(route) },
                                            onOpenLicenses = { routes.push(Route.Licenses) },
                                            onOpenCredits = { routes.push(Route.Credits) },
                                        )
                                    }
                                    entry<Route.Credits>(swipeDismiss = swipe) { route ->
                                        CreditsScreen(onBack = { routes.pop(route) })
                                    }
                                    entry<Route.Licenses>(swipeDismiss = swipe) { route ->
                                        LicensesScreen(
                                            onBack = { routes.pop(route) },
                                            onOpenLicense = { licenseId -> routes.push(Route.LicenseDetail(licenseId)) },
                                        )
                                    }
                                    entry<Route.LicenseDetail>(swipeDismiss = swipe) { route ->
                                        LicenseDetailScreen(
                                            licenseId = route.licenseId,
                                            onBack = { routes.pop(route) },
                                        )
                                    }
                                }
                            }
                        }

                        if (useRail) {
                            GlassNavigationRailHost(
                                current = current,
                                selectedPage = selection.selectedIndex,
                                backdrop = rootBackdrop,
                                style = glassStyle,
                                material = glassMaterial,
                                stroke = stroke,
                                onSelectHome = {
                                    routes.popToShell()
                                    selection.select(ShellDestination.Home.ordinal)
                                },
                                onSelectSettings = {
                                    routes.popToShell()
                                    selection.select(ShellDestination.Settings.ordinal)
                                },
                                onSelectLibrary = { personId ->
                                    val route = Route.AudioLibrary(personId)
                                    if (current != route) {
                                        routes.popToShell()
                                        routes.push(route)
                                    }
                                },
                                modifier = Modifier.align(Alignment.TopStart).width(AppLayoutSpec.RailReserveWidth).handCursor(),
                            )
                        }

                        GlassNavigationBarHost(
                            visible = navVisible,
                            selectedIndex = selection.selectedIndex,
                            onSelect = selection::select,
                            backdrop = rootBackdrop,
                            style = glassStyle,
                            material = glassMaterial,
                            stroke = stroke,
                            startPadding = railReserveStart,
                            onHeightChanged = chromeState.reportNavHeight,
                            modifier = Modifier.align(Alignment.BottomCenter).zIndex(AppLayoutSpec.NAVIGATION_Z_INDEX),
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
