// 自动生成（tools/generate-robolectric-r-stubs.py）——请勿手改；依赖变化后重跑脚本。
// Amper 不为 AAR 依赖生成 library R 类（AGP 会），Robolectric 沙箱加载 library
// 字节码里的 R.<type>.* 引用会 ClassNotFound。view tag 等仅比较 ID 的条目
// 从 0x7f000001 全局递增；需要 Resources 解析的条目显式别名到框架资源。

package androidx.core

class R {
    object attr {
        const val alpha = 0x7f000104
        const val font = 0x7f000105
        const val fontProviderAuthority = 0x7f000106
        const val fontProviderCerts = 0x7f000107
        const val fontProviderFallbackQuery = 0x7f000108
        const val fontProviderFetchStrategy = 0x7f000109
        const val fontProviderFetchTimeout = 0x7f00010a
        const val fontProviderPackage = 0x7f00010b
        const val fontProviderQuery = 0x7f00010c
        const val fontProviderSystemFontFamily = 0x7f00010d
        const val fontStyle = 0x7f00010e
        const val fontVariationSettings = 0x7f00010f
        const val fontWeight = 0x7f000110
        const val lStar = 0x7f000111
        const val nestedScrollViewStyle = 0x7f000112
        const val queryPatterns = 0x7f000113
        const val shortcutMatchRequired = 0x7f000114
        const val ttcIndex = 0x7f000115
    }
    object color {
        const val androidx_core_ripple_material_light = 0x7f000116
        const val androidx_core_secondary_text_default_material_light = 0x7f000117
        const val call_notification_answer_color = 0x7f000118
        const val call_notification_decline_color = 0x7f000119
        const val notification_action_color_filter = 0x7f00011a
        const val notification_icon_bg_color = 0x7f00011b
    }
    object dimen {
        const val compat_button_inset_horizontal_material = 0x7f00011c
        const val compat_button_inset_vertical_material = 0x7f00011d
        const val compat_button_padding_horizontal_material = 0x7f00011e
        const val compat_button_padding_vertical_material = 0x7f00011f
        const val compat_control_corner_material = 0x7f000120
        const val compat_notification_large_icon_max_height = 0x7f000121
        const val compat_notification_large_icon_max_width = 0x7f000122
        const val notification_action_icon_size = 0x7f000123
        const val notification_action_text_size = 0x7f000124
        const val notification_big_circle_margin = 0x7f000125
        const val notification_content_margin_start = 0x7f000126
        const val notification_large_icon_height = 0x7f000127
        const val notification_large_icon_width = 0x7f000128
        const val notification_main_column_padding_top = 0x7f000129
        const val notification_media_narrow_margin = 0x7f00012a
        const val notification_right_icon_size = 0x7f00012b
        const val notification_right_side_padding_top = 0x7f00012c
        const val notification_small_icon_background_padding = 0x7f00012d
        const val notification_small_icon_size_as_large = 0x7f00012e
        const val notification_subtext_size = 0x7f00012f
        const val notification_top_pad = 0x7f000130
        const val notification_top_pad_large_text = 0x7f000131
    }
    object drawable {
        const val ic_call_answer = 0x7f000132
        const val ic_call_answer_low = 0x7f000133
        const val ic_call_answer_video = 0x7f000134
        const val ic_call_answer_video_low = 0x7f000135
        const val ic_call_decline = 0x7f000136
        const val ic_call_decline_low = 0x7f000137
        const val notification_action_background = 0x7f000138
        const val notification_bg = 0x7f000139
        const val notification_bg_low = 0x7f00013a
        const val notification_bg_low_normal = 0x7f00013b
        const val notification_bg_low_pressed = 0x7f00013c
        const val notification_bg_normal = 0x7f00013d
        const val notification_bg_normal_pressed = 0x7f00013e
        const val notification_icon_background = 0x7f00013f
        const val notification_oversize_large_icon_bg = 0x7f000140
        const val notification_template_icon_bg = 0x7f000141
        const val notification_template_icon_low_bg = 0x7f000142
        const val notification_tile_bg = 0x7f000143
        const val notify_panel_notification_icon_bg = 0x7f000144
    }
    object id {
        const val accessibility_action_clickable_span = 0x7f000145
        const val accessibility_custom_action_0 = 0x7f000146
        const val accessibility_custom_action_1 = 0x7f000147
        const val accessibility_custom_action_10 = 0x7f000148
        const val accessibility_custom_action_11 = 0x7f000149
        const val accessibility_custom_action_12 = 0x7f00014a
        const val accessibility_custom_action_13 = 0x7f00014b
        const val accessibility_custom_action_14 = 0x7f00014c
        const val accessibility_custom_action_15 = 0x7f00014d
        const val accessibility_custom_action_16 = 0x7f00014e
        const val accessibility_custom_action_17 = 0x7f00014f
        const val accessibility_custom_action_18 = 0x7f000150
        const val accessibility_custom_action_19 = 0x7f000151
        const val accessibility_custom_action_2 = 0x7f000152
        const val accessibility_custom_action_20 = 0x7f000153
        const val accessibility_custom_action_21 = 0x7f000154
        const val accessibility_custom_action_22 = 0x7f000155
        const val accessibility_custom_action_23 = 0x7f000156
        const val accessibility_custom_action_24 = 0x7f000157
        const val accessibility_custom_action_25 = 0x7f000158
        const val accessibility_custom_action_26 = 0x7f000159
        const val accessibility_custom_action_27 = 0x7f00015a
        const val accessibility_custom_action_28 = 0x7f00015b
        const val accessibility_custom_action_29 = 0x7f00015c
        const val accessibility_custom_action_3 = 0x7f00015d
        const val accessibility_custom_action_30 = 0x7f00015e
        const val accessibility_custom_action_31 = 0x7f00015f
        const val accessibility_custom_action_4 = 0x7f000160
        const val accessibility_custom_action_5 = 0x7f000161
        const val accessibility_custom_action_6 = 0x7f000162
        const val accessibility_custom_action_7 = 0x7f000163
        const val accessibility_custom_action_8 = 0x7f000164
        const val accessibility_custom_action_9 = 0x7f000165
        const val action_container = 0x7f000166
        const val action_divider = 0x7f000167
        const val action_image = 0x7f000168
        const val action_text = 0x7f000169
        const val actions = 0x7f00016a
        const val async = 0x7f00016b
        const val blocking = 0x7f00016c
        const val chronometer = 0x7f00016d
        const val dialog_button = 0x7f00016e
        const val edit_text_id = 0x7f00016f
        const val forever = 0x7f000170
        const val hide_ime_id = 0x7f000171
        const val icon = 0x7f000172
        const val icon_group = 0x7f000173
        const val info = 0x7f000174
        const val italic = 0x7f000175
        const val line1 = 0x7f000176
        const val line3 = 0x7f000177
        const val normal = 0x7f000178
        const val notification_background = 0x7f000179
        const val notification_main_column = 0x7f00017a
        const val notification_main_column_container = 0x7f00017b
        const val right_icon = 0x7f00017c
        const val right_side = 0x7f00017d
        const val tag_accessibility_actions = 0x7f00017e
        const val tag_accessibility_clickable_spans = 0x7f00017f
        const val tag_accessibility_heading = 0x7f000180
        const val tag_accessibility_pane_title = 0x7f000181
        const val tag_compat_insets_dispatch = 0x7f000182
        const val tag_on_apply_window_listener = 0x7f000183
        const val tag_on_receive_content_listener = 0x7f000184
        const val tag_on_receive_content_mime_types = 0x7f000185
        const val tag_screen_reader_focusable = 0x7f000186
        const val tag_state_description = 0x7f000187
        const val tag_system_bar_state_monitor = 0x7f000188
        const val tag_transition_group = 0x7f000189
        const val tag_unhandled_key_event_manager = 0x7f00018a
        const val tag_unhandled_key_listeners = 0x7f00018b
        const val tag_window_insets_animation_callback = 0x7f00018c
        const val text = 0x7f00018d
        const val text2 = 0x7f00018e
        const val time = 0x7f00018f
        const val title = 0x7f000190
    }
    object integer {
        const val status_bar_notification_info_maxnum = 0x7f000191
    }
    object layout {
        const val custom_dialog = 0x7f000192
        const val ime_base_split_test_activity = 0x7f000193
        const val ime_secondary_split_test_activity = 0x7f000194
        const val notification_action = 0x7f000195
        const val notification_action_tombstone = 0x7f000196
        const val notification_template_custom_big = 0x7f000197
        const val notification_template_icon_group = 0x7f000198
        const val notification_template_part_chronometer = 0x7f000199
        const val notification_template_part_time = 0x7f00019a
    }
    object string {
        const val call_notification_answer_action = 0x7f00019b
        const val call_notification_answer_video_action = 0x7f00019c
        const val call_notification_decline_action = 0x7f00019d
        const val call_notification_hang_up_action = 0x7f00019e
        const val call_notification_incoming_text = 0x7f00019f
        const val call_notification_ongoing_text = 0x7f0001a0
        const val call_notification_screening_text = 0x7f0001a1
        const val status_bar_notification_info_overflow = 0x7f0001a2
    }
    object style {
        const val TextAppearance_Compat_Notification = 0x7f0001a3
        const val TextAppearance_Compat_Notification_Info = 0x7f0001a4
        const val TextAppearance_Compat_Notification_Line2 = 0x7f0001a5
        const val TextAppearance_Compat_Notification_Time = 0x7f0001a6
        const val TextAppearance_Compat_Notification_Title = 0x7f0001a7
        const val Widget_Compat_NotificationActionContainer = 0x7f0001a8
        const val Widget_Compat_NotificationActionText = 0x7f0001a9
    }
    object styleable {
        @JvmField val Capability: IntArray = intArrayOf(0x0, 0x0)
        @JvmField val ColorStateListItem: IntArray = intArrayOf(0x0, 0x101031f, 0x10101a5, 0x1010647, 0x0)
        @JvmField val FontFamily: IntArray = intArrayOf(0x0, 0x0, 0x0, 0x0, 0x0, 0x0, 0x0, 0x0)
        @JvmField val FontFamilyFont: IntArray = intArrayOf(0x1010532, 0x101053f, 0x1010570, 0x1010533, 0x101056f, 0x0, 0x0, 0x0, 0x0, 0x0)
        @JvmField val FontFamilyProviderFallback: IntArray = intArrayOf(0x0, 0x0, 0x0)
        @JvmField val GradientColor: IntArray = intArrayOf(0x101020b, 0x10101a2, 0x10101a3, 0x101019e, 0x1010512, 0x1010513, 0x10101a4, 0x101019d, 0x1010510, 0x1010511, 0x1010201, 0x10101a1)
        @JvmField val GradientColorItem: IntArray = intArrayOf(0x10101a5, 0x1010514)
        const val Capability_queryPatterns = 0
        const val Capability_shortcutMatchRequired = 1
        const val ColorStateListItem_alpha = 0
        const val ColorStateListItem_android_alpha = 1
        const val ColorStateListItem_android_color = 2
        const val ColorStateListItem_android_lStar = 3
        const val ColorStateListItem_lStar = 4
        const val FontFamilyFont_android_font = 0
        const val FontFamilyFont_android_fontStyle = 1
        const val FontFamilyFont_android_fontVariationSettings = 2
        const val FontFamilyFont_android_fontWeight = 3
        const val FontFamilyFont_android_ttcIndex = 4
        const val FontFamilyFont_font = 5
        const val FontFamilyFont_fontStyle = 6
        const val FontFamilyFont_fontVariationSettings = 7
        const val FontFamilyFont_fontWeight = 8
        const val FontFamilyFont_ttcIndex = 9
        const val FontFamilyProviderFallback_fontProviderQuery = 0
        const val FontFamilyProviderFallback_fontProviderSystemFontFamily = 1
        const val FontFamilyProviderFallback_fontVariationSettings = 2
        const val FontFamily_fontProviderAuthority = 0
        const val FontFamily_fontProviderCerts = 1
        const val FontFamily_fontProviderFallbackQuery = 2
        const val FontFamily_fontProviderFetchStrategy = 3
        const val FontFamily_fontProviderFetchTimeout = 4
        const val FontFamily_fontProviderPackage = 5
        const val FontFamily_fontProviderQuery = 6
        const val FontFamily_fontProviderSystemFontFamily = 7
        const val GradientColorItem_android_color = 0
        const val GradientColorItem_android_offset = 1
        const val GradientColor_android_centerColor = 0
        const val GradientColor_android_centerX = 1
        const val GradientColor_android_centerY = 2
        const val GradientColor_android_endColor = 3
        const val GradientColor_android_endX = 4
        const val GradientColor_android_endY = 5
        const val GradientColor_android_gradientRadius = 6
        const val GradientColor_android_startColor = 7
        const val GradientColor_android_startX = 8
        const val GradientColor_android_startY = 9
        const val GradientColor_android_tileMode = 10
        const val GradientColor_android_type = 11
    }
}
