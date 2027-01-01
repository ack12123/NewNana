# NewNana

源码仓库：<https://github.com/ack12123/NewNana>
在线体验（Web 版）：<https://na.labr.cc.cd/>（GitHub Pages 备用：<https://ack12123.github.io/NewNana/>）

NewNana 是一个语音包播放器，使用 Kotlin Multiplatform 与 Compose Multiplatform 开发，同时提供 Android 与 Web（Kotlin/Wasm）版本。界面基于 Miuix 组件库构建，保留连续曲率平滑圆角、液态玻璃与悬浮底栏；Web 以 MiSans 官方 CSS 按需加载为主字体，随包仅打包 Noto Sans SC 回退字体子集（SIL OFL 1.1，来源与许可见 [PROVENANCE.md](<webApp/resources/fonts/PROVENANCE.md>)），不打包 Apple 字体或 SF Symbols 素材。内置音频不提交到 Git 仓库：Web 构建从 GitHub Release `audio-v1` 附件取回音频并随 Worker Static Assets 同源发布（`AUDIO_BASE_URL` 保持占位地址即可播放）；Android 使用本地随包资源或填入远程地址加载。

> **Android 最低系统要求：Android 13（API 33）**。Miuix 液态玻璃与连续圆角依赖 API 33 引入的 `RuntimeShader`，Android 12 及更低版本无法运行 Android 版。

## 功能

- 首页：娜娜、开心姐、三梦三位主播入口，以及对应平台主页与直播间链接。
- 曲库：娜娜「失去 / 恢复 / 更多（AI、吟唱、王者、贝塔）」、开心姐与三梦曲库，支持字母索引与分类浏览。
- 搜索：默认按名称子串匹配，可在设置中开启拼音全拼、首字母与跳字模糊匹配。
- 播放：共享播放器支持播放、暂停、恢复、进度拖动与自然播完回调；Android 接入前台服务与音频焦点，Web 使用 HTMLAudio；Web 内置音频从站点同源静态资源加载，Android 从随包资源或远程地址加载。
- 导入：支持从本地导入音频并管理已导入条目。
- 设置与主题：Material You（Monet）取色、深浅色与跟随系统、连续圆角、液态玻璃、渐进式模糊、悬浮底栏与悬浮播放条等开关；旧存储键保持兼容。
- 关于与致谢：关于页展示版本、源码仓库与项目链接、开源许可与版权提示；致谢页列出第三方组件；开源许可证页可离线查看 Apache-2.0、MIT、BSD-3-Clause、SIL OFL 1.1 全文与所有运行时组件。

## 技术栈

| 项目 | 当前版本 |
| --- | --- |
| 构建工具 | Kotlin Toolchain / Amper 0.15.0 |
| Kotlin | 2.5.0 |
| Compose Multiplatform | 1.13.0 |
| 共享界面与组件库 | Miuix 0.9.5-rc07（Android 与 Web 共用） |
| 取色算法 | Material Color Utilities 6.1.0（MaterialKolor 封装） |
| Android 版本 | minSdk 33（Android 13，`RuntimeShader` 限制），compile / target 37 |
| 包名 | `com.tutupai.newnana` |

第三方库版本统一维护在 [libs.versions.toml](<libs.versions.toml>)；Kotlin、Compose 与 Android SDK 版本统一在 [common.module-template.yaml](<common.module-template.yaml>) 维护，各模块的 `module.yaml` 通过 `apply` 复用。

## 目录结构

```text
androidApp/                  Android 应用入口
webApp/                      Web（Wasm）入口与静态资源
shared/src/                  共享业务、Miuix 页面、路由、播放器抽象
shared/src@android/          Android 平台实现：MediaPlayer、前台服务、导入
shared/src@wasmJs/           Web 平台实现：HTMLAudio、浏览器存储与导入
shared/test@android/         Robolectric + Compose UI 测试
docs/                        架构、设计与部署文档
tools/                       开发与维护脚本（说明见 tools/README.md）
licenses/                    第三方许可全文
../NewNana-audio/            仓库外的音频素材目录（默认路径，不随 Git 分发）
```

