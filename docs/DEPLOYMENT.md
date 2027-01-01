# 构建与部署

## 环境要求

- JDK 25（工具链测试参数依赖 JDK 24+ 的 `--enable-native-access`）
- Android SDK：compile / target API 37，min API 33（Android 13，`RuntimeShader` 限制）
- Windows 使用 `kotlin.bat`，macOS / Linux 使用 `./kotlin`

## 本地命令

```powershell
# Android Debug
.\kotlin.bat build -m androidApp -p android

# Android Release（未签名，产物在 build/tasks/_androidApp_buildAndroidRelease/）
.\kotlin.bat build -m androidApp -v release

# Web Release（产物在 build/tasks/_webApp_buildWasmJsAppWasmJsRelease/）
.\kotlin.bat build -m webApp -v release

# 共享测试（Robolectric + Compose UI，无需模拟器）
.\kotlin.bat test -m shared

# 本地运行 Web
.\kotlin.bat run -m webApp --port=8080 --no-open-browser

# 一键验证（仓库卫生 → shared 测试 → Web Release + finalize → 浏览器烟雾 → Android Debug）
python tools\verify_all.py
```

`tools/verify_all.py` 会先运行 `tools/check_hygiene.py`，再自动在空闲回环端口启动 `serve_web.py`，跑完 Playwright 后回收服务进程；任一阶段失败立即停止并输出各阶段耗时。可用 `--skip hygiene|shared|web|android`、`--skip-smoke`、`--browsers`、`--channel`（`auto` 在 Windows 上优先使用已安装的 Edge）控制范围。只重跑现有 dist 的浏览器验证：`python tools/verify_all.py --skip shared --skip web --skip android`。

`shared` 测试使用官方 Android Compose 测试 API（`androidx.compose.ui.test.junit4.v2.createComposeRule`）配合 Robolectric 在本机 JVM 运行。Kotlin Toolchain 不做 AGP 式的资源/清单合并，因此测试宿主信息由 `shared/testResources@android/` 显式提供：`com/android/tools/test_config.properties` 指向 `test-manifest.xml` 与经 aapt2 编译的最小二进制清单 `ui-test-host.apk`。修改 `test-manifest.xml`（例如增改测试 Activity）后运行 `python tools\build_ui_test_host_apk.py` 重新生成 APK；该 APK 只有 767 字节且不进生产包。

Android 安装与日志：

```powershell
adb install -r build\tasks\_androidApp_buildAndroidDebug\gradle-project-debug.apk
adb shell am start -n com.tutupai.newnana/.MainActivity
```

## Web 本地验证

生成静态产物后先做资源指纹化与缓存/Service Worker 后处理，再用本地静态服务器验证：

```powershell
.\kotlin.bat build -m webApp -v release
python tools\finalize_web_dist.py
python tools\serve_web.py build/tasks/_webApp_buildWasmJsAppWasmJsRelease --port 8080
```

`tools/serve_web.py` 提供带单字节 Range 支持的本地静态服务器；`AUDIO_BASE_URL` 为占位地址时内置音频按同源随包资源目录从 dist 读取（Git 仓库不含音频，本地构建从 `shared/composeResources/files/audio/` 复制，CI 构建从 GitHub Release `audio-v1` 附件解压），如改为远程地址则按 [ASSETS.md](<ASSETS.md>) 配置。它同时提供与生产一致的
`/font-fallback/` 同源字体回退代理（转发到 `fonts.gstatic.com/s/`），仅用于生僻字按需回退。
`finalize_web_dist.py` 会把核心 JS/WASM/CSS 移入 `assets/` 并按内容哈希命名、注入预加载、复制
`_headers` / manifest / 图标以及 `LICENSE`、`NOTICE`、`THIRD_PARTY_NOTICES.md`、`licenses/`，并生成带构建版本与预缓存清单的 `sw.js`；重复运行是幂等的。

