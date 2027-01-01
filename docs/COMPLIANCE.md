# 合规与隐私

本文记录 NewNana 在许可、分发与数据方面的现状和发布前检查项。具体组件清单与许可全文只维护在
[THIRD_PARTY_NOTICES.md](<../THIRD_PARTY_NOTICES.md>) 与 [licenses/](<../licenses/>)（单一事实来源），本文不再重复版本号。

## 自有代码与第三方组件

- 自有源代码以 Apache-2.0 发布（[LICENSE](<../LICENSE>)、[NOTICE](<../NOTICE>)）。
- 第三方组件按 [THIRD_PARTY_NOTICES.md](<../THIRD_PARTY_NOTICES.md>) 所列许可分发：Apache-2.0（Miuix、Compose、Kotlin、AndroidX、Skiko 等）、MIT（MaterialKolor）、BSD-3-Clause（Skia）、SIL OFL 1.1（Web 回退字体 Noto Sans SC）与 MiSans 字体协议（不随包分发）。
- Apache-2.0 再分发时随附许可证与 NOTICE、保留原有归属声明；MIT / BSD-3-Clause 随附版权声明与许可全文；这些文件都放在 `licenses/`。
- Web 主字体采用 Xiaomi HyperOS / MIUI 官方默认字体 MiSans：按 Miuix 官方示例解析小米官方字体 CSS 并按需加载未修改的 WOFF2 子集，不打包、不修改、不本地子集化 MiSans 字体文件，并在 THIRD_PARTY_NOTICES 与关于页注明来源；官方 CDN 不可用时回退到随包 Noto Sans SC 子集。
- 随包回退用 Noto Sans SC 子集与生僻字回退分片均属 OFL 1.1：保留字体内部版权/许可记录、随站点提供 `licenses/OFL-1.1.txt`，修改版不使用保留字体名 `Source`，不单独出售字体；来源、哈希与子集方式见 [PROVENANCE.md](<../webApp/resources/fonts/PROVENANCE.md>)。
- 界面图标来自 Miuix `miuix-icons-symbol`，不包含 Apple 字体、SF Symbols 或其他来源不明素材；应用图标（启动器、启动页、Web favicon/PNG、关于页）统一为蓝底白色双音符。

## 分发产物中的合规文件

- **Web**：`tools/finalize_web_dist.py` 自动把 `LICENSE`、`NOTICE`、`THIRD_PARTY_NOTICES.md` 与整个 `licenses/` 复制进 dist；`.github/workflows/deploy-web.yml` 在部署前校验这些文件、字体文件与哈希资产，并校验内置音频文件数与 `AudioCatalog.kt` 曲目数一致（音频来自 GitHub Release `audio-v1` 附件，随 Workers Static Assets 同源分发）。任何本地生成的 dist 也含上述文件，可直接对外提供。
- **Android**：`tools/package_release.py` 把 `LICENSE`、`NOTICE`、`THIRD_PARTY_NOTICES.md` 与 `licenses/*` 写入 APK 的 `assets/licenses/` 并做 zipalign；对外发布前必须使用处理后的 APK（`--check` 可复核）。
- **应用内**：设置 → 关于页展示应用版本、源码仓库与项目链接、开源许可与版权提示；设置 → 致谢页列出第三方组件（含 MiSans 字体协议与 Noto 回退字体）与项目链接；关于 → 开源许可证页提供 Apache-2.0、MIT、BSD-3-Clause、SIL OFL 1.1 四份完整许可全文的离线查看，以及全部运行时组件、版权归属、MiSans 字体协议标识与音频版权提示。内嵌全文由 `tools/sync_license_texts.py` 从 `licenses/` 生成并由 `check_hygiene.py` 校验一致。

## 音频内容

内置音频不提交到 Git 仓库，源文件保存在仓库外目录（默认 `../NewNana-audio`）；Web 构建从 GitHub Release `audio-v1` 附件取回音频并随 Workers Static Assets 同源发布（`AUDIO_BASE_URL` 保持占位地址即可播放，也可改为远程地址加载）；其相关人物内容与音频版权归原作者及权利人所有，不属于 Apache-2.0 许可范围。公开部署站点或对外分发含音频的安装包前，请事先确认权利人许可，仅标注“非商业”“个人使用”不能替代授权。`docs/ASSETS.md` 记录了曲库维护、`audio-v1` 音频包更新与版权提示。

