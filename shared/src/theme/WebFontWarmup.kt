package com.tutupai.newnana.theme

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private const val WARMUP_DELAY_MS = 2500L
private const val EMOJI_FALLBACK_WARMUP =
    "😀😁😂🤣😊😍😘😎🤔😭😡👍👎👏🙏❤️💔🔥✨🎉🎵🎶🌹🐶🐱🍎☀️🌙⭐✅❌"

/**
 * 首帧稳定后再在透明层预热常用 emoji 回退分片，避免与首屏字体和音频抢占弱网带宽。
 */
@Composable
fun WebFontWarmup(enabled: Boolean = true) {
    if (!enabled) return
    var active by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(WARMUP_DELAY_MS)
        active = true
    }
    if (!active) return
    BasicText(
        text = EMOJI_FALLBACK_WARMUP,
        modifier = Modifier.alpha(0f).clearAndSetSemantics {},
        style = TextStyle(fontFamily = LocalAppFontFamily.current, fontSize = 1.sp),
        maxLines = 1,
    )
}
