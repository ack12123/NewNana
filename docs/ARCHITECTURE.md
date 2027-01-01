# 架构说明

NewNana 是 Kotlin Multiplatform / Compose Multiplatform 项目，目标平台为 Android 与 Web（Kotlin/Wasm），共享同一套业务逻辑、Miuix 页面实现与主题配置。

## 模块划分

- `shared`：共享模块（KMP 库），包含 `commonMain`（`shared/src`）、Android actual（`shared/src@android`）与 Wasm actual（`shared/src@wasmJs`）。
- `androidApp`：Android 应用壳与入口。
- `webApp`：Wasm 应用壳、HTML 模板与 Web 资源。

## 分层

```text
shared/src/
├─ App.kt                 应用根组合与主题包装
├─ MainScreen.kt          顶层壳组合根：状态所有权、根 Backdrop、底部几何与浮层编排
├─ navigation/            路由定义、Shell 对等目的地/Pager 协调、玻璃侧栏与底栏宿主
├─ theme/                 Miuix 主题与字体接入
├─ settings/              分组设置（Theme / Glass / Behavior）与可注入存储接口
├─ data/                  曲目、人物清单、音频库注册表、搜索与导入校验
├─ player/                AudioEngine 抽象、PlayerController、导入管理
├─ platform/              平台级能力（Android Context 入口、外链、系统栏）
├─ ui/                    页面壳、桌面输入适配、共享组件、尺寸规格与玻璃效果
│  └─ components/         搜索停靠栏与结果面板、字母索引栏与气泡/数学、播放控制等共享组件
└─ feature/               home / library / nana / settings / player 等页面与子组件
```

依赖方向保持单向：`feature/*` 可以依赖 `ui/`、`player/`、`data/`、`settings/`；`ui/` 基础层不依赖任何 `feature/*`；只有顶层 `MainScreen.kt` 负责把页面装配进导航并组合 `feature`。共享尺寸与布局约定（例如 `PlayerDockSpec`）放在 `ui/`；跨层的播放器数学计算与状态放在 `feature/player` 内部并由 Host 组合。

**壳层约束**：运行时只有两层壳——顶层壳（组合根 `MainScreen.kt` 及其同包 `navigation/` 下的宿主子组件）与页面级壳 `ui/GlassPageScaffold.kt`（折叠标题、背景采集、官方滚动条）；不建立额外的 `shell` / `ui/shell` 包装层。`navigation/` 中的文件只是顶层壳按职责拆出的实现细节，不是新的层级。

**文件组织约定**：按单一职责把大文件分散成同包小文件，目标是单个手写文件不超过约 300 行（`PinyinData.kt`、`AudioCatalog.kt` 这类型数据表除外）；拆文件只移动实现，不增加包装层或改变组件边界。新增功能优先放进对应职责文件或新建同包子组件文件，而不是继续堆进页面根文件。

## 状态、设置与平台初始化

- [MainScreen.kt](<../shared/src/MainScreen.kt>) 是路由栈、Pager 状态、播放器与导入管理器的唯一所有者，避免重复创建引擎或导入列表；只负责顶层状态、根 Backdrop、底部几何与浮层定位。路由分发在 `navigation/MainRouteHost.kt`（`NavDisplay`、Shell 页面分支与二级页面 entry），壳层玻璃导航挂载在 `navigation/ShellGlassNavigationHost.kt`；路由栈操作（重复入栈保护、导航日志与路由标签）在 `navigation/RouteActions.kt`；对等目的地与选择协调在 `navigation/ShellDestination.kt`，Pager 与桌面鼠标拖页在 `navigation/ShellPager.kt`，大屏侧栏在 `navigation/GlassNavigationRailHost.kt`，窄屏底栏在 `navigation/GlassNavigationBarHost.kt`。
- [AppSettings.kt](<../shared/src/settings/AppSettings.kt>) 只做聚合，具体状态按主题（`ThemeSettings`）、玻璃（`GlassSettings`）、行为（`BehaviorSettings`）拆组；持久化通过 `SettingsStorage` 接口注入，默认实现兼容既有 `SettingsStore` 键名。新增设置项放进对应分组，测试可注入内存实现。
- Android 全应用上下文统一由 `shared/src@android/platform/PlatformContext.kt` 持有，宿主在 `MainActivity` 创建界面前调用一次 `PlatformContext.init(applicationContext)`；播放器、设置存储、导入存储与外链跳转不再从业务包获取 Context。
- 人物与音频库的对应关系只注册一次：[AudioLibrary.kt](<../shared/src/data/AudioLibrary.kt>) 的 `AudioLibraryCatalog.entries` 决定侧栏导航项、路由分发、随机播放池与 `PeopleCatalog.anchors`。新增带音频库的人物：在外部音频目录（默认 `../NewNana-audio`）下建同名一级目录并运行 `tools/gen_catalog.py`（自动收入 `AudioCatalog.letterTracks`），再在 `PeopleCatalog.all` 加人物、在 `AudioLibraryCatalog.entries` 注册一条（`allTracks = AudioCatalog.tracksOf("<目录名>")`）；新增普通人物只改 `PeopleCatalog.all`。
- [PlayerController.kt](<../shared/src/player/PlayerController.kt>) 维护 `Idle / Playing / Paused` 状态，并通过 `AudioEngine` 接口与平台解耦。
- Android 实现 `AndroidAudioEngine` 基于 `MediaPlayer`，负责异步准备、音频焦点、前台服务通知；内置曲目在配置真实 `AUDIO_BASE_URL` 后通过 `AudioEndpoint.kt` 的 `audioUrl(path)` 从远程地址流式加载（占位地址下读取随包音频资源），导入音频直接播放应用私有目录下的本地文件。
- Web 实现基于 `HTMLAudioElement`，音频地址同样由 `AudioEndpoint.kt` 生成：占位地址下按站点同源路径 `composeResources/com.tutupai.newnana.resources/files/audio/...` 读取 Workers Static Assets 上的随包音频（由 CI 从 GitHub Release `audio-v1` 附件取回并打入部署包）；填入远程 `AUDIO_BASE_URL` 时改走远程加载。拖动进度的 Blob 兜底使用同源整包 fetch，远程地址则依赖目标站点的 CORS 配置。

