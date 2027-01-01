# NewNana

源码仓库：<https://github.com/ack12123/NewNana>
在线体验：<https://na.labr.cc.cd/>（备用：<https://ack12123.github.io/NewNana/>）

NewNana 是一个用 Kotlin Multiplatform 和 Compose Multiplatform 写的语音包播放器，同时支持 Android 和 Web（Kotlin/Wasm）。界面基于 Miuix 构建，带着连续曲率圆角、液态玻璃和悬浮底栏；Web 端优先从小米官方 CSS 按需加载 MiSans，同时随包附带一份 Noto Sans SC 回退字体子集（SIL OFL 1.1，来源与说明见 [PROVENANCE.md](<webApp/resources/fonts/PROVENANCE.md>)），不包含任何 Apple 字体或 SF Symbols 素材。

内置音频本身不放进 Git 仓库。Web 构建时会从 GitHub Release `audio-v1` 的附件取回音频，随 Worker Static Assets 同源发布（`AUDIO_BASE_URL` 保持占位地址即可直接播放）；Android 端则读取随包资源，或在你填入远程地址后改为在线加载。

> **Android 系统要求：Android 13（API 33）及以上**。Miuix 的液态玻璃与平滑圆角依赖 API 33 引入的 `RuntimeShader`，更低版本无法运行 Android 版。

## 主要功能

- **首页**：娜娜、开心姐、三梦三位主播入口，以及对应的平台主页和直播间链接。
- **曲库**：娜娜分为「失去 / 恢复 / 更多（AI、吟唱、王者、贝塔）」，开心姐和三梦采用按字母分组的浏览方式，右侧提供字母索引条。
- **搜索**：默认做名称子串匹配；打开设置里的模糊匹配后，也支持拼音全拼、首字母和跳字搜索。
- **播放**：统一的播放器状态机处理播放、暂停、恢复、进度拖动与自然播完回调。Android 接了前台服务与音频焦点；Web 使用 `HTMLAudioElement`，拖动进度时按需拉取整包 Blob 兜底，切换或停止曲目时会取消未完成的请求。
- **本地导入**：支持导入本机音频并管理已导入条目（目前为 Android 端能力）。
- **外观与偏好**：提供 Material You（Monet）取色、深浅色与跟随系统、连续圆角、液态玻璃、渐进模糊、悬浮底栏与悬浮播放条等选项，旧版存储键名保持兼容。
- **关于与许可**：关于页展示版本、仓库和外部链接；致谢页列出第三方项目；开源许可证页支持离线查看 Apache-2.0、MIT、BSD-3-Clause、SIL OFL 1.1 全文。

## 技术栈

| 项目 | 当前版本 |
| --- | --- |
| 构建工具 | Kotlin Toolchain / Amper 0.15.0 |
| Kotlin | 2.5.0 |
| Compose Multiplatform | 1.13.0 |
| 界面组件库 | Miuix 0.9.5-rc07（Android / Web 共用） |
| 取色算法 | Material Color Utilities 6.1.0（MaterialKolor 封装） |
| Android SDK | minSdk 33，compile / target 37 |
| 包名 | `com.tutupai.newnana` |

第三方依赖版本集中在 [libs.versions.toml](<libs.versions.toml>)，Kotlin、Compose 和 Android SDK 配置集中在 [common.module-template.yaml](<common.module-template.yaml>)，各模块通过 `apply` 复用。

## 目录结构

```text
androidApp/                  Android 应用入口
webApp/                      Web（Wasm）入口与静态资源
shared/src/                  共享业务、Miuix 页面、路由与播放器抽象
shared/src@android/          Android 实现：MediaPlayer、前台服务、本地导入
shared/src@wasmJs/           Web 实现：HTMLAudio、浏览器存储与日志
shared/test@android/         Robolectric + Compose UI 测试
docs/                        架构、设计、部署与合规文档
tools/                       开发与维护脚本（见 tools/README.md）
licenses/                    第三方许可全文
../NewNana-audio/            仓库外的音频目录（默认位置，不随 Git 分发）
```

核心入口很好找：[MainScreen.kt](<shared/src/MainScreen.kt>) 管理顶层状态、根 Backdrop 和底部留白；[MainRouteHost.kt](<shared/src/navigation/MainRouteHost.kt>) 负责 `NavDisplay` 路由与 Pager 页面分发；[ShellGlassNavigationHost.kt](<shared/src/navigation/ShellGlassNavigationHost.kt>) 挂载侧栏和底栏；[AppTheme.kt](<shared/src/theme/AppTheme.kt>) 把设置映射到 Miuix 主题；[TrackList.kt](<shared/src/ui/components/TrackList.kt>) 与 [SearchDock.kt](<shared/src/ui/components/SearchDock.kt>) 提供共享的曲目列表和搜索停靠栏。

## 本地构建

环境需要 JDK 25 和 Android SDK（API 37）。Windows 下用 `kotlin.bat`，macOS / Linux 下用 `./kotlin`。