浏览器烟雾测试（Kotlin Toolchain 0.15 暂不支持 wasmJs 测试目标，因此用 Playwright 直接测最终产物；除正常启动、Web 字体（MiSans 官方子集或 Noto 回退）WOFF2 200 与可访问性中文文本外，还会人为延后字体请求验证启动遮罩持续可见，并拦截全部字体请求验证错误提示、重试按钮与恢复网络后的重新载入）：

```powershell
python -m pip install playwright
python -m playwright install chromium webkit
python tools\serve_web.py --directory build\tasks\_webApp_buildWasmJsAppWasmJsRelease --port 8081
# 另开终端：
python tools\web_smoke_test.py --url http://127.0.0.1:8081/ --browsers chromium,webkit
# 本机不想下载 Playwright 浏览器时可用已安装的 Edge 验证 Chromium：
python tools\web_smoke_test.py --url http://127.0.0.1:8081/ --browsers chromium --channel msedge
```

Web 兼容与缓存约定：

- 浏览器要求：Chrome / Edge 119+，Safari / iOS Safari 18.2+（Kotlin/Wasm 需要 WasmGC）。
- `webApp/src/main.kt` 开启 `enableBrowserWindowInsets = true`，配合 `index.html` 的
  `viewport-fit=cover`，由 Compose 1.13 将浏览器安全区 / 软键盘映射到标准 `WindowInsets`。
- 生僻字回退字体通过 `fontFallbackUrl = "<origin>/font-fallback/"` 走同源代理；
  Cloudflare Workers 由 `worker/index.js` 的 `/font-fallback/*` 路由转发到 `fonts.gstatic.com/s/` 并做边缘/浏览器缓存，
  页面不会直接请求 Google Fonts 域名；静态资源由 `wrangler.toml` 的 `[assets]`（Workers Static Assets）托管。
  GitHub Pages 等没有该代理的静态托管会把 `fontFallbackUrl` 置空，
  并直接用随包的 Noto Sans SC 子集作为应用字体（跳过 MiSans CDN，避免 iOS Safari 上远程分片加载不全导致缺字）。
- `_headers` 对 `/assets/*` 设置一年 `immutable`，`index.html` 与 `sw.js` 保持 `no-cache`，
  `/composeResources/*`（Web 字体与随包音频）缓存 30 天并允许 stale-while-revalidate；Service Worker
  只缓存应用壳与字体，不拦截音频请求。内置音频作为 Workers Static Assets 同源静态文件随站点发布。
- 设置存储以 localStorage 为主、第一方 `newnana_*` 函数性 Cookie（`SameSite=Lax`，HTTPS 下
  `Secure`）为镜像与降级；不使用跟踪 Cookie。

## 发布 Web 到 Cloudflare Workers

`.github/workflows/deploy-web.yml` 在推送 `main` 或 `workflow_dispatch` 手动触发时执行：

1. 调用可复用的 `.github/workflows/build-web.yml`，从 GitHub Release `audio-v1` 下载 `newnana-audio.zip` 并解压到 `shared/composeResources/files/audio/`（Git 仓库不存音频）；
2. 在共享构建 job 中安装 JDK 25，缓存 Kotlin Toolchain 与依赖（`~/.cache/JetBrains/Kotlin`、`~/.m2/repository`）；
3. `./kotlin build -m webApp -v release` 构建静态站点；
4. `python3 tools/finalize_web_dist.py` 做资源指纹化、预加载、缓存头、manifest、Service Worker，并把 `LICENSE` / `NOTICE` / `THIRD_PARTY_NOTICES.md` / `licenses/` 复制进发布目录（保留随包音频）；
5. 在共享构建 job 中执行 `Locate wasm dist`：校验 dist 中的 Wasm、Web 字体（Noto 子集上限 1100 KiB）、哈希资产、`_headers`/`sw.js`、许可文件及单文件大小（≤ 25 MiB），并断言音频文件数量与 `AudioCatalog.kt` 曲目数一致；产物通过 `actions/upload-artifact` 交给部署 job；
6. 部署 job 下载产物，本地起 `serve_web.py`，用 Playwright 对最终 dist 跑 Chromium + WebKit 浏览器烟雾测试；
7. 通过 `wrangler-action` 执行 `wrangler deploy`，把 `wrangler.toml` 里的 Worker 脚本 `worker/index.js`（`/font-fallback/` 字体代理）和 `[assets]` 静态站点（含音频）一起部署为 Worker `newnana-web`。

