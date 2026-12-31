package com.tutupai.newnana.settings

/**
 * 保留已有安装的六档存储值：0 跟随系统 / 1 浅色 / 2 深色。
 * +3 表示启用系统壁纸或自选 seed 的动态强调色；表面层级由 Miuix ColorScheme 决定。
 */
enum class ThemeMode(
    val value: Int,
) {
    SYSTEM(0),
    LIGHT(1),
    DARK(2),
    MONET_SYSTEM(3),
    MONET_LIGHT(4),
    MONET_DARK(5),
    ;

    val isSystem: Boolean get() = value == 0 || value == 3
    val isDark: Boolean get() = value == 2 || value == 5
    val isMonet: Boolean get() = value >= 3

    /** 折叠回非动态色档（供颜色模式菜单定位）。 */
    fun toNonMonetMode(): ThemeMode =
        when (this) {
            MONET_SYSTEM -> SYSTEM
            MONET_LIGHT -> LIGHT
            MONET_DARK -> DARK
            else -> this
        }

    /** 映射到对应亮度的 Monet 档（Monet 开关打开时调用）。 */
    fun toMonetMode(): ThemeMode =
        when (this) {
            SYSTEM -> MONET_SYSTEM
            LIGHT -> MONET_LIGHT
            DARK -> MONET_DARK
            else -> this
        }

    companion object {
        private val tabModes = listOf(SYSTEM, LIGHT, DARK)

        fun fromValue(value: Int): ThemeMode = entries.firstOrNull { it.value == value } ?: SYSTEM

        fun fromTabIndex(
            index: Int,
            monet: Boolean,
        ): ThemeMode {
            val base = tabModes[index.coerceIn(0, tabModes.lastIndex)]
            return if (monet) base.toMonetMode() else base
        }
    }
}
