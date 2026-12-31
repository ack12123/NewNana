package com.tutupai.newnana.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tutupai.newnana.ui.handCursor
import com.tutupai.newnana.ui.rememberGlassMaterial
import com.tutupai.newnana.ui.rememberGlassPanel
import com.tutupai.newnana.ui.rememberGlassStroke
import com.tutupai.newnana.ui.rememberGlassStyle
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.anim.folmeSpring
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.material.GlassCapsule
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

private val BadgeSize = 22.dp
private val RailPaddingTop = 6.dp
private val RailPaddingBottom = 6.dp
private val TickRowHeight = 18.dp
private val TrackMinHeight = 120.dp
private val TrackFloorHeight = 72.dp
private val TrackHeightReserve = 32.dp
private const val MAX_TICKS = 26
private const val SELECTION_SCALE_FLOOR = 0.7f
private const val SELECTION_SCALE_MIN = 0.72f
private const val SELECTION_SPRING_DAMPING = 0.78f
private const val SELECTION_SPRING_RESPONSE = 0.24f

/**
 * 右侧字母索引条：
 * - 底衬胶囊、选中徽章与拖拽气泡都使用 MiuixTheme 全局玻璃样式与材质（明暗/模糊档位/玻璃不透明度），
 *   徽章与气泡以主题 primary 作官方 SrcOver 颜色层、onPrimary 文字，胶囊保持中性主题玻璃；
 * - 细等距刻度字母 + 拖动时正圆徽章与左侧正圆气泡，气泡垂直跟随当前按下字母；
 * - activeLetter 只从可见刻度集合中命中；
 * - 底衬胶囊直接占满含上下留白的容器高度（顶部 [RailPaddingTop]、底部 [RailPaddingBottom]），
 *   上下留白对称，使首字母 A 与末尾 `#` 的选中徽章距胶囊边缘保持相同间距。
 */