核心入口：[MainScreen.kt](<shared/src/MainScreen.kt>) 持有顶层壳状态、根 Backdrop 与底部几何，[MainRouteHost.kt](<shared/src/navigation/MainRouteHost.kt>) 负责 `NavDisplay` 路由与 Pager 页面分发，[ShellGlassNavigationHost.kt](<shared/src/navigation/ShellGlassNavigationHost.kt>) 负责壳层玻璃侧栏/底栏挂载；[AppTheme.kt](<shared/src/theme/AppTheme.kt>) 将主题设置映射到 Miuix；[TrackList.kt](<shared/src/ui/components/TrackList.kt>) 与 [SearchDock.kt](<shared/src/ui/components/SearchDock.kt>) 提供共享曲目列表与搜索停靠栏。

## 本地构建

需要 JDK 25 与 Android SDK（API 37）。Windows 使用 `kotlin.bat`，macOS / Linux 使用 `./kotlin`。Git 仓库不包含音频：要让内置曲目可播放，Web 部署时由工作流从 GitHub Release `audio-v1` 附件 `newnana-audio.zip` 取回音频并随 Worker Static Assets 发布；本地构建/调试可把外部音频目录复制到随包资源目录（`shared/composeResources/files/audio/`，已被 gitignore），或按 [docs/ASSETS.md](<docs/ASSETS.md>) 在 `shared/src/player/AudioEndpoint.kt` 配置远程 `AUDIO_BASE_URL`。增删音频后运行 `python tools/gen_catalog.py` 更新 `shared/src/data/AudioCatalog.kt`，并更新 `audio-v1` Release 附件。

```powershell
# Android Debug
.\kotlin.bat build -m androidApp -p android

# Android Release（未签名）
.\kotlin.bat build -m androidApp -v release

# Web Release
.\kotlin.bat build -m webApp -v release

# 共享代码测试（含 Robolectric + Compose UI 测试，无需模拟器）
.\kotlin.bat test -m shared

# 一键验证（仓库卫生 → shared 测试 → Web Release 构建/finalize → 浏览器烟雾 → Android Debug）
python tools\verify_all.py
# 可跳过单个阶段，例如只跑测试和 Web 烟雾：
python tools\verify_all.py --skip android

# Android Release 发布打包（补充许可文件并 zipalign）
python tools\package_release.py

# 本地运行 Web 版本
.\kotlin.bat run -m webApp --port=8080 --no-open-browser
```

测试分三层：`shared/test` / `shared/test@android` 的 JVM 单测与 Robolectric Compose UI 测试（官方 `androidx.compose.ui.test.junit4.v2.createComposeRule`，无需模拟器）；`tools/verify_all.py` 串起仓库卫生检查、构建、后处理、浏览器烟雾与 Android 编译并在失败时立即停止；`tools/web_smoke_test.py` 用真实 Chromium/WebKit 验证最终静态产物，包括字体延迟与加载失败重试两种启动页状态（Kotlin Toolchain 0.15 暂不支持 wasmJs 测试目标）。`tools/test_finalize_web_dist.py` 为 Web 后处理脚本提供 Python 回归单测（改写依赖后哈希、字体样式表与 WASM preload 去重），由 `lint.yml` 运行。

`tools/check_hygiene.py` 单独校验仓库卫生：必填的隐藏配置文件与 `.github/workflows/`、禁止入库的本地隐藏目录与密钥文件、`.gitignore` 覆盖、工作流权限与写法、许可文件与 Web 字体来源说明的一致性、音频不随仓库分发且曲目清单有效，以及 Kotlin 未使用 import；它同时是 `verify_all.py` 的第一个阶段和 `lint.yml` 的独立 job。

Web Release 产物位于 `build/tasks/_webApp_buildWasmJsAppWasmJsRelease/`；发布或本地验证静态产物前运行：

```powershell
python tools\finalize_web_dist.py
```

