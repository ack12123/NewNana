# 构建与部署

## 环境准备

- JDK 25（测试参数依赖 JDK 24+ 的 `--enable-native-access`）
- Android SDK：compile / target API 37，min API 33（Android 13，`RuntimeShader` 限制）
- Windows 用 `kotlin.bat`，macOS / Linux 用 `./kotlin`

## 常用本地命令

```powershell
# Android Debug
.\kotlin.bat build -m androidApp -p android

# Android Release（未签名，输出在 build/tasks/_androidApp_buildAndroidRelease/）
.\kotlin.bat build -m androidApp -v release

# Web Release（输出在 build/tasks/_webApp_buildWasmJsAppWasmJsRelease/）
.\kotlin.bat build -m webApp -v release

# 共享测试（JVM / Robolectric + Compose UI，无需模拟器）
.\kotlin.bat test -m shared

# 本地开发预览 Web 版
.\kotlin.bat run -m webApp --port=8080 --no-open-browser

# 一键验证（卫生检查 → shared 测试 → Web 构建与后处理 → 浏览器烟雾 → Android Debug）
python tools\verify_all.py
```

`tools/verify_all.py` 会在任何阶段失败时立即停下并汇总耗时；也可以用 `--skip hygiene|shared|web|android`、`--skip-smoke`、`--browsers` 或 `--channel` 缩小范围（Windows 上 `auto` 会优先找已安装的 Edge）。只重跑现有产物的浏览器验证时，运行 `python tools/verify_all.py --skip shared --skip web --skip android`。

因为 Kotlin Toolchain 不做 AGP 那套资源/清单合并，Robolectric 测试宿主信息由 `shared/testResources@android/` 显式提供：`com/android/tools/test_config.properties` 指向 `test-manifest.xml` 和最小二进制清单 `ui-test-host.apk`（仅 767 字节，不进生产包）。只有修改过 `test-manifest.xml` 时才需要重跑 `python tools\build_ui_test_host_apk.py`。

Android 安装与启动：

```powershell
adb install -r build\tasks\_androidApp_buildAndroidDebug\gradle-project-debug.apk
adb shell am start -n com.tutupai.newnana/.MainActivity
```

## Web 本地验证与后处理

构建出静态产物后，先运行收尾脚本，再用内置静态服务器检查：

```powershell
.\kotlin.bat build -m webApp -v release
python tools\finalize_web_dist.py
python tools\serve_web.py build/tasks/_webApp_buildWasmJsAppWasmJsRelease --port 8080
```

`finalize_web_dist.py` 是幂等的：它会剥离 Wasm 中的 `name` 调试段、把核心 JS / WASM / CSS 放进 `assets/` 并按重写依赖后的最终内容做哈希、注入模块预加载、复制 `_headers` / manifest / 图标以及许可文件，并渲染带构建版本与预缓存清单的 `sw.js`。

`tools/serve_web.py` 支持单字节 Range 请求，也模拟了生产环境的 `/font-fallback/` 字体回退代理（转发到 `fonts.gstatic.com/s/`）。当 `AUDIO_BASE_URL` 保持占位地址时，内置音频直接从 dist 的同源资源目录读取。

因为 Kotlin Toolchain 0.15 暂时不支持 `wasmJs` 测试目标，Web 端直接用 Playwright 测最终静态产物：除了正常启动、字体加载和中文语义文案外，还会人为延迟和拦截字体请求，确认启动遮罩、错误提示和重试按钮都工作正常。

```powershell
python -m pip install playwright
python -m playwright install chromium webkit
python tools\serve_web.py --directory build\tasks\_webApp_buildWasmJsAppWasmJsRelease --port 8081
# 另开一个终端：
python tools\web_smoke_test.py --url http://127.0.0.1:8081/ --browsers chromium,webkit
# 本机已有 Edge 时可以直接跳过 Chromium 下载：
python tools\web_smoke_test.py --url http://127.0.0.1:8081/ --browsers chromium --channel msedge
```

### Web 缓存与兼容说明

- **浏览器门槛**：Chrome / Edge 119+、Safari / iOS Safari 18.2+（Kotlin/Wasm 需要 WasmGC）。
- **安全区与软键盘**：`webApp/src/main.kt` 开启了 `enableBrowserWindowInsets = true`，配合 `viewport-fit=cover` 映射标准 `WindowInsets`。
- **字体回退**：Cloudflare Workers 通过 `worker/index.js` 的 `/font-fallback/*` 同源代理 `fonts.gstatic.com/s/` 并做边缘缓存；GitHub Pages 没有这层代理，会自动置空 `fontFallbackUrl` 并直接切到随包的 Noto Sans SC 子集。非 `*.github.io` 域名才会在运行期动态建立 MiSans CDN 的 `preconnect`，并延后预热常用 emoji 分片。
- **HTTP 与 SW 缓存**：`_headers` 对 `/assets/*` 设一年 `immutable`，对 `index.html`、`sw.js`、`manifest.webmanifest` 设 `no-cache`，对 `/composeResources/*` 设 30 天缓存加 `stale-while-revalidate`。`sw.js` 在安装期限制并发为 2 并复用 HTTP 缓存，导航请求在已有缓存时 4 秒超时自动回退；随包字体已纳入 `BUILD_ID` 摘要，因此走 `cacheFirst` 减少后台重复校验，音频请求仍交给浏览器 HTTP 缓存。
- **设置存储**：优先使用 `localStorage`，只在 `localStorage` 不可用或写入失败时退回第一方 `newnana_*` 功能性 Cookie（`SameSite=Lax`，HTTPS 下 `Secure`），不往正常请求头里塞多余 Cookie。

