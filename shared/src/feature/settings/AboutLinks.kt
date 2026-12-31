// Link groups follow compose-miuix-ui/miuix official AboutPage (Apache-2.0).
// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package com.tutupai.newnana.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tutupai.newnana.ui.handCursor
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val HorizontalCardPadding = 12.dp

/** 关于页下半部分的 GlassCard 分组与底部署名。 */
@Composable
internal fun AboutLinks(
    onOpenLicenses: () -> Unit,
    onOpenCredits: () -> Unit,
    onOpenRepo: () -> Unit,
    onOpenMiuix: () -> Unit,
    onOpenFont: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        GlassCard(Modifier.padding(horizontal = HorizontalCardPadding)) {
            ArrowPreference(
                title = "源码仓库",
                modifier = Modifier.handCursor(),
                endActions = { AboutRowValue("GitHub") },
                onClick = onOpenRepo,
            )
            ArrowPreference(
                title = "Miuix 项目主页",
                modifier = Modifier.handCursor(),
                endActions = { AboutRowValue("GitHub") },
                onClick = onOpenMiuix,
            )
            ArrowPreference(
                title = "MiSans 字体",
                modifier = Modifier.handCursor(),
                endActions = { AboutRowValue("Xiaomi") },
                onClick = onOpenFont,
            )
        }
        GlassCard(
            Modifier
                .padding(horizontal = HorizontalCardPadding)
                .padding(top = 12.dp),
        ) {
            ArrowPreference(
                title = "开源许可证",
                modifier = Modifier.handCursor(),
                endActions = { AboutRowValue(AppAboutInfo.LICENSE) },
                onClick = onOpenLicenses,
            )
            ArrowPreference(
                title = "致谢",
                modifier = Modifier.handCursor(),
                onClick = onOpenCredits,
            )
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = AppAboutInfo.COPYRIGHT,
                color = colors.onSurfaceVariantSummary,
                style = MiuixTheme.textStyles.footnote1,
            )
            Text(
                text = AppAboutInfo.LEGAL_NOTE,
                color = colors.onSurfaceVariantSummary,
                style = MiuixTheme.textStyles.footnote1,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun AboutRowValue(text: String) {
    Text(
        text = text,
        fontSize = MiuixTheme.textStyles.body2.fontSize,
        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
    )
}
