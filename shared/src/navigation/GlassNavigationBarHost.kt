package com.tutupai.newnana.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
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
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.symbol.toImageVector

private val HorizontalMargin = 24.dp

/**
 * 窄屏底部悬浮玻璃导航：首页 / 设置两个对等目的地。
 * 显隐、缩放宽高和模糊退场都交给 Miuix [GlassNavigationBar] 原生的 visible 过渡，
 * 胶囊宽度按项目数取 [GlassNavigationBarDefaults.maxWidth]，不手写位移动画或覆盖默认尺寸。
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
    startPadding: Dp,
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
                            ShellDestination.Home -> MiuixIcons.Symbol.HomeScreen.toImageVector()
                            ShellDestination.Settings -> MiuixIcons.Symbol.AppSettings.toImageVector()
                        },
                    label = destination.label,
                )
            }
        }
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = startPadding)
                .onSizeChanged { onHeightChanged(with(density) { it.height.toDp() }) }
                .windowInsetsPadding(WindowInsets.ime.only(WindowInsetsSides.Bottom)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.fillMaxWidth().padding(horizontal = HorizontalMargin),
            contentAlignment = Alignment.Center,
        ) {
            GlassNavigationBar(
                items = navItems,
                selectedIndex = selectedIndex,
                onSelect = onSelect,
                backdrop = backdrop,
                visible = visible,
                // 隐藏态不能保留 handCursor 的 pointerHoverIcon 命中节点，否则全宽透明底栏会拦截下方搜索停靠栏的点击。
                modifier = if (visible) Modifier.handCursor() else Modifier,
                capsuleMaxWidth = GlassNavigationBarDefaults.maxWidth(navItems.size),
                defaultWindowInsetsPadding = true,
                style = style,
                material = material,
                stroke = stroke,
            )
        }
    }
}