## 隐私与权限（Android）

- Manifest 声明后台播放与网络播放权限：`INTERNET`、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_MEDIA_PLAYBACK`、`POST_NOTIFICATIONS`；没有存储、位置、通讯录等权限。
- 内置音频在占位地址下用 `AssetFileDescriptor` 读取随包资源；如配置真实 `AUDIO_BASE_URL`，播放时通过 HTTPS 从该地址流式加载（不落盘缓存），应用只向该音频域名发起读取请求，不上传任何用户数据。
- 音频导入使用系统文件选择器（SAF，`OpenMultipleDocuments`），读取用户主动选择的音频并在应用私有目录 `filesDir/imported_audio/` 保存副本与索引 `index.json`，播放时直接读取本地文件。
- 设置保存在应用私有的 SharedPreferences（`newnana_settings`）。`android:allowBackup="false"`，本地设置与导入记录不进入系统云备份；卸载应用即清除上述数据。
- 导出组件只有启动器 `MainActivity`；`PlaybackService` 为 `exported="false"` 的前台服务；Compose 预览 Activity 在 Manifest 中显式移除。
- 无第三方统计、广告、崩溃上报或推送 SDK，应用日志只写本地 logcat。

## 隐私与安全（Web）

- 纯静态站点，无账号、无服务端业务接口、无分析或跟踪脚本；唯一的外部资源是 MiSans 官方字体 CSS 与按需 WOFF2 子集（来自小米官方 CDN，详见 [THIRD_PARTY_NOTICES.md](<../THIRD_PARTY_NOTICES.md>)），其余脚本、字体、内置音频与资源均随站点同源提供；不收集或上传用户音频（Web 导入只保存在当前页面内存，刷新即失）。内置音频从站点同源静态资源路径读取，不请求第三方音频域名；只有把 `AUDIO_BASE_URL` 改成远程地址时才会跨域请求对应地址。
- 设置以 `localStorage` 为主、第一方 `newnana_*` 功能性 Cookie 为镜像与降级（`SameSite=Lax`，HTTPS 下 `Secure`），仅用于记住主题等偏好，不使用跟踪 Cookie。
- Service Worker 只在 HTTPS 下注册，仅缓存应用壳与 Web 字体，不缓存音频（音频请求交给浏览器 HTTP 缓存）；`/font-fallback/` 是 Cloudflare Worker（`worker/index.js`）路由，只接受由字母数字与 `/_-.` 组成、以 `.woff2` 结尾且不含 `..` 或 `//` 的相对路径，在服务端向 `fonts.gstatic.com` 请求 Noto 回退字体，浏览器不直接访问 Google 域名。
- `_headers` 统一设置 `X-Content-Type-Options: nosniff`、`Referrer-Policy: strict-origin-when-cross-origin`、`Permissions-Policy`（禁用摄像头/麦克风/定位/支付/USB）、`Strict-Transport-Security` 与 `X-Frame-Options: DENY`。暂未启用 CSP：启动页含内联脚本且 Wasm 运行需要 `wasm-unsafe-eval`，启用前需在 Chromium/WebKit 烟雾与真机上完整验证。

## 发布前检查清单

1. `python tools/verify_all.py`（含仓库卫生检查、测试、Web 构建/finalize/烟雾、Android Debug 构建）全部通过。
2. `python tools/check_hygiene.py` 通过：隐藏配置与忽略规则、工作流权限、密钥扫描、许可文件与字体说明、音频不随仓库分发且曲库清单有效。
3. 新增或升级依赖后同步更新 `THIRD_PARTY_NOTICES.md`，把新的许可全文放进 `licenses/`。
4. Android 对外包使用 `python tools/package_release.py` 处理并 `--check`；Web 对外目录由 `finalize_web_dist.py` 生成，确认包含 `LICENSE`、`NOTICE`、`licenses/`。
5. 公开部署站点前，确认音频相关权利并重新评估本文件中的隐私说明（Git 仓库本身不含音频，Web 部署包会携带从 `audio-v1` Release 附件取回的音频，并随 Workers Static Assets 同源提供）。