@Composable
internal fun AlphabetIndexBar(
    letters: List<Char>,
    itemIndexByLetter: Map<Char, Int>,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    scrollBehavior: top.yukonga.miuix.kmp.basic.ScrollBehavior? = null,
    backdrop: Backdrop? = null,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val colors = MiuixTheme.colorScheme
    val glassStroke = rememberGlassStroke()
    val themeGlassStyle = rememberGlassStyle()
    val neutralMaterial = rememberGlassMaterial()

    val capsuleBackground =
        rememberGlassPanel(
            backdrop = backdrop,
            shape = GlassCapsule,
            style = themeGlassStyle,
            material = neutralMaterial,
            stroke = glassStroke,
            shadow = GlassShadows.Low,
            shading = false,
            fallbackColor = colors.surfaceContainerHigh,
            fallbackCornerRadius = IndexBarWidth / 2,
        )
    // 徽章/气泡与底栏 SearchDock、顶栏使用同一套 Miuix 官方玻璃 style + material + backdrop 采样，
    // 不再叠加 primary 色层；主题色只用于字母本身，保留模糊、折射和边缘高光并跟随设置档位。
    val badgeBackground =
        rememberGlassPanel(
            backdrop = backdrop,
            shape = GlassCapsule,
            style = themeGlassStyle,
            material = neutralMaterial,
            stroke = glassStroke,
            shadow = GlassShadows.Low,
            fallbackColor = colors.surfaceContainerHigh,
            fallbackCornerRadius = BadgeSize / 2,
        )

    val ticks = remember(letters) { indexBarTickLetters(letters, MAX_TICKS) }
    var activeLetter by remember { mutableStateOf<Char?>(null) }
    var bubbleLetter by remember { mutableStateOf<Char?>(null) }

    val rowHeight = TickRowHeight
    val rowPx = with(density) { rowHeight.toPx() }
    val badgePx = with(density) { BadgeSize.toPx() }
    val railPaddingTopPx = with(density) { RailPaddingTop.toPx() }

    val selectionScale = remember { Animatable(1f) }
    LaunchedEffect(activeLetter) {
        val current = activeLetter
        if (current != null) {
            if (selectionScale.value < SELECTION_SCALE_FLOOR) selectionScale.snapTo(SELECTION_SCALE_MIN)
            selectionScale.animateTo(1f, folmeSpring(damping = SELECTION_SPRING_DAMPING, response = SELECTION_SPRING_RESPONSE))
        } else {
            selectionScale.snapTo(1f)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
        val availableTrackHeight = (maxHeight - TrackHeightReserve).coerceAtLeast(TrackMinHeight)
        val trackHeightDp = (rowHeight * ticks.size.toFloat()).coerceAtMost(availableTrackHeight).coerceAtLeast(TrackFloorHeight)
        val trackHeightPx = with(density) { trackHeightDp.toPx() }
        val containerHeightPx = with(density) { maxHeight.toPx() }
        val railHeightPx = with(density) { (trackHeightDp + RailPaddingTop + RailPaddingBottom).toPx() }
        val railTopPx = ((containerHeightPx - railHeightPx) / 2f).coerceAtLeast(0f)

        // 当前阅读位置映射到实际绘制的刻度字母，避免非拖动态强调色落在未抽到的字母上。
        val firstVisible = listState.firstVisibleItemIndex
        val currentTick =
            remember(ticks, itemIndexByLetter, firstVisible) {
                ticks.lastOrNull { letter -> (itemIndexByLetter[letter] ?: Int.MAX_VALUE) <= firstVisible } ?: ticks.firstOrNull()
            }

        val select: (Char?) -> Unit = { letter ->
            activeLetter = letter
            bubbleLetter = letter
            if (letter != null) {
                val target = itemIndexByLetter[letter]
                if (target != null) {
                    scrollBehavior?.let { sb ->
                        sb.state.heightOffset = sb.state.heightOffsetLimit
                    }
                    scope.launch { listState.scrollToItem(target.coerceAtLeast(0)) }
                }
            }
        }

        // 左侧正圆气泡：仅拖动时显示，垂直中心跟随当前按下的字母
        bubbleLetter?.let { letter ->
            AlphabetIndexBubble(
                letter = letter,
                centerY = railTopPx + railPaddingTopPx + indexBarCenterPx(ticks, letter, trackHeightPx, rowPx),
                containerHeightPx = containerHeightPx,
                backdrop = backdrop,
                style = themeGlassStyle,
                material = neutralMaterial,
                glassStroke = glassStroke,
                modifier = Modifier.align(Alignment.TopEnd),
            )
        }

        Box(
            modifier =
                Modifier
                    .padding(end = IndexBarEndMargin)
                    .width(IndexBarGutter)
                    .height(trackHeightDp + RailPaddingTop + RailPaddingBottom),
        ) {
            // 胶囊底衬：占满含上下留白的整个容器，使用主题玻璃而不是实色透明填充
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .width(IndexBarWidth)
                        .fillMaxHeight()
                        .then(capsuleBackground),
            )

            // 刻度与手势区域：位于胶囊内部，保持原有的轨道高度与坐标
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = RailPaddingTop)
                        .width(IndexBarGutter)
                        .height(trackHeightDp),
            ) {
                // 正圆选中徽章：位置精确落在 activeLetter（必为可见刻度）中心
                val selectedLetter = activeLetter
                if (selectedLetter != null) {
                    val badgeCenterY = indexBarCenterPx(ticks, selectedLetter, trackHeightPx, rowPx)
                    val scale = selectionScale.value.coerceAtLeast(0.01f)
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.TopCenter)
                                .offset { IntOffset(0, (badgeCenterY - (badgePx * scale) / 2f).roundToInt()) }
                                .size(with(density) { (badgePx * scale).toDp() })
                                .then(badgeBackground),
                        contentAlignment = Alignment.Center,
                    ) {
                        // 中性玻璃底上用主题 primary 粗字标识选中项，同样按字形墨迹中心补偿。
                        OpticallyCenteredLetter(
                            text = selectedLetter.toString(),
                            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primary,
                        )
                    }
                }

                // 等距可见刻度字母：固定槽高容器内居中对齐，文字中心严格等于槽中心
                ticks.forEach { letter ->
                    if (letter == activeLetter) return@forEach
                    val center = indexBarCenterPx(ticks, letter, trackHeightPx, rowPx)
                    val isSegmentCurrent = activeLetter == null && letter == currentTick
                    val baseStyle = MiuixTheme.textStyles.footnote2
                    val style =
                        if (isSegmentCurrent) {
                            baseStyle.copy(color = colors.primary)
                        } else {
                            baseStyle.copy(color = colors.onSurfaceVariantSummary)
                        }
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.TopCenter)
                                .offset { IntOffset(0, (center - rowPx / 2f).roundToInt()) }
                                .width(IndexBarWidth)
                                .height(rowHeight),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = letter.toString(),
                            style = style,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                // 单一手势协程统一处理点按与连续滑动：按下即命中可见刻度，松手复位
                Box(
                    modifier =
                        Modifier
                            .matchParentSize()
                            .handCursor()
                            .pointerInput(ticks, trackHeightPx) {
                                val hoverStripPx = ScrollBarHoverStrip.toPx()
                                val touchStripPx = ScrollBarTouchStrip.toPx()
                                val endMarginPx = IndexBarEndMargin.toPx()
                                val gutterWidthPx = size.width.toFloat()
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    // 右侧滚动条热区（鼠标 14dp / 触摸 24dp）优先：落在其中的按下不消费，交给滚动条拖拽。
                                    val stripPx = if (down.type == PointerType.Touch) touchStripPx else hoverStripPx
                                    val distanceFromColumnRight = endMarginPx + (gutterWidthPx - down.position.x)
                                    if (distanceFromColumnRight < stripPx) return@awaitEachGesture
                                    down.consume()
                                    select(indexBarLetterAt(ticks, down.position.y, trackHeightPx, rowPx))
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            select(null)
                                            break
                                        }
                                        change.consume()
                                        val next = indexBarLetterAt(ticks, change.position.y, trackHeightPx, rowPx)
                                        if (next != activeLetter) select(next)
                                    }
                                }
                            },
                )
            }
        }
    }
}
