package com.tutupai.newnana.theme

import androidx.compose.ui.graphics.Color
import com.tutupai.newnana.data.SocialPlatform

internal fun platformContentColor(
    platform: SocialPlatform,
    dark: Boolean,
): Color =
    when (platform) {
        SocialPlatform.Douyin -> if (dark) Color(0xFFFF8FA3) else Color(0xFFC9184A)
        SocialPlatform.Kuaishou -> if (dark) Color(0xFFFFB37C) else Color(0xFFC2410C)
    }
