package com.tutupai.newnana.feature.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.tutupai.newnana.ui.UiRadius
import com.tutupai.newnana.ui.UiSpacing
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val CompactEntryPadding = PaddingValues(horizontal = UiSpacing.MdPlus, vertical = UiSpacing.Sm)
private val DefaultEntryPadding = PaddingValues(horizontal = UiSpacing.SmPlus, vertical = UiSpacing.Sm)

/** 统一的次级入口按钮：Miuix secondaryVariant 中性底色配对，不抢主色，人物卡与直播间共用同一视觉语言。 */
@Composable
internal fun PlatformEntryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val colors = MiuixTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = modifier,
        cornerRadius = UiRadius.Small,
        minHeight = ButtonDefaults.MinHeight,
        // ButtonDefaults.buttonColors() 默认即 secondaryVariant / onSecondaryVariant 配对。
        colors = ButtonDefaults.buttonColors(),
        insideMargin = if (compact) CompactEntryPadding else DefaultEntryPadding,
    ) {
        Text(
            text,
            style = MiuixTheme.textStyles.footnote1,
            color = colors.onSecondaryVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
