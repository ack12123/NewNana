# 架构说明

NewNana 是一个 Kotlin Multiplatform / Compose Multiplatform 项目，同一套业务逻辑、Miuix 页面与主题配置同时编译到 Android 和 Web（Kotlin/Wasm）。

## 模块划分

- `shared`：核心共享模块，包含 `commonMain`（`shared/src`）、Android 实现（`shared/src@android`）和 Wasm 实现（`shared/src@wasmJs`）。
- `androidApp`：Android 应用壳与入口。
- `webApp`：Wasm 应用壳、HTML 模板和静态资源。

## 目录与依赖方向

```text
shared/src/
├─ App.kt                 根组合与主题包装
├─ MainScreen.kt          顶层壳：状态归属、根 Backdrop、底部几何与浮层编排
├─ navigation/            路由定义、Pager 协调、玻璃侧栏与底栏宿主
├─ theme/                 Miuix 主题与 Web 字体接入
├─ settings/              分组设置（Theme / Glass / Behavior）与存储抽象
├─ data/                  曲目、人物清单、音频库注册表、搜索与导入校验
├─ player/                AudioEngine 抽象、PlayerController 与导入管理
├─ platform/              平台能力（Android Context、外链、系统栏）
├─ ui/                    页面壳、桌面输入适配、尺寸规格与玻璃工具
│  └─ components/         搜索停靠栏与结果面板、字母索引与气泡、曲目网格等
└─ feature/               home / library / nana / settings / player 等页面
```

依赖保持单向：`feature/*` 可以依赖 `ui/`、`player/`、`data/`、`settings/`；`ui/` 不反向依赖任何 `feature/*`；只有顶层 `MainScreen.kt` 负责把页面装进导航。共享尺寸规格（如 `PlayerDockSpec`）放在 `ui/`，播放器专属的几何插值和状态放在 `feature/player/`。

运行时只有两层壳：顶层壳（`MainScreen.kt` 及同包 `navigation/` 里的宿主组件）和页面壳（`ui/GlassPageScaffold.kt`）。手写文件尽量按单一职责控制在约 300 行以内（`AudioCatalog.kt`、`PinyinData.kt` 这类数据表除外），扩功能时优先放进对应职责文件或同包子组件，不把东西继续往页面根文件里堆。

## 状态、设置与播放链路

- **顶层状态**：[MainScreen.kt](<../shared/src/MainScreen.kt>) 是路由栈、Pager、播放器和导入管理器的唯一持有者，避免重复创建引擎。具体路由分发在 `navigation/MainRouteHost.kt`，宽屏常驻侧栏挂载在 `navigation/ShellGlassNavigationHost.kt`，窄屏底栏直接挂在 `Route.Shell` 内并采样专属 `shellBackdrop`（避免二级页面切入时底栏浮在转场上方），栈操作与日志在 `navigation/RouteActions.kt`，Pager 和鼠标拖页在 `navigation/ShellPager.kt`。
- **分组设置**：[AppSettings.kt](<../shared/src/settings/AppSettings.kt>) 只做聚合，实际状态拆成 `ThemeSettings`、`GlassSettings`、`BehaviorSettings` 三组，底层通过 `SettingsStorage` 接口注入。Web 端优先写 `localStorage`，只在 `localStorage` 不可用时退回到第一方功能性 Cookie（读取时仍兼容旧 Cookie）。
- **Android Context**：统一由 `shared/src@android/platform/PlatformContext.kt` 持有，`MainActivity` 启动界面前调用一次 `PlatformContext.init(applicationContext)`，业务层不再四处传 Context。
- **单一曲库注册表**：[AudioLibrary.kt](<../shared/src/data/AudioLibrary.kt>) 里的 `AudioLibraryCatalog.entries` 同时驱动侧栏入口、路由分发、随机播放池和 `PeopleCatalog.anchors`。要新增一个带音频库的人物，只要在外部音频目录新建同名一级目录、跑一遍 `tools/gen_catalog.py`，再到 `PeopleCatalog.all` 和 `AudioLibraryCatalog.entries` 各加一条记录就行；只加普通直播间人物则只需改 `PeopleCatalog.all`。
- **播放控制**：[PlayerController.kt](<../shared/src/player/PlayerController.kt>) 维护 `Idle / Playing / Paused` 状态机，通过 `AudioEngine` 与平台解耦。
  - **Android**：`AndroidAudioEngine` 基于 `MediaPlayer`，处理异步准备、音频焦点和前台服务通知。默认读取随包资源，填了真实 `AUDIO_BASE_URL` 后走 `audioUrl(path)` 流式加载；导入曲目直接读应用私有目录里的本地文件。
  - **Web**：基于 `HTMLAudioElement`。默认从同源路径 `composeResources/com.tutupai.newnana.resources/files/audio/...` 读取 Workers Static Assets 中的内置音频，填了远程 `AUDIO_BASE_URL` 时改走远程地址。拖动进度时会按需拉取整包 Blob 兜底；切换曲目、停止或释放引擎时，会通过 `AbortController` 立即取消还在进行的 Blob 下载。

## 播放器浮层拆分

`feature/player/` 把悬浮播放器拆成了几块边界清晰的小文件：

- `PlayerPopupState.kt`：展开进度状态机与跨页面唤起入口。
- `PlayerPopupMetrics.kt`：mini / 展开态所有控件的纯几何插值与速度计算，方便单测。
- `PlayerPopupHost.kt`：显隐过渡、退场缓存、进度轮询、拖拽通道和尺寸约束。
- `PlayerPopupPanel.kt`：共享玻璃底板、拖拽手势与子控件装配（收起与展开是同一块面板）。
- `PlayerPopupChrome.kt`：空白按压浅染层、顶部小横条和封面卡。
- `PlayerPopupControls.kt`：曲名、进度行、来源副标题以及收起/播放暂停/停止按钮。

