package com.tutupai.newnana.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import com.tutupai.newnana.data.AudioLibraryCatalog
import com.tutupai.newnana.data.Track
import com.tutupai.newnana.feature.home.HomeScreen
import com.tutupai.newnana.feature.library.AudioLibraryScreen
import com.tutupai.newnana.feature.settings.AboutScreen
import com.tutupai.newnana.feature.settings.CreditsScreen
import com.tutupai.newnana.feature.settings.LicenseDetailScreen
import com.tutupai.newnana.feature.settings.LicensesScreen
import com.tutupai.newnana.feature.settings.SettingsScreen
import com.tutupai.newnana.feature.settings.ThemeScreen
import com.tutupai.newnana.player.PlayerController
import com.tutupai.newnana.player.import.ImportedAudioManager
import com.tutupai.newnana.settings.LocalAppSettings
import com.tutupai.newnana.ui.AppLayoutSpec
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 根路由分发：Shell 页由 [ShellPager] 承载首页/设置，窄屏底栏直接挂在 `Route.Shell` 内，
 * 确保二级页面推入动画始终盖在底栏上方；宽屏侧栏由外层常驻宿主管理。
 */
@Composable
internal fun MainRouteHost(
    stack: NavBackStack,
    pagerState: PagerState,
    selection: ShellSelectionCoordinator,
    routes: RouteActions,
    navEffects: NavDisplayEffects,
    swipeDismiss: NavSwipeDirection,
    useRail: Boolean,
    glassStyle: GlassStyle,
    glassMaterial: GlassMaterial,
    stroke: EdgeStroke?,
    onNavHeightChanged: (Dp) -> Unit,
    controller: PlayerController,
    importManager: ImportedAudioManager,
    importedTracks: List<Track>,
    modifier: Modifier = Modifier,
) {
    val randomPool = remember { AudioLibraryCatalog.entries.flatMap { it.allTracks } }
    val blurEnabled = LocalAppSettings.current.glass.enableBlur
    val colors = MiuixTheme.colorScheme

    NavDisplay(stack, modifier = modifier, effects = navEffects) {
        entry<Route.Shell>(swipeDismiss = NavSwipeDirection.None) {
            // 仅窄屏挂载底部玻璃导航栏时才录制 shellBackdrop，宽屏使用外层侧栏避免重复离屏渲染。
            val shellBackdrop =
                if (blurEnabled && !useRail) rememberLayerBackdrop(backgroundColor = colors.surface) else null
            val pagerLayerModifier =
                if (shellBackdrop != null) {
                    Modifier.layerBackdrop(shellBackdrop)
                } else {
                    Modifier.background(colors.surface)
                }
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().then(pagerLayerModifier)) {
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
                if (!useRail) {
                    // 底栏位于 Route.Shell 层内并采样 shellBackdrop，二级页面滑动切入时自然盖在底栏之上；
                    // 保持常驻可见，预测性返回时无需等待 100ms 返场延迟。
                    GlassNavigationBarHost(
                        visible = true,
                        selectedIndex = selection.selectedIndex,
                        onSelect = selection::select,
                        backdrop = shellBackdrop,
                        style = glassStyle,
                        material = glassMaterial,
                        stroke = stroke,
                        onHeightChanged = onNavHeightChanged,
                        modifier = Modifier.align(Alignment.BottomCenter).zIndex(AppLayoutSpec.NAVIGATION_Z_INDEX),
                    )
                }
            }
        }
        entry<Route.AudioLibrary>(swipeDismiss = swipeDismiss) { route ->
            AudioLibraryScreen(
                personId = route.personId,
                controller = controller,
                importedTracks = importedTracks,
                onBack = { routes.pop(route) },
            )
        }
        entry<Route.Theme>(swipeDismiss = swipeDismiss) { route ->
            ThemeScreen(onBack = { routes.pop(route) })
        }
        entry<Route.About>(swipeDismiss = swipeDismiss) { route ->
            AboutScreen(
                onBack = { routes.pop(route) },
                onOpenLicenses = { routes.push(Route.Licenses) },
                onOpenCredits = { routes.push(Route.Credits) },
            )
        }
        entry<Route.Credits>(swipeDismiss = swipeDismiss) { route ->
            CreditsScreen(onBack = { routes.pop(route) })
        }
        entry<Route.Licenses>(swipeDismiss = swipeDismiss) { route ->
            LicensesScreen(
                onBack = { routes.pop(route) },
                onOpenLicense = { licenseId -> routes.push(Route.LicenseDetail(licenseId)) },
            )
        }
        entry<Route.LicenseDetail>(swipeDismiss = swipeDismiss) { route ->
            LicenseDetailScreen(
                licenseId = route.licenseId,
                onBack = { routes.pop(route) },
            )
        }
    }
}
