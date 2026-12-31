package com.tutupai.newnana.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import com.tutupai.newnana.ui.LocalBottomDockHeightReporter
import com.tutupai.newnana.ui.PlayerDockSpec
import com.tutupai.newnana.ui.UiSpacing
import com.tutupai.newnana.ui.rememberGlassStroke
import com.tutupai.newnana.ui.rememberGlassStyle
import top.yukonga.miuix.kmp.blur.Backdrop

/** 音频库底部搜索停靠栏：细搜索框与 mini 播放条左右同宽对齐。 */
@Composable
internal fun LibraryBottomDock(
    query: TextFieldState,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    resultCount: Int,
    totalCount: Int,
    backdrop: Backdrop?,
) {
    val glassStyle = rememberGlassStyle()
    val stroke = rememberGlassStroke()
    val density = LocalDensity.current
    val reportHeight = LocalBottomDockHeightReporter.current

    Box(
        Modifier.fillMaxWidth().onSizeChanged { reportHeight(with(density) { it.height.toDp() }) },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = PlayerDockSpec.MaxWidth)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime).only(WindowInsetsSides.Bottom)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SearchDock(
                state = query,
                expanded = expanded,
                onExpandedChange = onExpandedChange,
                resultCount = resultCount,
                totalCount = totalCount,
                modifier = Modifier.fillMaxWidth().padding(horizontal = UiSpacing.Md).padding(top = UiSpacing.Xs, bottom = UiSpacing.Sm),
                backdrop = backdrop,
                style = glassStyle,
                stroke = stroke,
            )
        }
    }
}
