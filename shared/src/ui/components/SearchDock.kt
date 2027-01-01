package com.tutupai.newnana.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.tutupai.newnana.ui.PlayerDockSpec
import com.tutupai.newnana.ui.UiSpacing
import com.tutupai.newnana.ui.handCursor
import com.tutupai.newnana.ui.rememberGlassMaterial
import com.tutupai.newnana.ui.textCursor
import com.tutupai.newnana.util.AppLog
import com.tutupai.newnana.util.AppLogTag
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SearchBarDefaults
import top.yukonga.miuix.kmp.basic.SearchClearButton
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.GlassTextFieldDefaults
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 搜索停靠栏输入框：Miuix GlassTextField（state-based，保护中文输入法组合区）。
 * 结果面板在页面的悬浮 overlay 槽中绘制（SearchResultsOverlay），避免面板展开改变页面停靠栏高度。
 */
private val SearchIconSize = 20.dp
private val SearchIconPadding = DpSize(width = UiSpacing.Lg, height = UiSpacing.XsPlus)
private val SearchDockShape = GlassShape(PlayerDockSpec.SearchCorner)

@Composable
fun SearchDock(
    state: TextFieldState,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    resultCount: Int,
    totalCount: Int,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
    style: GlassStyle = GlassDefaults.Style,
    stroke: EdgeStroke? = null,
) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val colors = MiuixTheme.colorScheme
    val glassMaterial = rememberGlassMaterial()
    val text = state.text.toString()
    val panelBackground =
        remember(backdrop, style, glassMaterial, stroke, colors.surfaceContainerHigh) {
            Modifier.glassPanel(
                backdrop = backdrop,
                shape = SearchDockShape,
                style = style,
                material = glassMaterial,
                stroke = stroke,
                shadow = GlassShadows.Regular,
                fallback = Modifier.background(colors.surfaceContainerHigh),
            )
        }

    LaunchedEffect(state) {
        var previous = state.text.toString()
        snapshotFlow { state.text.toString() }.collect { next ->
            if (next != previous) {
                previous = next
                onExpandedChange(true)
                AppLog.d(AppLogTag.SEARCH) { "搜索文本变化 → 展开结果面板：\"$next\"" }
            }
        }
    }

    if (AppLog.isDebugBuild) {
        LaunchedEffect(text, expanded, resultCount, totalCount) {
            if (text.isNotBlank()) {
                AppLog.i(AppLogTag.SEARCH) { "搜索 query=\"$text\" 面板展开=$expanded 匹配=$resultCount/$totalCount" }
            }
        }
    }

    Column(modifier.fillMaxWidth()) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(PlayerDockSpec.SearchHeight)
                    .then(panelBackground),
            contentAlignment = Alignment.Center,
        ) {
            GlassTextField(
                state = state,
                modifier = Modifier.fillMaxWidth().height(PlayerDockSpec.SearchHeight).textCursor(),
                insideMargin = SearchIconPadding,
                textStyle = MiuixTheme.textStyles.main,
                cornerRadius = PlayerDockSpec.SearchCorner,
                colors = GlassTextFieldDefaults.textFieldColors(backgroundColor = Color.Transparent),
                label = "搜索音频",
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                leadingIcon = {
                    Icon(
                        MiuixIcons.Symbol.Search.toImageVector(),
                        contentDescription = null,
                        modifier =
                            Modifier
                                .padding(
                                    start = SearchBarDefaults.LeadingIconStartPadding,
                                    end = SearchBarDefaults.LeadingIconEndPadding,
                                ).size(SearchIconSize),
                        tint = colors.onSurfaceVariantSummary,
                    )
                },
                trailingIcon = {
                    if (text.isNotEmpty()) {
                        SearchClearButton(
                            onClick = {
                                AppLog.i(AppLogTag.SEARCH) { "点击清空搜索（此前 query=\"$text\"）" }
                                state.clearText()
                                onExpandedChange(false)
                            },
                            modifier =
                                Modifier
                                    .padding(
                                        start = SearchBarDefaults.TrailingIconStartPadding,
                                        end = SearchBarDefaults.TrailingIconEndPadding,
                                    ).handCursor(),
                            contentDescription = "清空搜索",
                        )
                    } else {
                        // 与 Miuix SearchBar 相同：无清除按钮时保留右侧留白，输入文字不会贴到边框。
                        Spacer(Modifier.width(SearchBarDefaults.TrailingIconEndPadding))
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onKeyboardAction = {
                    AppLog.i(AppLogTag.SEARCH) { "键盘搜索键提交 query=\"$text\" 匹配=$resultCount/$totalCount" }
                    onExpandedChange(true)
                    focus.clearFocus()
                    keyboard?.hide()
                },
            )
        }
    }
}
