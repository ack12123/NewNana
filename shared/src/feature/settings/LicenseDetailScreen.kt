package com.tutupai.newnana.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.em
import com.tutupai.newnana.feature.settings.license.LicenseKind
import com.tutupai.newnana.feature.settings.license.ThirdPartyComponent
import com.tutupai.newnana.feature.settings.license.componentsUsing
import com.tutupai.newnana.ui.GlassPageScaffold
import com.tutupai.newnana.ui.UiSpacing
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val ComponentInsideMargin =
    PaddingValues(
        horizontal = UiSpacing.Lg,
        vertical = UiSpacing.Md,
    )

/** 单个许可证的离线全文页：先列出适用组件与版权归属，再显示完整许可文本。 */
@Composable
fun LicenseDetailScreen(
    licenseId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val kind = remember(licenseId) { LicenseKind.fromId(licenseId) }
    val colors = MiuixTheme.colorScheme

    GlassPageScaffold(title = kind?.title ?: "开源许可证", modifier = modifier, onBack = onBack) {
        if (kind == null) {
            item(key = "missing") {
                Text(
                    "未找到对应的许可证。",
                    Modifier.fillMaxWidth().padding(horizontal = UiSpacing.Page, vertical = UiSpacing.Xl),
                    color = colors.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.body2,
                )
            }
        } else {
            item(key = "components-title") { SmallTitle("适用组件") }
            item(key = "components-group") {
                SettingsGroupCard {
                    Column {
                        val components = componentsUsing(kind)
                        components.forEachIndexed { index, component ->
                            LicenseComponentRow(component)
                            if (index != components.lastIndex) {
                                HorizontalDivider(Modifier.padding(horizontal = UiSpacing.Lg))
                            }
                        }
                    }
                }
            }
            item(key = "text-title") { SmallTitle("许可全文") }
            item(key = "text-group") {
                SettingsGroupCard {
                    SelectionContainer {
                        Text(
                            kind.fullText.trim(),
                            Modifier.fillMaxWidth().padding(horizontal = UiSpacing.Lg, vertical = UiSpacing.MdPlus),
                            color = colors.onSurfaceVariantSummary,
                            style = MiuixTheme.textStyles.body2.copy(lineHeight = 1.5.em),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LicenseComponentRow(component: ThirdPartyComponent) {
    BasicComponent(
        modifier = Modifier.fillMaxWidth(),
        title = component.name,
        summary = "${component.copyright}\n${component.usage}",
        insideMargin = ComponentInsideMargin,
    )
}