## 播放器面板拆分

`feature/player/` 中播放器浮层按职责拆分，保持单一几何来源：

- `PlayerPopupState.kt`：展开进度状态机与跨页面打开入口。
- `PlayerPopupMetrics.kt`：mini/展开态所有控件的纯几何插值与速度计算，可单元测试覆盖连续性、对称性与越界约束。
- `PlayerPopupHost.kt`：显隐过渡、退场缓存、进度轮询、拖拽事件通道与尺寸约束。
- `PlayerPopupPanel.kt`：共享玻璃面板底、拖拽手势与各子组件装配（mini 与展开态同一块面板）。
- `PlayerPopupChrome.kt`：mini 外框元素（空白按压浅染、顶部小横条、封面卡）。
- `PlayerPopupControls.kt`：曲名、进度行、来源副标题、收起/播放暂停/停止按钮等内部控件。

## 页面壳与桌面输入适配

- `ui/GlassPageScaffold.kt` 是唯一的页面级壳，负责 Miuix `Scaffold`、折叠大标题、官方 `VerticalScrollBar`、页面录制 `Backdrop` 与内容槽；桌面输入适配放在同包 `DesktopPointerScroll.kt`（鼠标按压拖拽滚动与嵌套滚动增量派发）与 `WheelOverscroll.kt`（滚轮/触控板边界越界）。它们不是壳，只是输入转换实现：主列表按压/拖拽由官方 `overScrollVertical` 处理并关闭默认 `overscrollEffect` 防止双层位移；滚轮/触控板平时保持 Compose 原生滚动，列表到边界后由 `WheelOverscroll` 把同方向增量喂给官方 `MiuixOverscrollEffect`（经 `Modifier.overscroll` 挂到列表上，只做视觉位移，不替代 `overScrollVertical`）做阻尼拉伸，输入静默 140ms 后调用一次官方 `applyToFling(Velocity.Zero)` 弹簧收回；反向输入不经过它的逐像素抵扣，而是立刻起弹并把增量直接交给列表滚动（`dispatchNestedScrollDelta`）。Initial pass 只在已越界时接管（避免滚动容器 `isScrolling` 吞掉边界事件），Main pass 在子级与列表自身都没消费时才接管。右侧滚动条不自动淡出，轨道与 6dp 拖柄常驻可见并支持点击/拖拽；其 `ScrollBarAdapter` 由同包 `StableLazyScrollBarAdapter.kt` 以「已测项高前缀 + 真实像素」为刻度，避免 LazyList 可见项平均高度随卡片/小标题混排跳变把拖拽闭环放大成拖柄抽搐；小增量走 `scrollBy`、大跳按前缀高度定位目标项与项内偏移，顶栏拿到的仍是真实滚动像素。桌面 `mouseDragScroll` 不接管已被滚动条/索引条消费的按下。
- Web 视口保护在 `webApp/resources/index.html`：拦截 Edge/Chrome 触控板捏合产生的 `Ctrl+wheel` 与 WebKit `gesture` 事件，避免 `visualViewport` pinch 放大把 Compose 画布与右侧滚动条挤出视口；若视口仍被异常捏合，只自动重载恢复一次，防止重载循环。
- 底层遮挡统一由 `ui/AppLayoutSpec.kt` 的 `bottomChromeGeometry` 推导：`MainScreen` 读取悬浮底栏与页面停靠栏的实测高度，经由同包 `BottomOverlayInset.kt` 的 `rememberBottomChromeState` 统一汇总，算出 mini 播放条锚点与页面额外 `LocalBottomOverlayInset`；页面壳只按该值加一次列表底部留白，不再按页面硬编码 92dp/18dp/20dp 等锚点或重复叠加安全区。
- 页面内大文件同样按子组件拆分：首页根 `feature/home/HomeScreen.kt` 只保留布局编排，卡片在 `HomeCards.kt`、人物卡在 `AnchorPersonCard.kt`、入口按钮在 `HomeEntryButton.kt`；设置导入卡片在 `ImportAudioCard.kt`、已导入列表在 `ImportAudioTrackList.kt`、元数据摘要在 `ImportAudioMetadata.kt`；搜索框在 `SearchDock.kt`、结果面板在 `SearchResultsPanel.kt`，曲目网格断点/网格与曲目卡片在 `ui/components/TrackGrid.kt`（曲目列表与搜索结果共用）；字母索引条在 `AlphabetIndexBar.kt`、气泡在 `AlphabetIndexBubble.kt`、刻度数学在 `AlphabetIndexMath.kt`，带实色回退的玻璃 Modifier 由 `ui/RememberGlassPanel.kt` 的 `rememberGlassPanel` 记忆；导入管理器在 `player/import/ImportedAudioManager.kt`、批次汇总文案在 `AudioImportSummary.kt`、组合入口在 `RememberImportedAudioManager.kt`；Android 音频引擎在 `AudioEngine.android.kt`、远端音频地址与路径编码在 `player/AudioEndpoint.kt`、焦点控制在 `AudioFocusController.kt`、播放器通知的 PendingIntent 构造在 `PlaybackNotificationIntents.kt`，跨平台 best-effort 清理在 `util/BestEffort.kt`。

