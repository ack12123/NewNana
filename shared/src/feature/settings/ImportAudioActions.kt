package com.tutupai.newnana.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ButtonDefaults

internal val ImportActionMinHeight = 44.dp
internal val ImportPrimaryMinHeight = 48.dp
internal val ImportDetailsMaxHeight = 160.dp
internal val ImportTrackListMaxHeight = 360.dp

@Composable
internal fun transparentTextButtonColors(textColor: Color) = ButtonDefaults.textButtonColors(color = Color.Transparent, textColor = textColor)
