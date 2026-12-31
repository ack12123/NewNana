package com.tutupai.newnana.theme

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

private const val EMOJI_FALLBACK_WARMUP =
    "😀😁😂🤣😊😍😘😎🤔😭😡👍👎👏🙏❤️💔🔥✨🎉🎵🎶🌹🐶🐱🍎☀️🌙⭐✅❌"

/**
 * Web 端启动后在透明层预先触发 emoji 回退字体下载，让浏览器缓存回退分片；
 * 用户后续在搜索框输入常见 emoji 时无需等待 /font-fallback/ 的首次网络加载。
 */
@Composable
fun WebFontWarmup() {
    BasicText(
        text = EMOJI_FALLBACK_WARMUP,
        modifier = Modifier.alpha(0f).clearAndSetSemantics {},
        style = TextStyle(fontFamily = LocalAppFontFamily.current, fontSize = 1.sp),
        maxLines = 1,
    )
}
