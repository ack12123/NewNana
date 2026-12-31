// 自动生成（tools/generate-robolectric-r-stubs.py）——请勿手改；依赖变化后重跑脚本。
// Amper 不为 AAR 依赖生成 library R 类（AGP 会），Robolectric 沙箱加载 library
// 字节码里的 R.<type>.* 引用会 ClassNotFound。view tag 等仅比较 ID 的条目
// 从 0x7f000001 全局递增；需要 Resources 解析的条目显式别名到框架资源。

package androidx.appcompat.resources

class R {
    object drawable {
        const val abc_vector_test = 0x7f000003
    }
    object styleable {
        @JvmField val AnimatedStateListDrawableCompat: IntArray = intArrayOf(0x1010196, 0x101011c, 0x101030c, 0x101030d, 0x1010195, 0x1010194)
        @JvmField val AnimatedStateListDrawableItem: IntArray = intArrayOf(0x1010199, 0x10100d0)
        @JvmField val AnimatedStateListDrawableTransition: IntArray = intArrayOf(0x1010199, 0x101044a, 0x101044b, 0x1010449)
        @JvmField val StateListDrawable: IntArray = intArrayOf(0x1010196, 0x101011c, 0x101030c, 0x101030d, 0x1010195, 0x1010194)
        @JvmField val StateListDrawableItem: IntArray = intArrayOf(0x1010199)
        const val AnimatedStateListDrawableCompat_android_constantSize = 0
        const val AnimatedStateListDrawableCompat_android_dither = 1
        const val AnimatedStateListDrawableCompat_android_enterFadeDuration = 2
        const val AnimatedStateListDrawableCompat_android_exitFadeDuration = 3
        const val AnimatedStateListDrawableCompat_android_variablePadding = 4
        const val AnimatedStateListDrawableCompat_android_visible = 5
        const val AnimatedStateListDrawableItem_android_drawable = 0
        const val AnimatedStateListDrawableItem_android_id = 1
        const val AnimatedStateListDrawableTransition_android_drawable = 0
        const val AnimatedStateListDrawableTransition_android_fromId = 1
        const val AnimatedStateListDrawableTransition_android_reversible = 2
        const val AnimatedStateListDrawableTransition_android_toId = 3
        const val StateListDrawableItem_android_drawable = 0
        const val StateListDrawable_android_constantSize = 0
        const val StateListDrawable_android_dither = 1
        const val StateListDrawable_android_enterFadeDuration = 2
        const val StateListDrawable_android_exitFadeDuration = 3
        const val StateListDrawable_android_variablePadding = 4
        const val StateListDrawable_android_visible = 5
    }
}