## 界面与主题

- 共享层使用 Miuix 0.9.5-rc07（`miuix-ui` / `miuix-preference` / `miuix-glass` / `miuix-icons-symbol` / `miuix-nav`）构建 Android 与 Web 界面，不再包含自研 iOS 风格设计系统或旧玻璃渲染库。
- [AppTheme.kt](<../shared/src/theme/AppTheme.kt>) 将颜色模式、Monet、主题色、配色风格与色彩规格映射到 Miuix `ThemeController`；连续圆角通过 `LocalSquircleEnabled` 控制；`TextStyles` 统一叠加系统字体（Android）或 Web 按需加载的 MiSans 子集（官方 CDN 不可用时回退 Noto Sans SC 子集）。
- 页面外壳采用 `NavDisplay` + `Route.Shell`：`Shell` 内用 `HorizontalPager` 承载「首页 / 设置」两个对等目的地，由 `GlassNavigationBar` 与共享 `ShellSelectionCoordinator` 驱动；音频库、主题、关于、致谢作为二级路由入栈。跨页滑动使用 Miuix `pagerGestureOverride(CrossAxis)` 与 `PagerNavigationSpringSpec`，详情页使用 Miuix 默认转场、侧滑返回与系统圆角裁切（`rememberNavSystemCornerRadius`）。新增顶层对等页时扩展 `navigation/ShellDestination.kt`、`navigation/ShellPager.kt` 的页面分支与 `navigation/GlassNavigationBarHost.kt` 的图标；新增二级页面时在 `navigation/Routes.kt` 加路由并在 `navigation/MainRouteHost.kt` 的 `NavDisplay` 中补 entry。
- 点击反馈、列表滚动与越界回弹均由 Miuix 组件和工具提供；桌面端缺失的鼠标拖拽入口由 `ui/DesktopPointerScroll.kt` 补充。字母索引栏在 `ui/components/AlphabetIndexBar.kt`，刻度/气泡几何常量与公式集中在 `AlphabetIndexMath.kt`（右缘 12dp 避开滚动条拖柄与鼠标悬停条、overlay 上下各留 8dp、卡片让位 58dp，手势层对落在滚动条 14dp/24dp 热区内的按下不消费）；底衬胶囊、选中徽章与气泡统一使用 `glassPanel`（由 `ui/RememberGlassPanel.kt` 的 `rememberGlassPanel` 以稳定标量参数作 key 记忆）与 `MiuixTheme` 全局玻璃样式/材质，徽章与气泡复用底栏/顶栏同一套官方玻璃材质与 backdrop 采样、不叠加 primary 色层，字母用主题 primary（徽章加粗）并保留折射与边缘高光，回退为实色 surfaceContainerHigh；气泡垂直跟随当前字母，气泡与徽章的字母由 `OpticallyCenteredLetter` 离屏栅格化测量真实墨迹包围盒并平移对齐圆心（同一实例内有界缓存补偿量，拖动切换字母不重复测量）；共享播放面板在 `feature/player`，内部使用 Miuix 材质、形状、官方玻璃样式与主题 token。

