# 设计系统与兼容性

NewNana 的 Android 与 Web 界面统一基于 Miuix 0.9.5-rc07 构建，遵循 Miuix / HyperOS 风格的页面节奏、液态玻璃与连续圆角，不再维护自研设计系统或 iOS 风格组件。

## 视觉基础

- 主题入口：[AppTheme.kt](<../shared/src/theme/AppTheme.kt>) 将颜色模式、Monet、主题色、配色风格、色彩规格映射到 Miuix `ThemeController`。
- 平滑圆角：通过 `LocalSquircleEnabled` 控制 Miuix 连续曲率圆角。
- 图标：统一使用 `miuix-icons-symbol` 提供的 Miuix Symbols，不再维护自绘图标集。
- 玻璃表面：使用 `GlassTopAppBar`、`GlassNavigationBar`、`GlassTextField`、`GlassDropdownPreference` 与 `glassPanel` 等 Miuix 液态玻璃组件/材质；普通卡片使用不透明 `Card`。
- 页面节奏：卡片水平边距与组间距 12dp，`SmallTitle` 位于 `Card` 外，内容统一最大宽度 920dp 居中（`PlayerDockSpec.MaxWidth`），顶栏、列表、搜索停靠栏与 mini 播放条采用同一宽度；窄屏顶栏使用可折叠大标题，宽屏使用固定紧凑标题。

## 动效与手势

- **点击反馈**：所有交互控件均为 Miuix 原生组件（`Button` / `ArrowPreference` / `BasicComponent` / `SwitchPreference` / `GlassDropdownPreference` / `GlassIconButton` / Miuix `IconButton`），按压水波纹由 `MiuixTheme` 注入的 `LocalIndication` 提供；仅共享播放器面板的四处整块无涟漪点击区（`feature/player/PlayerPopupChrome.kt` 的空白浅染层、顶部小横条、封面卡与 `PlayerPopupControls.kt` 的曲名）使用 `clickable(indication = null)` 关闭涟漪，统一声明 `Role.Button` 与点按语义标签；除此之外项目内不使用自定义 `clickable` 或自研 ripple。
- **对等页面切换**：`HorizontalPager` 使用 Miuix `PagerInterceptionMode.CrossAxis` 接管横向手势，`PagerDefaults.flingBehavior` 的点按切页与滑动吸附共用 `PagerNavigationSpringSpec`，首尾页禁用横向 overscroll。
- **二级页转场**：`NavDisplay` 使用 Miuix `MiuixDefault` 转场、`NavSwipeDirection.LeftToRight` 侧滑返回（受「边缘侧滑返回」开关控制），并以 `rememberNavSystemCornerRadius()` 跟随设备屏幕圆角。
- **越界回弹**：主列表以官方 `overScrollVertical(onOffsetChanged)` 处理按压/拖拽，顶栏通过 `scrollBehavior.state.overscrollOffset` 跟随回弹，并关闭默认 `overscrollEffect` 防止双层位移；滚轮/触控板保持 Compose 原生滚动与 fling，不拦截边界事件、不自建惯性/回弹状态机（没有松手信号，自建状态机会导致抽搐）。导入卡片内的嵌套列表也使用 `overScrollVertical()`。
- **列表动效**：静态曲库与“更多”分组列表不使用 `animateItem` 的 placement 弹簧；只有导入、搜索结果等动态增删通过 `ListMotion.kt` 的 `fadeItem()` 做短 tween 淡入淡出（`placementSpec = null`），避免滚动时小标题抖动。
- **业务专用控件**：字母索引栏的淡入气泡与搜索建议面板展开属于 Miuix 未提供的业务交互，使用 Compose 动画实现；索引条底衬胶囊、选中徽章与气泡统一使用 `glassPanel`（全局 `rememberGlassStyle()` / `rememberGlassMaterial()` 与描边）：胶囊为中性主题玻璃，徽章与气泡直接复用底栏/顶栏同一套官方玻璃材质与 `backdrop` 采样（不叠加 primary 色层），保留模糊、折射和边缘高光并随玻璃不透明度/模糊强度/描边设置与明暗主题生效；字母用 `colors.primary`（徽章加粗）保证对比度，回退为 `surfaceContainerHigh`；气泡垂直跟随当前字母；气泡与徽章字母统一经 `OpticallyCenteredLetter` 按真实字形墨迹包围盒做绘制平移，对齐父 `Box` 圆心（不依赖布局框或行高近似）。右侧官方滚动条使用自定义 `StableLazyScrollBarAdapter`（缓存每项实测高度、真实像素刻度，小增量 `scrollBy`，大跳按前缀高度落项）；索引手势不抢滚动条 14dp/24dp 热区，索引条右缘距列右缘 12dp、overlay 上下各留 8dp、索引态卡片右侧让位 58dp。

## 平台实现

| 层 | Android | Web |
| --- | --- | --- |
| 控件与玻璃 | Miuix 0.9.5-rc07 | Miuix 0.9.5-rc07（WasmJs） |
| 图标 | Miuix Symbols | Miuix Symbols |
| 取色 | Material Color Utilities 6.1.0 | 同左 |
| 字体 | 系统默认字体 | 打包 Noto Sans SC 可变字体子集（SIL OFL 1.1） |

## 设置存储兼容

旧版本设置键保持原名与序号，升级后不丢失配置：

| 存储键 | 默认值 | 含义 |
| --- | --- | --- |
| `theme_mode` | `0` | 0/1/2 为跟随系统/浅色/深色，+3 为对应 Monet 模式 |
| `key_color` | `0` | 默认或系统强调色，保留已有 ARGB 种子色 |
| `color_style` | `0` | TonalSpot，保留九种风格顺序 |
| `color_spec` | `0` | Spec2021；`1` 为 Spec2025 |
| `enable_squircle` | `true` | 仅保留存储兼容；新属性为 `enableContinuousCorners` |
| `enable_blur` | `true` | 玻璃表面与工具栏模糊 |
| `enable_floating_bar` | `true` | 悬浮播放条，关闭时为贴底整宽 |
| `enable_floating_bar_blur` | `true` | 仅控制悬浮播放条折射 |
| `blur_strength` | `1` | 模糊强度档位（0 轻柔 / 1 标准 / 2 强烈 / 3 极致） |
| `enable_progressive_blur` | `true` | 能力支持时使用渐进模糊 |
| `enable_fuzzy_search` | `false` | 开启拼音与跳字模糊匹配 |
| `enable_swipe_dismiss` | `true` | 边缘侧滑返回 |

风格顺序固定为：`TonalSpot, Neutral, Vibrant, Expressive, Rainbow, FruitSalad, Monochrome, Fidelity, Content`。

背景捕获与整体分层约定见 [ARCHITECTURE.md](<ARCHITECTURE.md>)。