如果想在本地听到内置曲目，可以把外部音频目录复制到 `shared/composeResources/files/audio/`（已加入 `.gitignore`），或者按 [docs/ASSETS.md](<docs/ASSETS.md>) 在 `shared/src/player/AudioEndpoint.kt` 填入远程 `AUDIO_BASE_URL`。增删音频后，记得跑一次 `python tools/gen_catalog.py` 更新 `shared/src/data/AudioCatalog.kt`，并同步更新 Release `audio-v1` 的附件。

```powershell
# Android Debug
.\kotlin.bat build -m androidApp -p android

# Android Release（未签名）
.\kotlin.bat build -m androidApp -v release

# Web Release
.\kotlin.bat build -m webApp -v release

# 共享代码测试（JVM / Robolectric + Compose UI，无需模拟器）
.\kotlin.bat test -m shared

# 一键验证（卫生检查 → shared 测试 → Web 构建与后处理 → 浏览器烟雾 → Android Debug）
python tools\verify_all.py
# 跳过某个阶段，例如暂不编译 Android：
python tools\verify_all.py --skip android

# Android Release 打包（补充许可文件并 zipalign）
python tools\package_release.py

# 本地预览 Web 版
.\kotlin.bat run -m webApp --port=8080 --no-open-browser
```

Web Release 产物输出在 `build/tasks/_webApp_buildWasmJsAppWasmJsRelease/`。发布或本地验证静态产物前，先跑一遍后处理脚本：

```powershell
python tools\finalize_web_dist.py
```

它会给核心 JS / WASM / CSS 加上内容哈希、注入模块预加载、写入 `_headers`、manifest 和带版本号的 Service Worker。完整说明见 [docs/DEPLOYMENT.md](<docs/DEPLOYMENT.md>)。

测试分三层：`shared/test@android` 跑 JVM 单测与 Robolectric 组件测试；`tools/web_smoke_test.py` 用真实 Chromium 和 WebKit 检查最终产物（包括字体延迟、失败重试和关键交互）；`tools/test_finalize_web_dist.py` 保护 Web 后处理脚本的哈希与预加载逻辑。另外 `tools/check_hygiene.py` 单独守着仓库卫生——必填配置、忽略规则、密钥扫描、许可与字体一致性、音频外置以及 Kotlin 未使用 import。

## Web 部署

仓库里配了几条 GitHub Actions 工作流：

- `test.yml`：运行 `shared` 测试。
- `lint.yml`：仓库卫生检查、Python 工具单测和 ktlint 1.8.0 格式检查。
- `ci.yml`：PR 或手动触发时复用 `build-web.yml` 构建并校验 Web 产物，同时跑 `androidApp` Debug 编译检查。
- `build-web.yml`：统一下载 `audio-v1` 音频包、安装 JDK 25、构建 Web Release、运行 `finalize_web_dist.py` 并做产物断言。
- `deploy-pages.yml`：推送 `main` 后发布到 GitHub Pages（<https://ack12123.github.io/NewNana/>）。因为 GitHub Pages 没有 `/font-fallback/` 代理，站点在这个域名下会直接使用随包 Noto Sans SC 子集，避开 iOS Safari 上远程分片加载不全导致的缺字。
- `deploy-web.yml`：推送 `main` 后在构建产物上跑 Chromium + WebKit 烟雾测试，再通过 `wrangler deploy` 部署到 Cloudflare Workers（需配置 `CLOUDFLARE_API_TOKEN` 与 `CLOUDFLARE_ACCOUNT_ID`）。主站 <https://na.labr.cc.cd/> 绑定自定义域名，关闭了 `*.workers.dev`，其中 `worker/index.js` 只接管 `/font-fallback/*` 字体回退代理，其余静态资源和音频由 Static Assets 直接返回。

Web 端要求 Chrome / Edge 119+ 或 Safari / iOS Safari 18.2+（Kotlin/Wasm 需要 WasmGC）。

## 开源许可

- 项目自有代码采用 [Apache License 2.0](<LICENSE>)，归属见 [NOTICE](<NOTICE>)。
- 第三方组件与字体说明见 [THIRD_PARTY_NOTICES.md](<THIRD_PARTY_NOTICES.md>)，全文在 [licenses/](<licenses/>)。
- 内置音频不随 Git 分发，版权归原作者及权利人所有，**不适用 Apache-2.0**；自行托管或对外分发前，请先确认相关权利。

## 相关文档

- [架构说明](<docs/ARCHITECTURE.md>)
- [设计系统与兼容性](<docs/DESIGN.md>)
- [构建与部署](<docs/DEPLOYMENT.md>)
- [音频素材管理](<docs/ASSETS.md>)
- [合规与隐私](<docs/COMPLIANCE.md>)
- [调试日志](<docs/LOGGING.md>)
- [工具脚本说明](<tools/README.md>)
- [第三方声明](<THIRD_PARTY_NOTICES.md>)