需要在仓库 Secrets 配置 `CLOUDFLARE_API_TOKEN` 和 `CLOUDFLARE_ACCOUNT_ID`。Worker `newnana-web` 已绑定自定义域名 `na.labr.cc.cd`（`wrangler.toml` 中 `routes` 声明 `custom_domain = true` 并设置 `workers_dev = false`，`*.workers.dev` 已关闭）；配置好 Secrets 后推送 `main` 会自动部署。
本地已登录 `wrangler` 时，也可在仓库根目录直接手动发布 Worker `newnana-web`（主站 <https://na.labr.cc.cd/>，首次部署无需 API Token；本地需已把 `../NewNana-audio` 复制到 `shared/composeResources/files/audio/`）：

```powershell
.\kotlin.bat build -m webApp -v release
python tools\finalize_web_dist.py
npx wrangler@latest deploy
```

本机若经本地代理访问 Cloudflare API 不稳定，运行前可清空 `HTTP_PROXY` / `HTTPS_PROXY` / `ALL_PROXY` 再执行。
`wrangler deploy` 会按 `wrangler.toml` 同时上传 Worker 脚本与静态资源；`run_worker_first = ["/font-fallback/*"]` 只让字体回退路径进入 Worker，其余静态资源由 Workers Static Assets 直接返回，`_headers` 规则同样生效。
Worker 通过自定义域名 <https://na.labr.cc.cd/> 访问（`wrangler.toml` 的 `routes` 绑定自定义域名并关闭 `workers.dev`）；更换域名时同步修改 `wrangler.toml` 与 Cloudflare 区域 DNS。
Workers Static Assets 免费版每版本上限 20,000 个文件、单文件 25 MiB；音频更新、GitHub Release `audio-v1` 附件维护与可选远程地址配置见 [ASSETS.md](<ASSETS.md>)。

**发布前提示：**

- Git 仓库不包含音频：Web 发布的音频来自 GitHub Release `audio-v1` 附件或本地音频目录，并随 Worker Static Assets 同源分发；对外分发站点、音频包或含音频的安装包前，请先确认音频权利。
- 如只需压缩体积，可先运行 `python tools/slim_audio.py` 预览，再用 `--apply --ffmpeg <路径>` 应用（需要 ffmpeg 与 libmp3lame，原文件会先备份为 zip），然后更新 `audio-v1` Release 附件（或本地随包目录）。
- Web 主字体使用 Xiaomi HyperOS / MIUI 官方默认字体 MiSans：按 Miuix 官方示例解析小米官方字体 CSS 并按需加载未修改的 WOFF2 子集（不随包分发、不本地修改或子集化）；官方 CDN 不可用时回退到随包 Noto Sans SC 可变字体子集（WOFF2，SIL OFL 1.1；可用 `python tools/subset_web_font.py --source <NotoSansSC[wght].ttf>` 重新生成，上游来源、哈希与字符覆盖见 `webApp/resources/fonts/PROVENANCE.md`）。Noto 同时用于生僻字 / emoji 按需回退，经同源 `/font-fallback/` 代理加载分片；OFL 许可全文位于 `licenses/OFL-1.1.txt` 并随站点发布。

## Android Release 打包与签名

`kotlin build -m androidApp -v release` 生成的原始 APK 未签名。使用发布脚本补充许可文件并执行 zipalign，也可同时签名：

