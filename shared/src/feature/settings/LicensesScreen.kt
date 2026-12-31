package com.tutupai.newnana.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import com.tutupai.newnana.feature.settings.license.AUDIO_COPYRIGHT_NOTE
import com.tutupai.newnana.feature.settings.license.LICENSE_SUMMARY_NOTE
import com.tutupai.newnana.feature.settings.license.LicenseKind
import com.tutupai.newnana.feature.settings.license.ThirdPartyComponents
import com.tutupai.newnana.feature.settings.license.componentsUsing
import com.tutupai.newnana.ui.GlassPageScaffold
import com.tutupai.newnana.ui.UiSpacing
import com.tutupai.newnana.ui.handCursor
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 应用内开源许可证总览：可离线查看四类开源许可全文，并列出所有第三方组件（含 MiSans 字体协议）与项目链接。 */
@Composable
fun LicensesScreen(
    onBack: () -> Unit,
    onOpenLicense: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val uri = LocalUriHandler.current

    GlassPageScaffold(title = "开源许可证", modifier = modifier, onBack = onBack) {
        item(key = "license-intro") {
            SettingsGroupCard {
                Text(
                    LICENSE_SUMMARY_NOTE,
                    Modifier.fillMaxWidth().padding(horizontal = UiSpacing.Lg, vertical = UiSpacing.MdPlus),
                    color = colors.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.footnote1,
                )
            }
        }
        item(key = "license-texts-title") { SmallTitle("许可全文") }
        item(key = "license-texts-group") {
            SettingsGroupCard {
                LicenseKind.entries.forEachIndexed { index, kind ->
                    ArrowPreference(
                        title = kind.title,
                        summary = "${componentsUsing(kind).size} 项组件 · 点击离线查看全文",
                        modifier = Modifier.handCursor(),
                        onClick = { onOpenLicense(kind.id) },
                    )
                    if (index != LicenseKind.entries.lastIndex) {
                        HorizontalDivider(Modifier.padding(horizontal = UiSpacing.Lg))
                    }
                }
            }
        }
        item(key = "components-title") { SmallTitle("第三方组件") }
        item(key = "components-group") {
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
        item(key = "audio-note") {
            Column(Modifier.fillMaxWidth().padding(horizontal = UiSpacing.Page, vertical = UiSpacing.Md)) {
                Text(
                    AUDIO_COPYRIGHT_NOTE,
                    color = colors.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.footnote1,
                )
            }
        }
    }
}
