package com.tutupai.newnana.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tutupai.newnana.ui.handCursor
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.HomeFill
import top.yukonga.miuix.kmp.icon.symbol.SettingsFill
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.symbol.toImageVector

private val HorizontalMargin = 24.dp

/**
 * 窄屏底部悬浮玻璃导航：沿用 Miuix [GlassNavigationBar] 原生 `visible` 动效与指示器物理曲线。
 * 首页与设置没有输入框，不再用 `WindowInsets.ime` 隐藏底栏，避免浏览器缩放/改比例时误触发隐藏。
 */
@Composable
internal fun GlassNavigationBarHost(
    visible: Boolean,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop?,
    style: GlassStyle,
    material: GlassMaterial,
    stroke: EdgeStroke?,
    onHeightChanged: (Dp) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val navItems =
        remember {
            ShellDestination.entries.map { destination ->
                glassNavigationItem(
                    icon =
                        when (destination) {
                            ShellDestination.Home -> MiuixIcons.Symbol.HomeFill.toImageVector()
                            ShellDestination.Settings -> MiuixIcons.Symbol.SettingsFill.toImageVector()
                        },
                    label = destination.label,
                )
            }
        }
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = HorizontalMargin)
                .onSizeChanged { onHeightChanged(with(density) { it.height.toDp() }) },
        contentAlignment = Alignment.Center,
    ) {
        GlassNavigationBar(
            items = navItems,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            backdrop = backdrop,
            visible = visible,
            modifier = if (visible) Modifier.handCursor() else Modifier,
            capsuleMaxWidth = GlassNavigationBarDefaults.maxWidth(navItems.size),
            defaultWindowInsetsPadding = true,
            style = style,
            material = material,
            stroke = stroke,
        )
    }
}
