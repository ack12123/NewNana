package com.tutupai.newnana.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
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
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val AvatarSize = 44.dp
private val AvatarCornerRadius = UiRadius.Medium
private val AvatarIconSize = 23.dp
private val AvatarChevronSize = 18.dp

/** 带音频库的人物卡：上半区打开音频库，下半区为各平台子按钮。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AnchorPersonCard(
    person: Person,
    onOpenAudioLibrary: (String) -> Unit,
    open: (LinkTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val actions: List<LinkTarget> =
        EntryKind.entries.flatMap { kind ->
            person.accounts.map { account -> person.linkTarget(account.platform, kind) }
        }
    Card(
        modifier = modifier,
        cornerRadius = UiRadius.Large,
        insideMargin = PaddingValues(UiSpacing.None),
    ) {
        BasicComponent(
            modifier = Modifier.testTag("person-card-${person.id}").handCursor(),
            title = person.name,
            summary = person.summary,
            onClick = { onOpenAudioLibrary(person.id) },
            insideMargin = PaddingValues(horizontal = UiSpacing.Lg, vertical = UiSpacing.MdPlus),
            startAction = {
                Box(
                    modifier =
                        Modifier
                            .size(AvatarSize)
                            .squircleBackground(colors.tertiaryContainer, AvatarCornerRadius),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        MiuixIcons.Symbol.Music1.toImageVector(),
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(AvatarIconSize),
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
        HorizontalDivider(Modifier.padding(horizontal = UiSpacing.Lg))
        Box(Modifier.fillMaxWidth().padding(horizontal = UiSpacing.MdPlus, vertical = UiSpacing.Sm)) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(UiSpacing.Sm)) {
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
}
