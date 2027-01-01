package com.tutupai.newnana.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tutupai.newnana.data.AudioLibraryCatalog
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.HomeFill
import top.yukonga.miuix.kmp.icon.symbol.MusicNote
import top.yukonga.miuix.kmp.icon.symbol.SettingsFill
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val RailWidth = 208.dp

/**
 * 大屏侧栏：首页、所有已注册音频库、设置共用 GlassNavigationRail。
 * 侧栏项完全由 [AudioLibraryCatalog] 推导，新增音频库后无需修改此处。
 */
@Composable
internal fun GlassNavigationRailHost(
    current: Route,
    selectedPage: Int,
    backdrop: Backdrop?,
    style: GlassStyle,
    material: GlassMaterial,
    stroke: EdgeStroke?,
    onSelectHome: () -> Unit,
    onSelectSettings: () -> Unit,
    onSelectLibrary: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val railState = rememberGlassNavigationRailState(initialExpanded = true)
    val railItems =
        remember {
            buildList {
                add(glassNavigationItem(MiuixIcons.Symbol.HomeFill.toImageVector(), ShellDestination.Home.label))
                AudioLibraryCatalog.entries.forEach { library ->
                    add(glassNavigationItem(MiuixIcons.Symbol.MusicNote.toImageVector(), library.title))
                }
                add(glassNavigationItem(MiuixIcons.Symbol.SettingsFill.toImageVector(), ShellDestination.Settings.label))
            }
        }
    val settingsRailIndex = railItems.lastIndex
    val selectedIndex =
        when (current) {
            Route.Shell -> {
                if (selectedPage == ShellDestination.Settings.ordinal) settingsRailIndex else 0
            }

            is Route.AudioLibrary -> {
                val index = AudioLibraryCatalog.railIndexFor(current.personId)
                if (index in 1..AudioLibraryCatalog.entries.size) index else 0
            }

            else -> {
                settingsRailIndex
            }
        }

    GlassNavigationRail(
        items = railItems.dropLast(1),
        secondaryItems = listOf(railItems.last()),
        selectedIndex = selectedIndex,
        onSelect = { index ->
            when {
                index == 0 -> onSelectHome()
                index == settingsRailIndex -> onSelectSettings()
                else -> AudioLibraryCatalog.entries.getOrNull(index - 1)?.let { onSelectLibrary(it.personId) }
            }
        },
        backdrop = backdrop,
        state = railState,
        showToggle = false,
        defaultWindowInsetsPadding = true,
        expandedWidth = RailWidth,
        style = style,
        material = material,
        stroke = stroke,
        selectedColor = colors.primary,
        unselectedColor = colors.onSurface,
        // GlassNavigationRail 内部根 Box 会 fillMaxSize 并拦截全屏手势，
        // 外层必须限定宽度，避免透明区域挡住右侧内容的点击与滚轮。
        modifier = modifier,
    )
}
