package com.tutupai.newnana.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import com.tutupai.newnana.feature.settings.license.AUDIO_COPYRIGHT_NOTE
import com.tutupai.newnana.feature.settings.license.LICENSE_SUMMARY_NOTE
import com.tutupai.newnana.feature.settings.license.ThirdPartyComponents
import com.tutupai.newnana.ui.GlassPageScaffold
import com.tutupai.newnana.ui.UiSpacing
import com.tutupai.newnana.ui.handCursor
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 致谢页：列出参与应用功能、界面与字体呈现的第三方项目与字体，点击进入各自项目主页。 */
@Composable
fun CreditsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val uri = LocalUriHandler.current

    GlassPageScaffold(title = "致谢", modifier = modifier, onBack = onBack) {
        item(key = "oss-title") { SmallTitle("开源项目") }
        item(key = "oss-group") {
            SettingsGroupCard {
                ThirdPartyComponents.forEachIndexed { index, component ->
                    ArrowPreference(
                        title = component.name,
                        summary = "${component.licenseLabel} · ${component.version}",
                        modifier = Modifier.handCursor(),
                        onClick = { uri.openUri(component.projectUrl) },
                    )
                    if (index != ThirdPartyComponents.lastIndex) {
                        HorizontalDivider(Modifier.padding(horizontal = UiSpacing.Lg))
                    }
                }
            }
        }
        item(key = "license-title") { SmallTitle("说明") }
        item(key = "license-group") {
            SettingsGroupCard {
                Column {
                    Text(
                        LICENSE_SUMMARY_NOTE,
                        Modifier.padding(horizontal = UiSpacing.Lg, vertical = UiSpacing.MdPlus),
                        color = colors.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.footnote1,
                    )
                    HorizontalDivider(Modifier.padding(horizontal = UiSpacing.Lg))
                    Text(
                        AUDIO_COPYRIGHT_NOTE,
                        Modifier.padding(horizontal = UiSpacing.Lg, vertical = UiSpacing.MdPlus),
                        color = colors.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.footnote1,
                    )
                }
            }
        }
    }
}
