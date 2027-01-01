package com.tutupai.newnana.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tutupai.newnana.data.EntryKind
import com.tutupai.newnana.data.LinkTarget
import com.tutupai.newnana.data.PeopleCatalog
import com.tutupai.newnana.data.linkTarget
import com.tutupai.newnana.ui.UiRadius
import com.tutupai.newnana.ui.UiSpacing
import com.tutupai.newnana.ui.handCursor
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.PlayFill
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

private val BannerIconContainerSize = 44.dp
private val BannerIconSize = 21.dp
private val BannerInsidePadding = PaddingValues(horizontal = UiSpacing.Lg, vertical = UiSpacing.MdPlus)
private val LiveAvatarSize = 36.dp
private val LiveAvatarCorner = LiveAvatarSize / 2

@Composable
internal fun RandomBannerCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    Card(
        onClick = onClick,
        modifier = modifier.handCursor(),
        cornerRadius = UiRadius.Card,
        insideMargin = BannerInsidePadding,
        colors = CardDefaults.defaultColors(color = colors.primary, contentColor = colors.onPrimary),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "随机听一句",
                modifier = Modifier.weight(1f),
                style = MiuixTheme.textStyles.title3,
                fontWeight = FontWeight.SemiBold,
                color = colors.onPrimary,
            )
            Spacer(Modifier.width(UiSpacing.Md))
            Box(
                modifier =
                    Modifier
                        .size(BannerIconContainerSize)
                        .squircleBackground(colors.onPrimary, BannerIconContainerSize / 2),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    MiuixIcons.Symbol.PlayFill.toImageVector(),
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(BannerIconSize),
                )
            }
        }
    }
}

/** 直播间分组大卡：仅列出没有站内音频库的人物，配首字徽章增强识别度。 */
@Composable
internal fun LiveCard(open: (LinkTarget) -> Unit) {
    val colors = MiuixTheme.colorScheme
    val lives = PeopleCatalog.liveRoomEntries
    Card(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = UiSpacing.Md)
            .padding(bottom = UiSpacing.Md),
        cornerRadius = UiRadius.Card,
        insideMargin = PaddingValues(UiSpacing.None),
    ) {
        lives.forEachIndexed { index, person ->
            BasicComponent(
                title = person.name,
                summary = null,
                startAction = {
                    Box(
                        modifier =
                            Modifier
                                .size(LiveAvatarSize)
                                .squircleBackground(colors.secondaryVariant, LiveAvatarCorner),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            person.name.take(1),
                            style = MiuixTheme.textStyles.subtitle,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSecondaryVariant,
                        )
                    }
                },
                endActions = {
                    Row(horizontalArrangement = Arrangement.spacedBy(UiSpacing.XsPlus)) {
                        person.accounts.forEach { account ->
                            val target = person.linkTarget(account.platform, EntryKind.LiveRoom)
                            PlatformEntryButton(
                                text = account.platform.label,
                                onClick = { open(target) },
                                modifier =
                                    Modifier
                                        .testTag("platform-action-${person.id}-liveroom-${account.platform.name.lowercase()}")
                                        .handCursor(),
                                compact = true,
                            )
                        }
                    }
                },
                insideMargin = PaddingValues(horizontal = UiSpacing.Lg, vertical = UiSpacing.Md),
            )
            if (index != lives.lastIndex) {
                HorizontalDivider(Modifier.padding(start = UiSpacing.Lg + LiveAvatarSize + UiSpacing.Md, end = UiSpacing.Lg))
            }
        }
    }
}
