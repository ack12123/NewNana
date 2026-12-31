package com.tutupai.newnana.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.glass.GlassNavigationItem

internal fun glassNavigationItem(
    icon: ImageVector,
    label: String,
): GlassNavigationItem = GlassNavigationItem(icon = icon, label = label, contentDescription = label)
