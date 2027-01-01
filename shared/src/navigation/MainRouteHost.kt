package com.tutupai.newnana.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection

/**
 * 根路由分发：Shell 页由 [ShellPager] 承载首页/设置，其余二级页面交给 Miuix NavDisplay 管理转场与返回。
 * 只负责「路由 → 页面」映射，不持有顶层壳的玻璃背景或底部几何状态。
 */
@Composable
internal fun MainRouteHost(
    stack: NavBackStack,
    pagerState: PagerState,
    selection: ShellSelectionCoordinator,
    routes: RouteActions,
    navEffects: NavDisplayEffects,
    swipeDismiss: NavSwipeDirection,
    controller: PlayerController,
    importManager: ImportedAudioManager,
    importedTracks: List<Track>,
    modifier: Modifier = Modifier,
) {
    val randomPool = remember { AudioLibraryCatalog.entries.flatMap { it.allTracks } }

    NavDisplay(stack, modifier = modifier, effects = navEffects) {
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