## 发布 Web 到 Cloudflare Workers

推送 `main` 或手动触发 `.github/workflows/deploy-web.yml` 时，会自动完成以下步骤：

1. 调用可复用工作流 `.github/workflows/build-web.yml`，从 GitHub Release `audio-v1` 下载 `newnana-audio.zip` 并解压到 `shared/composeResources/files/audio/`；
2. 安装 JDK 25，复用缓存构建 Web Release；
3. 运行 `python3 tools/finalize_web_dist.py` 完成哈希、预加载、缓存头、SW 与许可文件打包；
4. 在 `Locate wasm dist` 步骤检查 Wasm、Noto 子集（上限 1100 KiB）、哈希资产、`_headers`/`sw.js`、许可文件、单文件大小（≤ 25 MiB），并核对音频文件数量是否与 `AudioCatalog.kt` 一致；
5. 下载构建产物，在 `serve_web.py` 上跑完 Chromium + WebKit 烟雾测试；
6. 调用 `wrangler deploy`，把 `worker/index.js` 和 `[assets]` 静态资源一起发布到 Worker `newnana-web`。

CI 需要在仓库 Secrets 配置 `CLOUDFLARE_API_TOKEN` 与 `CLOUDFLARE_ACCOUNT_ID`。主站绑定了自定义域名 `na.labr.cc.cd` 并关闭了 `*.workers.dev`，其中 `run_worker_first = ["/font-fallback/*"]` 只把字体回退流量交给 Worker，其余静态文件与音频直出。

如果本机已登录 `wrangler` 且本地已经同步好 `shared/composeResources/files/audio/`，也可以直接手动发布：

```powershell
.\kotlin.bat build -m webApp -v release
python tools\finalize_web_dist.py
npx wrangler@latest deploy
```

若本机代理影响 Cloudflare API 连接，执行前清空 `HTTP_PROXY` / `HTTPS_PROXY` / `ALL_PROXY` 即可。Workers Static Assets 免费版单版本最多 20,000 个文件、单文件不超过 25 MiB；音频维护细节见 [ASSETS.md](<ASSETS.md>)。

### 发布前顺手确认

- Git 仓库本身不带音频，发布包会携带从 `audio-v1` 或本地目录取回的音频，对外分发前请先确认相关权利。
- 想压小音频体积时，先跑 `python tools/slim_audio.py` 预览，再带 `--apply --ffmpeg <路径>` 转码（会自动备份原文件），转完记得同步更新 `audio-v1` 附件。
- Web 主字体走小米官方 MiSans CSS 按需加载，不本地修改或随包分发；回退字体 Noto Sans SC 可用 `python tools/subset_web_font.py --source <NotoSansSC[wght].ttf>` 重建，来源与哈希记录在 `webApp/resources/fonts/PROVENANCE.md`。

## Android Release 打包与签名

`kotlin build -m androidApp -v release` 产出的原始 APK 未签名。对外发布前用脚本补齐许可文件并做 zipalign（可选签名）：

```powershell
.\kotlin.bat build -m androidApp -v release
python tools\package_release.py
# 可选：签名（keystore 别提交进 Git；密码可通过 NEWNANA_KS_PASS / NEWNANA_KEY_PASS 传入）
python tools\package_release.py --keystore my.jks --key-alias release
# 单独检查 APK 里的许可文件是否齐全
python tools\package_release.py --check deliverables\NewNana-release.apk
```

脚本默认读取 `build/tasks/_androidApp_buildAndroidRelease/gradle-project-release-unsigned.apk`，输出到 `deliverables/NewNana-release-unsigned.apk`（签名后为 `deliverables/NewNana-release.apk`），并把 `LICENSE`、`NOTICE`、`THIRD_PARTY_NOTICES.md`、`licenses/` 打入 `assets/licenses/`。

## CI 工作流一览

- `build-web.yml`：可复用工作流，统一负责下载音频包、构建 Web Release、收尾校验与上传产物。
- `test.yml`：在推送和 PR 上跑 `./kotlin test -m shared`。
- `lint.yml`：跑 `check_hygiene.py`、`test_*.py` 单测，以及按 commit SHA / SHA-256 校验过的 ktlint 1.8.0。
- `ci.yml`：PR 或手动触发时做 Web 构建校验和 `androidApp` Debug 编译检查，不做部署。
- `deploy-pages.yml`：推送 `main` 后把共享产物发布到 GitHub Pages（<https://ack12123.github.io/NewNana/>）。
- `deploy-web.yml`：推送 `main` 后跑完浏览器烟雾测试并部署到 Cloudflare Workers。

所有 Actions 都按 commit SHA 固定，并由 `.github/dependabot.yml` 每周检查更新；安全报告方式见 [SECURITY.md](<../SECURITY.md>)，合规检查项见 [COMPLIANCE.md](<COMPLIANCE.md>)。本地构建通过只代表代码能编过，不代表线上已经部署更新。