```powershell
.\kotlin.bat build -m androidApp -v release
python tools\package_release.py
# 可选：同时签名（keystore 不要提交 Git；密码可放在 NEWNANA_KS_PASS / NEWNANA_KEY_PASS 环境变量）
python tools\package_release.py --keystore my.jks --key-alias release
# 单独校验某个 APK 是否已包含全部许可文件
python tools\package_release.py --check deliverables\NewNana-release.apk
```

脚本默认读取 `build/tasks/_androidApp_buildAndroidRelease/gradle-project-release-unsigned.apk`，输出到 `deliverables/NewNana-release-unsigned.apk`（签名后另存为 `deliverables/NewNana-release.apk`）。处理会把 `LICENSE`、`NOTICE`、`THIRD_PARTY_NOTICES.md`、`licenses/` 放入 APK 的 `assets/licenses/`。对外发布的安装包应使用处理后的产物。

## CI

- `.github/workflows/build-web.yml`：可复用工作流（`workflow_call`），供 `deploy-pages.yml`、`deploy-web.yml` 与 `ci.yml` 共用；统一完成音频包下载、JDK 25、Kotlin Toolchain 0.15 缓存、Web Release 构建、finalize、`Locate wasm dist` 断言与产物上传。
- `.github/workflows/test.yml`：推送与 PR 时运行 `./kotlin test -m shared`，配置 JDK 25 与 Android SDK（测试宿主配置与 APK 已随仓库提供，CI 无需额外 aapt2 步骤）；缓存 `~/.cache/JetBrains/Kotlin` 与 `~/.m2/repository`。
- `.github/workflows/lint.yml`：推送与 PR 时先运行 `python3 tools/check_hygiene.py`（隐藏配置与忽略规则、工作流、密钥扫描、许可文件与字体说明、音频不随仓库分发且曲库清单有效、Kotlin 未使用 import 等）及 `python3 -m unittest discover -s tools -p 'test_*.py' -v`，再下载 ktlint 1.8.0（校验 SHA-256）并按 `.editorconfig` 检查 Kotlin 代码格式（排除生成的 `AudioCatalog.kt`、`PinyinData.kt` 与 Robolectric `R.kt` 桩）。音频目录在仓库外，CI 不再重跑 `gen_catalog.py`，本地增删音频后需自行运行并提交 `AudioCatalog.kt`。
- `.github/workflows/ci.yml`：`pull_request` 或手动触发，调用 `build-web.yml` 做 Web 构建与完整产物校验（含 `Locate wasm dist`），并运行 `androidApp` Debug 编译检查；不触发任何部署。
- `.github/workflows/deploy-pages.yml`：推送 `main` 或手动触发时复用 `build-web.yml` 构建并校验产物，再发布到 GitHub Pages（<https://ack12123.github.io/NewNana/>，无需额外密钥）；GitHub Pages 不提供 Worker 的 `/font-fallback/` 字体回退代理，Web 端在该域名下直接使用随包 Noto Sans SC 子集（跳过 MiSans CDN），其余功能一致。
- `.github/workflows/deploy-web.yml`：推送 `main` 或手动触发时复用 `build-web.yml` 构建并校验产物，下载构建产物后跑 Chromium + WebKit 烟雾测试（含字体延迟/失败启动状态）并部署到 Cloudflare Workers。
- 本地发布前推荐直接运行 `python tools/verify_all.py`，等价于手动执行上述仓库卫生检查、shared 测试、Web Release 构建与后处理、浏览器烟雾和 Android Debug 构建；Python 后处理回归单测可单独运行 `python -m unittest discover -s tools -p "test_*.py" -v`。
- 安全与供应链：所有 GitHub Actions 在 workflow 中按 commit SHA 固定（附带 `# vN` 注释，`.github/dependabot.yml` 每周检查 `github-actions` 更新）；漏洞报告与支持范围见 [SECURITY.md](<../SECURITY.md>)。

合规义务、隐私与权限现状、发布前检查清单见 [COMPLIANCE.md](<COMPLIANCE.md>)。

本地验证与线上部署相互独立；本地构建通过不代表线上部署已完成。
