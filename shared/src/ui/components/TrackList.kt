package com.tutupai.newnana.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tutupai.newnana.data.Track
import com.tutupai.newnana.player.PlayerController
import com.tutupai.newnana.ui.UiSpacing
import com.tutupai.newnana.ui.handCursor
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.PI
import kotlin.math.sin

/** 无索引条时曲目卡片的尾部内边距（索引态见 AlphabetIndexMath.TrackCardIndexedEndPadding）。 */
internal val TrackCardDefaultEndPadding = UiSpacing.Md

private const val WAVE_BAR_COUNT = 4
private const val WAVE_DURATION_MILLIS = 1150
private const val WAVE_BAR_WIDTH_FRACTION = 0.15f
private val WaveSize = 16.dp
private const val WAVE_PAUSED_ALPHA = 0.52f
private const val WAVE_PHASE_OFFSET = 1.35
private const val WAVE_SECONDARY_FACTOR = 2.0
private const val WAVE_SECONDARY_OFFSET = 0.85
private const val WAVE_PRIMARY_WEIGHT = 0.65f
private const val WAVE_SECONDARY_WEIGHT = 0.35f
private const val WAVE_AMPLITUDE_SCALE = 0.8f
private const val WAVE_AMPLITUDE_FLOOR = 0.2f
private val StaticWaveLevels = listOf(0.42f, 0.78f, 0.58f, 0.34f)

/**
 * 一组独立音频按钮网格：每首音频一张独立的 Miuix Card，各自绑定播放与独立按压反馈，
 * 不再装进同一个大分组盒子里堆叠。网格与卡片实现与搜索结果共用 [TrackGrid] / [TrackTileCard]。
 */
@Composable
internal fun TrackCard(
    tracks: List<Track>,
    controller: PlayerController,
    modifier: Modifier = Modifier,
    endPadding: Dp = TrackCardDefaultEndPadding,
) {
    if (tracks.isEmpty()) return
    TrackGrid(
        tracks = tracks,
        modifier = modifier.padding(start = UiSpacing.Md, end = endPadding, bottom = UiSpacing.SmPlus),
    ) { track, itemModifier ->
        val isCurrent = controller.currentTrack?.path == track.path
        TrackTileCard(
            track = track,
            isCurrent = isCurrent,
            isPlaying = isCurrent && controller.isPlaying,
            onClick = { controller.play(track) },
            modifier = itemModifier,
        )
    }
}

/**
 * 当前曲目右侧的动态音频波纹：播放时 4 根主色圆角音柱平滑律动，暂停时定格为低波形。
 * 相位只在绘制阶段读取，播放时每帧只重绘 Canvas，不触发整组件重组。
 */
@Composable
internal fun PlayingWaveIndicator(isPlaying: Boolean) {
    val primary = MiuixTheme.colorScheme.primary
    val description = if (isPlaying) "正在播放" else "已暂停"
    if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "playing-wave")
        val phase =
            transition.animateFloat(
                initialValue = 0f,
                targetValue = (2.0 * PI).toFloat(),
                animationSpec =
                    infiniteRepeatable(animation = tween(durationMillis = WAVE_DURATION_MILLIS, easing = LinearEasing)),
                label = "wave-phase",
            )
        WaveCanvas(color = primary, description = description, phase = { phase.value })
    } else {
        WaveCanvas(
            color = primary.copy(alpha = WAVE_PAUSED_ALPHA),
            description = description,
            phase = { null },
        )
    }
}

/** 波纹画布：[phase] 返回 null 时画暂停定格波形，否则按相位实时计算音柱高度。 */
@Composable
private fun WaveCanvas(
    color: Color,
    description: String,
    phase: () -> Float?,
) {
    Canvas(
        modifier =
            Modifier
                .size(WaveSize)
                .semantics { contentDescription = description },
    ) {
        val currentPhase = phase()
        val barW = size.width * WAVE_BAR_WIDTH_FRACTION
        val gap = (size.width - barW * WAVE_BAR_COUNT) / (WAVE_BAR_COUNT - 1)
        val corner = CornerRadius(barW / 2f, barW / 2f)
        for (index in 0 until WAVE_BAR_COUNT) {
            val level = if (currentPhase == null) StaticWaveLevels[index] else waveLevel(currentPhase, index)
            val h = (size.height * level).coerceAtLeast(barW)
            val left = index * (barW + gap)
            val top = (size.height - h) / 2f
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(barW, h),
                cornerRadius = corner,
            )
        }
    }
}

/** 由相位计算单根音柱的高度比例（0..1 之间，带上下限振幅），避免动画帧内分配列表。 */
private fun waveLevel(
    phase: Float,
    index: Int,
): Float {
    val p = phase.toDouble()
    val w1 = sin(p + index * WAVE_PHASE_OFFSET).toFloat()
    val w2 = sin(p * WAVE_SECONDARY_FACTOR - index * WAVE_SECONDARY_OFFSET).toFloat()
    val combined = (w1 * WAVE_PRIMARY_WEIGHT + w2 * WAVE_SECONDARY_WEIGHT) * 0.5f + 0.5f
    return combined.coerceIn(0f, 1f) * WAVE_AMPLITUDE_SCALE + WAVE_AMPLITUDE_FLOOR
}

/** 娜娜分类切换：Miuix 一体式玻璃胶囊 TabRow（GlassSegmentedTabRow），关闭毛玻璃时退化为实心胶囊。 */
@Composable
internal fun AudioCategoryTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop? = null,
    modifier: Modifier = Modifier,
) {
    val itemModifier =
        modifier
            .fillMaxWidth()
            .handCursor()
            .padding(start = UiSpacing.Md, end = UiSpacing.Md, top = UiSpacing.Xxs, bottom = UiSpacing.SmPlus)
    if (backdrop != null) {
        GlassSegmentedTabRow(
            tabs = tabs,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            backdrop = backdrop,
            modifier = itemModifier,
        )
    } else {
        TabRow(
            tabs = tabs,
            selectedTabIndex = selectedIndex,
            onTabSelected = onSelect,
            modifier = itemModifier,
        )
    }
}

/** 吸顶字母标题。 */
@Composable
internal fun LetterHeader(
    letter: Char,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth().background(MiuixTheme.colorScheme.surface)) {
        SmallTitle(text = letter.toString())
    }
}

@Composable
internal fun PlaybackErrorHint(
    controller: PlayerController,
    modifier: Modifier = Modifier,
) {
    controller.error?.let {
        Text(
            it,
            modifier.padding(horizontal = UiSpacing.Page, vertical = UiSpacing.Sm),
            color = MiuixTheme.colorScheme.error,
            style = MiuixTheme.textStyles.footnote1,
        )
    }
}

@Composable
internal fun EmptyHint(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        modifier.padding(horizontal = UiSpacing.Page, vertical = UiSpacing.Xl),
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        style = MiuixTheme.textStyles.footnote1,
    )
}

@Composable
internal fun TrackEmptyHint(
    query: String,
    modifier: Modifier = Modifier,
) = EmptyHint(if (query.isBlank()) "该分类下暂无音频" else "未找到匹配的音频", modifier)
