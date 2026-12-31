package com.tutupai.newnana.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.tutupai.newnana.settings.LocalAppSettings
import com.tutupai.newnana.settings.ThemeColorSpec
import com.tutupai.newnana.settings.ThemePaletteStyle
import com.tutupai.newnana.ui.BlurStrengthLabels
import com.tutupai.newnana.ui.GlassAlphaLabels
import com.tutupai.newnana.ui.GlassAlphaValues
import com.tutupai.newnana.ui.GlassPageScaffold
import com.tutupai.newnana.ui.handCursor
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

private const val DEFAULT_KEY_COLOR = 0

// 已保存的色值顺序保持不变，确保旧存档仍能选中对应项。
private val KEY_COLOR_OPTIONS =
    listOf(
        0xFFF44336,
        0xFFE91E63,
        0xFF9C27B0,
        0xFF673AB7,
        0xFF3F51B5,
        0xFF2196F3,
        0xFF00BCD4,
        0xFF009688,
        0xFF4FAF50,
        0xFFFFEB3B,
        0xFFFFC107,
        0xFFFF9800,
        0xFF795548,
        0xFF607D8F,
        0xFFFF9CA8,
    ).map { Color(it).toArgb() }
private val KEY_COLOR_LABELS =
    listOf("默认", "红", "粉", "紫", "深紫", "靛蓝", "蓝", "青", "蓝绿", "绿", "黄", "琥珀", "橙", "棕", "蓝灰", "樱花")

private val THEME_MODE_TABS = listOf("跟随系统", "浅色", "深色")
private val PALETTE_STYLES = ThemePaletteStyle.entries.map { it.name }
private val COLOR_SPECS = ThemeColorSpec.entries.map { it.name }

@Composable
private fun ThemeDropdownPreference(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    backdrop: Backdrop?,
    enabled: Boolean = true,
    summary: String? = null,
) {
    GlassDropdownPreference(
        onSelectedIndexChange = onSelectedIndexChange,
        items = items,
        selectedIndex = selectedIndex,
        title = title,
        backdrop = backdrop,
        modifier = Modifier.handCursor(),
        enabled = enabled,
        summary = summary,
    )
}

/** 主题设置：颜色、毛玻璃与界面开关分组；依赖背景模糊的项在模糊关闭时置灰。 */
@Composable
fun ThemeScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = LocalAppSettings.current
    val theme = settings.theme
    val glass = settings.glass
    val behavior = settings.behavior
    val blur = glass.enableBlur
    val keyColors = listOf(DEFAULT_KEY_COLOR) + KEY_COLOR_OPTIONS
    val keyColorIndex = keyColors.indexOf(theme.keyColor).coerceAtLeast(0)
    val monetEnabled = theme.dynamicColor

    GlassPageScaffold(
        title = "主题设置",
        modifier = modifier,
        onBack = onBack,
    ) { backdrop ->
        item(key = "color-title") { SmallTitle("颜色") }
        item(key = "color-group") {
            SettingsGroupCard {
                ThemeDropdownPreference(
                    onSelectedIndexChange = theme::setThemeModeTab,
                    items = THEME_MODE_TABS,
                    selectedIndex = theme.themeModeTabIndex,
                    title = "颜色模式",
                    backdrop = backdrop,
                )
                SwitchPreference(
                    checked = theme.dynamicColor,
                    onCheckedChange = theme::setMonet,
                    modifier = Modifier.handCursor(),
                    title = "Monet 取色",
                    summary = "由系统壁纸或种子色生成整套配色",
                )
                ThemeDropdownPreference(
                    onSelectedIndexChange = { theme.updateKeyColor(keyColors[it]) },
                    items = KEY_COLOR_LABELS,
                    selectedIndex = keyColorIndex,
                    title = "主题色",
                    backdrop = backdrop,
                    enabled = monetEnabled,
                )
                ThemeDropdownPreference(
                    onSelectedIndexChange = theme::setColorStyle,
                    items = PALETTE_STYLES,
                    selectedIndex = theme.colorStyleIndex,
                    title = "配色风格",
                    backdrop = backdrop,
                    enabled = monetEnabled,
                )
                ThemeDropdownPreference(
                    onSelectedIndexChange = theme::setColorSpec,
                    items = COLOR_SPECS,
                    selectedIndex = theme.colorSpecIndex,
                    title = "色彩规格",
                    backdrop = backdrop,
                    enabled = monetEnabled,
                )
            }
        }
        item(key = "glass-title") { SmallTitle("毛玻璃") }
        item(key = "glass-group") {
            SettingsGroupCard {
                SwitchPreference(
                    checked = glass.enableBlur,
                    onCheckedChange = glass::setBlur,
                    modifier = Modifier.handCursor(),
                    title = "毛玻璃模糊",
                    summary = "顶栏、底栏与浮层的实时背景模糊",
                )
                ThemeDropdownPreference(
                    onSelectedIndexChange = glass::setBlurStrength,
                    items = BlurStrengthLabels,
                    selectedIndex = glass.blurStrengthIndex,
                    title = "模糊强度",
                    backdrop = backdrop,
                    enabled = blur,
                )
                ThemeDropdownPreference(
                    onSelectedIndexChange = { glass.setGlassAlpha(GlassAlphaValues[it]) },
                    items = GlassAlphaLabels,
                    selectedIndex = GlassAlphaValues.indexOf(glass.glassAlphaPercent).coerceAtLeast(0),
                    title = "玻璃不透明度",
                    backdrop = backdrop,
                    enabled = blur,
                    summary = "保留折射与边缘高光",
                )
                SwitchPreference(
                    checked = glass.enableGlassStroke,
                    onCheckedChange = glass::setGlassStroke,
                    modifier = Modifier.handCursor(),
                    enabled = blur,
                    title = "玻璃边缘高光",
                )
                SwitchPreference(
                    checked = glass.enableProgressiveBlur,
                    onCheckedChange = glass::setProgressiveBlur,
                    modifier = Modifier.handCursor(),
                    enabled = blur,
                    title = "渐进式模糊",
                    summary = "顶栏越靠近屏幕边缘，模糊越强",
                )
            }
        }
        item(key = "ui-title") { SmallTitle("界面与导航") }
        item(key = "ui-group") {
            SettingsGroupCard {
                SwitchPreference(
                    checked = glass.enableFloatingBar,
                    onCheckedChange = glass::setFloatingBar,
                    modifier = Modifier.handCursor(),
                    title = "悬浮播放条",
                    summary = "开启为悬浮玻璃条，关闭后贴底整宽显示",
                )
                SwitchPreference(
                    checked = glass.enableFloatingBarBlur,
                    onCheckedChange = glass::setFloatingBarBlur,
                    modifier = Modifier.handCursor(),
                    enabled = blur && glass.enableFloatingBar,
                    title = "悬浮播放条折射",
                )
                SwitchPreference(
                    checked = theme.enableContinuousCorners,
                    onCheckedChange = theme::setContinuousCorners,
                    modifier = Modifier.handCursor(),
                    title = "平滑圆角",
                )
                SwitchPreference(
                    checked = behavior.enableSwipeDismiss,
                    onCheckedChange = behavior::setSwipeDismiss,
                    modifier = Modifier.handCursor(),
                    title = "滑动关闭",
                    summary = "从屏幕左边缘右滑返回上一页",
                )
            }
        }
    }
}
