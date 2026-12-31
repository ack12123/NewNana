package com.tutupai.newnana.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon

/** 桌面端鼠标悬停时显示手形指针（Miuix 交互组件自身不设置 pointerHoverIcon）。 */
fun Modifier.handCursor(): Modifier = pointerHoverIcon(PointerIcon.Hand)

/** 文本输入类控件使用工字形指针。 */
fun Modifier.textCursor(): Modifier = pointerHoverIcon(PointerIcon.Text)
