# 设计系统与兼容性

NewNana 在 Android 和 Web 上共用同一套基于 Miuix 0.9.5-rc08 的界面语言，保持 Miuix / HyperOS 的页面节奏、液态玻璃和连续曲率圆角。

## 视觉约定

- **主题映射**：[AppTheme.kt](<../shared/src/theme/AppTheme.kt>) 把颜色模式、Monet、主题色、配色风格和色彩规格交给 Miuix `ThemeController`。
- **平滑圆角**：由 `LocalSquircleEnabled` 统一开关连续曲率圆角。
- **图标**：全部使用 `miuix-icons-symbol` 提供的 Miuix Symbols，不混入自绘图标或 Apple 素材。
- **材质分层**：顶栏、底栏、搜索框、下拉选择与悬浮播放器采用 Miuix 液态玻璃（`GlassTopAppBar`、`GlassNavigationBar`、`GlassTextField`、`GlassDropdownPreference`、`glassPanel`），常规列表与分组保持不透明 `Card`，让视线落在内容本身。
- **页面节奏**：卡片水平边距与组间距统一为 12dp，`SmallTitle` 放在 `Card` 外侧。正文最大宽度 920dp（`PlayerDockSpec.MaxWidth`）居中，顶栏、列表、搜索停靠栏和 mini 播放条对齐同一条垂直边线；窄屏用可折叠大标题，宽屏用紧凑标题。

## 动效与交互

- **按压反馈**：常规交互控件都使用 Miuix 原生组件，波纹由 `MiuixTheme` 的 `LocalIndication` 提供。只有悬浮播放器上四处整块点击区（空白浅染层、顶部小横条、封面卡、曲名）关闭了涟漪，但仍声明 `Role.Button` 和语义标签，方便键盘与读屏访问。
- **页面切换**：`HorizontalPager` 使用 `PagerInterceptionMode.CrossAxis` 接管横向手势，点按切页和滑动吸附共用 `PagerNavigationSpringSpec`；二级页走 Miuix 默认转场与 `NavSwipeDirection.LeftToRight` 侧滑返回，并通过 `rememberNavSystemCornerRadius()` 匹配屏幕圆角。
- **滚动与回弹**：触摸拖拽交给官方 `overScrollVertical(onOffsetChanged)`，同时关闭默认 `overscrollEffect` 避免双重拉伸；滚轮和触控板由 Compose 处理滚动与顶栏折叠。到达边界后，`wheelEdgeBounce` 只移动绘制层，手势停下后自动回弹。导入卡片内的嵌套列表同样走 `overScrollVertical()`。
- **列表增删动画**：静态曲库不启用 placement 弹簧，免得滚动时标题晃动；只有导入和搜索结果这类动态增删条目用 `fadeItem()` 做轻量淡入淡出。
- **字母索引条**：胶囊底衬、选中徽章和拖拽气泡都共用全局中性玻璃材质与 `backdrop` 采样，不叠主题色层，保留折射和边缘高光；字母本身用 `colors.primary` 高亮（徽章加粗）。气泡和徽章里的字母由 `OpticallyCenteredLetter` 测量真实字形墨迹中心并缓存偏移量，拖拽切字母既居中又顺滑。索引条右缘留出 12dp，手势层主动避让右侧滚动条热区（鼠标 14dp / 触摸 24dp），不互相抢触摸。

## 平台对照

| 层 | Android | Web |
| --- | --- | --- |
| 控件与玻璃 | Miuix 0.9.5-rc08 | Miuix 0.9.5-rc08（WasmJs） |
| 图标 | Miuix Symbols | Miuix Symbols |
| 取色 | Material Color Utilities 6.1.0 | 同左 |
| 字体 | 系统默认字体 | 运行时按需加载 MiSans；回退为随包 Noto Sans SC 子集（SIL OFL 1.1） |

## 设置存储兼容

旧版本的设置键名和取值序号全部原样保留，升级后不会丢配置：

| 存储键 | 默认值 | 含义 |
| --- | --- | --- |
| `theme_mode` | `0` | 0/1/2 为跟随系统/浅色/深色，+3 为对应 Monet 模式 |
| `key_color` | `0` | 默认或系统强调色，保留已有 ARGB 种子色 |
| `color_style` | `0` | `TonalSpot`，保持九种风格顺序不变 |
| `color_spec` | `0` | `Spec2021`；`1` 为 `Spec2025` |
| `enable_squircle` | `true` | 保留兼容的旧键名；对应新属性 `enableContinuousCorners` |
| `enable_blur` | `true` | 玻璃表面与工具栏模糊 |
| `glass_alpha` | `75` | 玻璃透明度（70 / 75 / 85 / 100，默认通透 75%） |
| `enable_floating_bar` | `true` | 悬浮播放条；关闭后贴底整宽 |
| `enable_floating_bar_blur` | `true` | 仅控制悬浮播放条折射 |
| `blur_strength` | `1` | 模糊强度（0 轻柔 / 1 标准 / 2 强烈 / 3 极致） |
| `enable_progressive_blur` | `true` | 支持时启用渐进模糊 |
| `enable_fuzzy_search` | `false` | 开启拼音与跳字模糊搜索 |
| `enable_swipe_dismiss` | `true` | 边缘侧滑返回 |

配色风格顺序固定为：`TonalSpot, Neutral, Vibrant, Expressive, Rainbow, FruitSalad, Monochrome, Fidelity, Content`。

分层和背景捕获机制见 [ARCHITECTURE.md](<ARCHITECTURE.md>)。
