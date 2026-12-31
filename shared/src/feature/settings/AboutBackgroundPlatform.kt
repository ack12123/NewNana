package com.tutupai.newnana.feature.settings

/**
 * 宿主是否允许运行关于页的持续动画背景。
 *
 * 真实 Android 设备按运行时着色器能力决定；Robolectric 单元测试会误报支持
 * 并导致连续帧循环让 Compose 测试永不空闲，因此测试宿主固定关闭。
 */
internal expect fun isAboutFlowingBackgroundHostAllowed(): Boolean