## 背景捕获

页面级玻璃使用 Miuix `Backdrop`：

1. 每个页面以 `rememberLayerBackdrop(backgroundColor = colors.surface)` 创建页面录制层，页面主体通过 `Modifier.layerBackdrop(backdrop)` 录制，供 `GlassTopAppBar`、`GlassIconButton`、玻璃搜索停靠栏与字母索引轨道采样。
2. [MainScreen.kt](<../shared/src/MainScreen.kt>) 用根级 `rootBackdrop` 录制整个 `NavDisplay` 输出（含页面自身顶栏与底栏），位于录制层之外的悬浮播放面板与 `GlassNavigationBar` 共享该 `rootBackdrop` 采样。
3. 任何控件都不消费包含自身的祖先捕获；`enableBlur = false` 时退回不透明 `surface` 表面。

## 测试

测试全部在 `shared/test@android` 源集下运行（JVM / Robolectric），不依赖模拟器或真机；Web/wasmJs 侧由 Playwright 对最终静态产物做真实浏览器回归。分层如下：

- **L1 纯逻辑 / 状态 / 适配器单测**：无 Compose 渲染，直接断言格式化函数、枚举状态机、曲目路径编解码、音频格式识别、导航对等目的地顺序等。覆盖 `util/`、`settings/`、`data/`、`navigation/` 中的纯函数。
- **L2 Robolectric Compose 组件测试**：在 `AppTheme` 内渲染非保护的展示型组件，断言语义文案与按压回调（如首页入口按钮、关于页身份信息）。播放器、搜索停靠栏、字母索引/玻璃/滚动条等在其他任务范围内的组件不在本层重复装配。
- **L3 Web 冒烟与关键交互回归**：`tools/web_smoke_test.py` 对 `tools/serve_web.py` 起的本地静态产物跑 Chromium / WebKit，覆盖启动与字体延迟/失败状态；交互流程为 首页 → 设置 → 首页 → 娜娜音频库，逐态断言必需文案（导航、人物库、搜索停靠栏），并把各态截图留存到 `build/smoke-snapshots/<browser>/`。
- **语义快照基线**：交互流程收集 Compose 语义树的独立 `aria-label`（稳定可操作名称），与 `tools/smoke-baselines/<browser>.json` 做基线对比；基线缺失时只跳过对比不阻断门禁，`--record-baseline`（verify_all 对应 `--record-web-baseline`）重新生成。文案计数等随曲库变化的自由文本不进基线，避免曲库增删造成误报。
- **卫生门禁**：`tools/check_hygiene.py` 在既有密钥/许可/目录检查之外，校验测试文件命名与布局（测试用例必须以 `Test.kt` 结尾，夹具 / Fake / Shadow 除外）、必备工具脚本、基线 JSON 有效性，并分类未跟踪条目：生成物 / 缓存目录直接判失败，源码与配置文件列警告（`--strict-untracked` 才转为失败）。

一键流水线由 `tools/verify_all.py` 串联：仓库卫生 → shared 分层单测与 Robolectric 组件测试 → Web Release 构建与 finalize → 浏览器冒烟 / 交互回归 → Android Debug 构建；可用 `--skip`、`--skip-interactions`、`--skip-startup-states` 分段关闭。测试目录中的 `androidx/**/R.kt` 是由 `tools/generate-robolectric-r-stubs.py` 生成的 Robolectric 桩类（仅测试使用，不是业务组件依赖）。

### 本地命令

```text
python tools/check_hygiene.py                         # 仓库卫生门禁（含测试布局 / 未跟踪残留 / 基线）
kotlin test -m shared                                 # L1 纯逻辑 + L2 Robolectric Compose 组件测试
python tools/web_smoke_test.py --url http://127.0.0.1:8081/          # L3 启动冒烟 + 交互回归 + 基线对比
python tools/web_smoke_test.py --record-baseline       # 重新生成 Web 语义基线
python tools/verify_all.py                            # 完整流水线（卫生 → shared → Web → 冒烟 → Android）
```
