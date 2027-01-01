package com.tutupai.newnana.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tutupai.newnana.data.EntryKind
import com.tutupai.newnana.data.LinkTarget
import com.tutupai.newnana.data.Person
import com.tutupai.newnana.data.linkTarget
import com.tutupai.newnana.ui.UiRadius
import com.tutupai.newnana.ui.UiSpacing
import com.tutupai.newnana.ui.handCursor
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val AvatarSize = 40.dp
private val AvatarCornerRadius = AvatarSize / 2
private val AvatarChevronSize = 18.dp

/** 点击人物进入曲库，下面的按钮打开对应平台。 */
@Composable
internal fun AnchorPersonCard(
    person: Person,
    onOpenAudioLibrary: (String) -> Unit,
    open: (LinkTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val actions: List<LinkTarget> =
        remember(person) {
            EntryKind.entries.flatMap { kind ->
                person.accounts.map { account -> person.linkTarget(account.platform, kind) }
            }
        }
    Card(
        modifier = modifier,
        cornerRadius = UiRadius.Card,
        insideMargin = PaddingValues(UiSpacing.None),
    ) {
        BasicComponent(
            modifier = Modifier.testTag("person-card-${person.id}").handCursor(),
            title = person.name,
            summary = null,
            onClick = { onOpenAudioLibrary(person.id) },
            insideMargin = PaddingValues(horizontal = UiSpacing.Md, vertical = UiSpacing.SmPlus),
            startAction = {
                Box(
                    modifier =
                        Modifier
                            .size(AvatarSize)
                            .squircleBackground(colors.tertiaryContainer, AvatarCornerRadius),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = person.name.take(1),
                        style = MiuixTheme.textStyles.title4,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primary,
                    )
                }
            },
            endActions = {
                Icon(
                    MiuixIcons.Symbol.ChevronForward.toImageVector(),
                    contentDescription = null,
                    tint = colors.onSurfaceVariantSummary,
                    modifier = Modifier.size(AvatarChevronSize),
                )
            },
        )
        HorizontalDivider(Modifier.padding(horizontal = UiSpacing.Md))
        Column(
            // 外卡圆角 20dp - 内边距 10dp = 10dp（与 PlatformEntryButton 圆角严格同心）。
            Modifier.fillMaxWidth().padding(UiSpacing.SmPlus),
            verticalArrangement = Arrangement.spacedBy(UiSpacing.XsPlus),
        ) {
            actions.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(UiSpacing.Sm)) {
                    pair.forEach { target ->
                        PlatformEntryButton(
                            text = target.label,
                            onClick = { open(target) },
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .testTag("platform-action-${person.id}-${target.kind.name.lowercase()}-${target.platform.name.lowercase()}")
                                    .handCursor(),
                        )
                    }
                    if (pair.size < 2) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
