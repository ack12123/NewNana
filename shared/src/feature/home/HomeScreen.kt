package com.tutupai.newnana.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tutupai.newnana.data.LinkTarget
import com.tutupai.newnana.data.PeopleCatalog
import com.tutupai.newnana.platform.LinkLauncher
import com.tutupai.newnana.platform.open
import com.tutupai.newnana.ui.GlassPageScaffold
import com.tutupai.newnana.ui.UiSpacing
import top.yukonga.miuix.kmp.anim.folmeSpring
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private object HomeLayoutSpec {
    val CardsRowBreakpoint = 780.dp
    val FeedbackEdgePadding = 12.dp
    val FeedbackBottomGap = 16.dp
    const val FEEDBACK_SPRING_DAMPING = 1f
    const val FEEDBACK_SPRING_RESPONSE = 0.2f
}

/** 首页：随机播放横幅、主播音频库人物卡与直播间分组大卡。 */
@Composable
fun HomeScreen(
    onOpenAudioLibrary: (String) -> Unit,
    modifier: Modifier = Modifier,
    onRandomPlay: () -> Unit = {},
    openLink: (LinkTarget) -> Boolean = { LinkLauncher.open(it) },
) {
    var failedTarget by remember { mutableStateOf<LinkTarget?>(null) }
    val open: (LinkTarget) -> Unit = { target -> failedTarget = if (openLink(target)) null else target }
    val colors = MiuixTheme.colorScheme

    GlassPageScaffold(
        title = "首页",
        modifier = modifier,
        overlay = { padding, _ ->
            AnimatedVisibility(
                visible = failedTarget != null,
                enter =
                    fadeIn(
                        folmeSpring<Float>(
                            damping = HomeLayoutSpec.FEEDBACK_SPRING_DAMPING,
                            response = HomeLayoutSpec.FEEDBACK_SPRING_RESPONSE,
                        ),
                    ),
                exit =
                    fadeOut(
                        folmeSpring<Float>(
                            damping = HomeLayoutSpec.FEEDBACK_SPRING_DAMPING,
                            response = HomeLayoutSpec.FEEDBACK_SPRING_RESPONSE,
                        ),
                    ),
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            start = HomeLayoutSpec.FeedbackEdgePadding,
                            end = HomeLayoutSpec.FeedbackEdgePadding,
                            bottom = padding.calculateBottomPadding() + HomeLayoutSpec.FeedbackBottomGap,
                        ),
            ) {
                Card(Modifier.fillMaxWidth()) {
                    Text(
                        "无法打开「${failedTarget?.label.orEmpty()}」，请确认已安装对应 App",
                        Modifier.padding(horizontal = UiSpacing.Lg, vertical = UiSpacing.Md),
                        style = MiuixTheme.textStyles.footnote1,
                        color = colors.onSurfaceVariantSummary,
                    )
                }
            }
        },
    ) {
        item(key = "random-banner") {
            RandomBannerCard(
                onClick = onRandomPlay,
                modifier = Modifier.fillMaxWidth().padding(start = UiSpacing.Md, end = UiSpacing.Md, top = UiSpacing.Xs, bottom = UiSpacing.XsPlus),
            )
        }
        item(key = "people-title") { SmallTitle("人物") }
        item(key = "people-cards") {
            PeopleCards(
                onOpenAudioLibrary = onOpenAudioLibrary,
                open = open,
            )
            Spacer(Modifier.height(UiSpacing.Md))
        }
        item(key = "live-title") { SmallTitle("直播间") }
        item(key = "live-card") { LiveCard(open = open) }
    }
}

@Composable
private fun PeopleCards(
    onOpenAudioLibrary: (String) -> Unit,
    open: (LinkTarget) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = UiSpacing.Md)) {
        if (maxWidth >= HomeLayoutSpec.CardsRowBreakpoint) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(UiSpacing.Md)) {
                PeopleCatalog.anchors.forEach { person ->
                    AnchorPersonCard(
                        person = person,
                        onOpenAudioLibrary = onOpenAudioLibrary,
                        open = open,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(UiSpacing.Md)) {
                PeopleCatalog.anchors.forEach { person ->
                    AnchorPersonCard(
                        person = person,
                        onOpenAudioLibrary = onOpenAudioLibrary,
                        open = open,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
