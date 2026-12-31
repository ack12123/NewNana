// 自动生成（tools/generate-robolectric-r-stubs.py）——请勿手改；依赖变化后重跑脚本。
// Amper 不为 AAR 依赖生成 library R 类（AGP 会），Robolectric 沙箱加载 library
// 字节码里的 R.<type>.* 引用会 ClassNotFound。view tag 等仅比较 ID 的条目
// 从 0x7f000001 全局递增；需要 Resources 解析的条目显式别名到框架资源。

package androidx.window

class R {
    object attr {
        const val activityAction = 0x7f0001b2
        const val activityName = 0x7f0001b3
        const val alwaysExpand = 0x7f0001b4
        const val animationBackgroundColor = 0x7f0001b5
        const val clearTop = 0x7f0001b6
        const val dragRangeMaxRatio = 0x7f0001b7
        const val dragRangeMinRatio = 0x7f0001b8
        const val embeddingDividerColor = 0x7f0001b9
        const val embeddingDividerType = 0x7f0001ba
        const val embeddingDividerWidthDp = 0x7f0001bb
        const val finishPrimaryWithPlaceholder = 0x7f0001bc
        const val finishPrimaryWithSecondary = 0x7f0001bd
        const val finishSecondaryWithPrimary = 0x7f0001be
        const val isDraggingToFullscreenAllowed = 0x7f0001bf
        const val placeholderActivityName = 0x7f0001c0
        const val primaryActivityName = 0x7f0001c1
        const val secondaryActivityAction = 0x7f0001c2
        const val secondaryActivityName = 0x7f0001c3
        const val splitChangeAnimation = 0x7f0001c4
        const val splitCloseAnimation = 0x7f0001c5
        const val splitLayoutDirection = 0x7f0001c6
        const val splitMaxAspectRatioInLandscape = 0x7f0001c7
        const val splitMaxAspectRatioInPortrait = 0x7f0001c8
        const val splitMinHeightDp = 0x7f0001c9
        const val splitMinSmallestWidthDp = 0x7f0001ca
        const val splitMinWidthDp = 0x7f0001cb
        const val splitOpenAnimation = 0x7f0001cc
        const val splitRatio = 0x7f0001cd
        const val stickyPlaceholder = 0x7f0001ce
        const val tag = 0x7f0001cf
    }
    object id {
        const val adjacent = 0x7f0001d0
        const val always = 0x7f0001d1
        const val alwaysAllow = 0x7f0001d2
        const val alwaysDisallow = 0x7f0001d3
        const val androidx_window_activity_scope = 0x7f0001d4
        const val bottomToTop = 0x7f0001d5
        const val draggable = 0x7f0001d6
        const val fixed = 0x7f0001d7
        const val jumpCut = 0x7f0001d8
        const val locale = 0x7f0001d9
        const val ltr = 0x7f0001da
        const val never = 0x7f0001db
        const val rtl = 0x7f0001dc
        const val systemDefault = 0x7f0001dd
        const val topToBottom = 0x7f0001de
    }
    object styleable {
        @JvmField val ActivityFilter: IntArray = intArrayOf(0x0, 0x0)
        @JvmField val ActivityRule: IntArray = intArrayOf(0x0, 0x0)
        @JvmField val DividerAttributes: IntArray = intArrayOf(0x0, 0x0, 0x0, 0x0, 0x0, 0x0)
        @JvmField val SplitPairFilter: IntArray = intArrayOf(0x0, 0x0, 0x0)
        @JvmField val SplitPairRule: IntArray = intArrayOf(0x0, 0x0, 0x0, 0x0, 0x0, 0x0, 0x0, 0x0, 0x0, 0x0, 0x0, 0x0, 0x0, 0x0, 0x0)
        @JvmField val SplitPlaceholderRule: IntArray = intArrayOf(0x0, 0x0, 0x0, 0x0, 0x0, 0x0, 0x0, 0x0, 0x0, 0x0, 0x0, 0x0, 0x0, 0x0, 0x0)
        const val ActivityFilter_activityAction = 0
        const val ActivityFilter_activityName = 1
        const val ActivityRule_alwaysExpand = 0
        const val ActivityRule_tag = 1
        const val DividerAttributes_dragRangeMaxRatio = 0
        const val DividerAttributes_dragRangeMinRatio = 1
        const val DividerAttributes_embeddingDividerColor = 2
        const val DividerAttributes_embeddingDividerType = 3
        const val DividerAttributes_embeddingDividerWidthDp = 4
        const val DividerAttributes_isDraggingToFullscreenAllowed = 5
        const val SplitPairFilter_primaryActivityName = 0
        const val SplitPairFilter_secondaryActivityAction = 1
        const val SplitPairFilter_secondaryActivityName = 2
        const val SplitPairRule_animationBackgroundColor = 0
        const val SplitPairRule_clearTop = 1
        const val SplitPairRule_finishPrimaryWithSecondary = 2
        const val SplitPairRule_finishSecondaryWithPrimary = 3
        const val SplitPairRule_splitChangeAnimation = 4
        const val SplitPairRule_splitCloseAnimation = 5
        const val SplitPairRule_splitLayoutDirection = 6
        const val SplitPairRule_splitMaxAspectRatioInLandscape = 7
        const val SplitPairRule_splitMaxAspectRatioInPortrait = 8
        const val SplitPairRule_splitMinHeightDp = 9
        const val SplitPairRule_splitMinSmallestWidthDp = 10
        const val SplitPairRule_splitMinWidthDp = 11
        const val SplitPairRule_splitOpenAnimation = 12
        const val SplitPairRule_splitRatio = 13
        const val SplitPairRule_tag = 14
        const val SplitPlaceholderRule_animationBackgroundColor = 0
        const val SplitPlaceholderRule_finishPrimaryWithPlaceholder = 1
        const val SplitPlaceholderRule_placeholderActivityName = 2
        const val SplitPlaceholderRule_splitChangeAnimation = 3
        const val SplitPlaceholderRule_splitCloseAnimation = 4
        const val SplitPlaceholderRule_splitLayoutDirection = 5
        const val SplitPlaceholderRule_splitMaxAspectRatioInLandscape = 6
        const val SplitPlaceholderRule_splitMaxAspectRatioInPortrait = 7
        const val SplitPlaceholderRule_splitMinHeightDp = 8
        const val SplitPlaceholderRule_splitMinSmallestWidthDp = 9
        const val SplitPlaceholderRule_splitMinWidthDp = 10
        const val SplitPlaceholderRule_splitOpenAnimation = 11
        const val SplitPlaceholderRule_splitRatio = 12
        const val SplitPlaceholderRule_stickyPlaceholder = 13
        const val SplitPlaceholderRule_tag = 14
    }
}
