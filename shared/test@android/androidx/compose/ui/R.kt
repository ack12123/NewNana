// 自动生成（tools/generate-robolectric-r-stubs.py）——请勿手改；依赖变化后重跑脚本。
// Amper 不为 AAR 依赖生成 library R 类（AGP 会），Robolectric 沙箱加载 library
// 字节码里的 R.<type>.* 引用会 ClassNotFound。view tag 等仅比较 ID 的条目
// 从 0x7f000001 全局递增；需要 Resources 解析的条目显式别名到框架资源。

package androidx.compose.ui

class R {
    object color {
        const val vector_tint_color = 0x7f0000c3
        const val vector_tint_theme_color = 0x7f0000c4
    }
    object id {
        const val accessibility_custom_action_0 = 0x7f0000c5
        const val accessibility_custom_action_1 = 0x7f0000c6
        const val accessibility_custom_action_10 = 0x7f0000c7
        const val accessibility_custom_action_11 = 0x7f0000c8
        const val accessibility_custom_action_12 = 0x7f0000c9
        const val accessibility_custom_action_13 = 0x7f0000ca
        const val accessibility_custom_action_14 = 0x7f0000cb
        const val accessibility_custom_action_15 = 0x7f0000cc
        const val accessibility_custom_action_16 = 0x7f0000cd
        const val accessibility_custom_action_17 = 0x7f0000ce
        const val accessibility_custom_action_18 = 0x7f0000cf
        const val accessibility_custom_action_19 = 0x7f0000d0
        const val accessibility_custom_action_2 = 0x7f0000d1
        const val accessibility_custom_action_20 = 0x7f0000d2
        const val accessibility_custom_action_21 = 0x7f0000d3
        const val accessibility_custom_action_22 = 0x7f0000d4
        const val accessibility_custom_action_23 = 0x7f0000d5
        const val accessibility_custom_action_24 = 0x7f0000d6
        const val accessibility_custom_action_25 = 0x7f0000d7
        const val accessibility_custom_action_26 = 0x7f0000d8
        const val accessibility_custom_action_27 = 0x7f0000d9
        const val accessibility_custom_action_28 = 0x7f0000da
        const val accessibility_custom_action_29 = 0x7f0000db
        const val accessibility_custom_action_3 = 0x7f0000dc
        const val accessibility_custom_action_30 = 0x7f0000dd
        const val accessibility_custom_action_31 = 0x7f0000de
        const val accessibility_custom_action_4 = 0x7f0000df
        const val accessibility_custom_action_5 = 0x7f0000e0
        const val accessibility_custom_action_6 = 0x7f0000e1
        const val accessibility_custom_action_7 = 0x7f0000e2
        const val accessibility_custom_action_8 = 0x7f0000e3
        const val accessibility_custom_action_9 = 0x7f0000e4
        const val androidx_compose_ui_view_compose_view_context = 0x7f0000e5
        const val androidx_compose_ui_view_composition_context = 0x7f0000e6
        const val auto_clear_focus_behavior_tag = 0x7f0000e7
        const val compose_view_saveable_id_tag = 0x7f0000e8
        const val consume_window_insets_tag = 0x7f0000e9
        const val hide_in_inspector_tag = 0x7f0000ea
        const val inspection_slot_table_set = 0x7f0000eb
        const val wrapped_composition_tag = 0x7f0000ec
    }
    object string {
        const val androidx_compose_ui_autofill = 0x7f0000ed
        const val close_drawer = 0x7f0000ee
        const val close_sheet = 0x7f0000ef
        const val default_error_message = 0x7f0000f0
        // 原生 Popup 的中性窗口标题：未打包 Compose 字符串，使用可解析的框架资源。
        const val default_popup_window_title = android.R.string.untitled
        const val dropdown_menu = 0x7f0000f2
        const val in_progress = 0x7f0000f3
        const val indeterminate = 0x7f0000f4
        const val navigation_menu = 0x7f0000f5
        const val not_selected = 0x7f0000f6
        const val range_end = 0x7f0000f7
        const val range_start = 0x7f0000f8
        const val selected = 0x7f0000f9
        const val snackbar_pane_title = 0x7f0000fa
        const val state_empty = 0x7f0000fb
        const val state_off = 0x7f0000fc
        const val state_on = 0x7f0000fd
        const val switch_role = 0x7f0000fe
        const val tab = 0x7f0000ff
        const val template_percent = 0x7f000100
    }
    object style {
        const val DialogWindowTheme = 0x7f000101
        const val FloatingDialogWindowTheme = 0x7f000102
    }
}