## 页面壳、输入适配与性能细节

- **页面壳**：`ui/GlassPageScaffold.kt` 负责 Miuix `Scaffold`、折叠大标题、常驻 `VerticalScrollBar` 和页面级 `Backdrop`。
- **桌面滚动与越界**：`DesktopPointerScroll.kt` 补齐了鼠标左键拖拽滚动；滚轮与触控板保留 Compose 原生滚动与顶栏折叠联动，按压/拖拽越界交给官方 `overScrollVertical`。`WheelEdgeBounce.kt` 在 `Final` pass 观察越界输入，复用 Miuix 三次阻尼曲线与临界阻尼弹簧，并同步 `scrollBehavior.state.overscrollOffset` 让大标题联动拉伸，反向滑动平滑退回且过滤惯性拖尾。右侧滚动条用 `StableLazyScrollBarAdapter.kt` 记录实测项高，窗口宽度改变时重新测量。
- **Web 视口保护**：`webApp/resources/index.html` 拦截触控板捏合产生的 `Ctrl+wheel` 和 WebKit `gesture` 事件，防止 `visualViewport` 被意外放大后把右侧滚动条挤出屏幕；真机偶发缩放抖动带了 150ms 防抖和 `1.05` 阈值，确认仍异常时最多自动重载恢复一次。
- **底部遮挡计算**：`ui/AppLayoutSpec.kt` 的 `bottomChromeGeometry` 统一根据实测的底栏和搜索停靠栏高度，算出 mini 播放条锚点与 `LocalBottomOverlayInset`，页面不再各自写死留白高度。
- **低开销渲染细节**：播放波纹在绘制循环内直接算高度，不在动画帧里分配列表；`OpticallyCenteredLetter` 用模块级有界缓存保存字形光学偏移，索引条重复拖拽不再反复触发离屏栅格化和像素回读；关于页对齐 Miuix 官方 `BgEffectBackground` 随首帧立即渲染，并提前在主界面空闲时预编译并缓存 `AboutBackgroundPainter`（滚动淡出后暂停着色器帧循环和颜色弹簧协程，着色器也对 `color.a` 做了下限保护避免除零）。
- **Web 字体与弱网优化**：Web 主字体按需加载小米官方 MiSans 可变字体（`WebFetch.kt` 直接按 32 位块从 `Uint8Array` 拷贝二进制字节，跳过 Base64 编解码；仅注册实际使用的 4 档字重）；首屏启动不再并行预拉 1.07 MiB 随包 Noto，仅在 MiSans 超时或异常时按需回退，首屏就绪后在非省流/非 2G 网络下后台预热常用二级界面字形分片避免切页跳字；`sw.js` 在跨版本 `newnana-fonts-v1` 缓存中持久保留 MiSans 与回退分片，`WebFontWarmup` 延后 4 秒再预热 emoji 回退分片。

## 界面、主题与背景捕获

Android 与 Web 统一基于 Miuix 0.9.5-rc08（`miuix-ui`、`miuix-preference`、`miuix-glass`、`miuix-icons-symbol`、`miuix-nav`）构建。

- [AppTheme.kt](<../shared/src/theme/AppTheme.kt>) 把颜色模式、Monet、种子色、配色风格与色彩规格映射到 `ThemeController`；连续圆角由 `LocalSquircleEnabled` 控制。
- `NavDisplay` 内挂着 `Route.Shell`（内部用 `HorizontalPager` 承载「首页 / 设置」），音频库、主题、关于、致谢、许可证都是二级路由。
- 页面级玻璃使用 `Backdrop`：每个页面先用 `rememberLayerBackdrop` 录制主体内容供顶栏、搜索栏与字母索引条采样；`MainScreen.kt` 再用根级 `rootBackdrop` 录制整个 `NavDisplay` 输出，供悬浮播放面板和底栏采样。任何控件都不消费包含自身的祖先捕获；关闭毛玻璃时退回不透明 `surface`。
- 字母索引条的底衬胶囊、选中徽章和气泡都复用 `rememberGlassPanel` 与全局中性玻璃材质，字母本身使用主题 `primary` 高亮，回退色为 `surfaceContainerHigh`。

## 测试分层

自动化测试全部跑在 `shared/test@android`（JVM / Robolectric），不依赖模拟器；Web 侧由 Playwright 测最终静态产物。

- **L1 纯逻辑单测**：覆盖格式化、状态机、路径编解码、音频格式校验、导航顺序等纯函数。
- **L2 Robolectric Compose 组件测试**：在 `AppTheme` 内验证展示型组件的语义文案与交互回调。
- **L3 Web 冒烟与交互回归**：`tools/web_smoke_test.py` 对 `tools/serve_web.py` 提供的静态产物跑 Chromium / WebKit，检查启动状态、字体延迟与失败重试，以及「首页 → 设置 → 首页 → 娜娜音频库」的语义基线对比（基线在 `tools/smoke-baselines/<browser>.json`）。
- **卫生检查**：`tools/check_hygiene.py` 检查密钥、许可、字体来源、音频外置、未使用 import、测试布局和未跟踪残留。

```text
python tools/check_hygiene.py                          # 仓库卫生门禁
kotlin test -m shared                                  # L1 + L2 单测与组件测试
python tools/web_smoke_test.py --url http://127.0.0.1:8081/  # L3 冒烟与交互回归
python tools/web_smoke_test.py --record-baseline       # 重录 Web 语义基线
python tools/verify_all.py                             # 完整验证流水线
```

`shared/test@android/androidx/**/R.kt` 是由 `tools/generate-robolectric-r-stubs.py` 生成的 Robolectric 桩类，只在测试时用到。