该脚本会做资源指纹化（`assets/*.<hash>.*`）、WASM/模块预加载、`_headers` 缓存策略、PWA manifest 与带版本号的 Service Worker。详细说明、部署步骤与发布注意事项见 [docs/DEPLOYMENT.md](<docs/DEPLOYMENT.md>)。

## Web 部署

仓库提供 GitHub Actions 工作流：`test.yml` 运行共享测试；`lint.yml` 跑仓库卫生检查、Python 工具单测与 ktlint 代码格式检查；`ci.yml` 在 `pull_request` 或手动触发时复用 `build-web.yml` 构建 Web Release 并执行完整 dist 校验（含 `Locate wasm dist`），同时运行 `androidApp` Debug 编译检查；`build-web.yml` 统一负责下载 `audio-v1` 音频包、安装 JDK 25、缓存 Kotlin Toolchain、构建 Web Release、运行 `tools/finalize_web_dist.py` 与产物断言并上传构建产物。`deploy-pages.yml` 在推送 `main` 或手动触发时复用 `build-web.yml` 生成的构建产物并发布到 GitHub Pages（备用在线地址 <https://ack12123.github.io/NewNana/>，不需要额外密钥）；`deploy-web.yml` 在推送 `main` 或手动触发时复用 `build-web.yml` 生成的同一类构建产物，跑 Chromium + WebKit 浏览器烟雾测试后通过 `wrangler deploy` 部署到 Cloudflare Workers（需在仓库 Secrets 配置 `CLOUDFLARE_API_TOKEN` 与 `CLOUDFLARE_ACCOUNT_ID`，Worker 脚本 `worker/index.js` 提供 `/font-fallback` 字体回退代理，静态资源与内置音频由 Workers Static Assets 托管）。主站 <https://na.labr.cc.cd/> 已绑定 Worker `newnana-web` 的自定义域名（`*.workers.dev` 已关闭）。GitHub Pages 没有 `/font-fallback/` 代理，Web 端在该域名下直接使用随包的 Noto Sans SC 子集作为应用字体，避开 iOS Safari 上 MiSans 远程分片加载不全导致的缺字。构建产物校验会检查字体文件（Noto 子集上限 1100 KiB）、哈希资产、`_headers`/`sw.js`、单文件大小、许可文件，并校验内置音频文件数与曲目清单一致。Web 端要求 Chrome / Edge 119+ 或 Safari / iOS Safari 18.2+（Kotlin/Wasm 需要 WasmGC）。

内置音频不提交到 Git 仓库：Web 版本从 GitHub Release `audio-v1` 的音频包取回并随 Worker Static Assets 同源发布（`AUDIO_BASE_URL` 保持占位地址即可），更新与打包步骤见 [docs/ASSETS.md](<docs/ASSETS.md>)，曲目清单见 `shared/src/data/AudioCatalog.kt`；Android 发布 APK 默认不打包音频，需要时可将 `AUDIO_BASE_URL` 配为远程地址。若只需本地缩小体积，可使用 [tools/slim_audio.py](<tools/slim_audio.py>) 转码（先运行不带参数的扫描预览），再更新 `audio-v1` Release 附件。

## 开源许可

- 项目自有代码采用 [Apache License 2.0](<LICENSE>)，版权与归属见 [NOTICE](<NOTICE>)。
- 第三方组件、字体与许可说明见 [THIRD_PARTY_NOTICES.md](<THIRD_PARTY_NOTICES.md>)，许可全文在 [licenses/](<licenses/>)。
- 内置音频不随 Git 仓库分发，其版权归原作者及权利人所有，**不适用 Apache-2.0**；Web 部署包会携带从 `audio-v1` Release 附件取回的音频，自行托管或随安装包/站点分发音频前请先确认相应权利。

## 文档

- [架构说明](<docs/ARCHITECTURE.md>)
- [设计系统与兼容性](<docs/DESIGN.md>)
- [构建与部署](<docs/DEPLOYMENT.md>)
- [音频素材管理](<docs/ASSETS.md>)
- [合规与隐私](<docs/COMPLIANCE.md>)
- [工具脚本说明](<tools/README.md>)
- [第三方声明](<THIRD_PARTY_NOTICES.md>)
