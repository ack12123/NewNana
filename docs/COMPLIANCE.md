# 合规与隐私

这里整理了 NewNana 在开源许可、分发产物和用户隐私方面的实际情况，以及发布前需要留意的事情。具体的依赖版本和许可全文统一维护在 [THIRD_PARTY_NOTICES.md](<../THIRD_PARTY_NOTICES.md>) 和 [licenses/](<../licenses/>)，这里不重复列两遍。

## 代码与第三方许可

- NewNana 自有代码使用 Apache-2.0（[LICENSE](<../LICENSE>)、[NOTICE](<../NOTICE>)）。
- 第三方组件按各自许可分发：Apache-2.0（Miuix、Compose、Kotlin、AndroidX、Skiko 等）、MIT（MaterialKolor）、BSD-3-Clause（Skia）、SIL OFL 1.1（Noto Sans SC 回退字体），以及不随包分发的 MiSans 字体协议。
- Web 主字体直接按需引用小米官方 CSS 上的 MiSans 子集，不在仓库里保存、也不对字体文件做任何修改或子集化；官方 CDN 不可用时才回退到随包的 Noto Sans SC 子集。
- 随包 Noto Sans SC 子集和按需回退分片属于 OFL 1.1：保留了字体内部版权记录、附带 `licenses/OFL-1.1.txt`，且未使用保留字体名 `Source`；来源与生成参数见 [PROVENANCE.md](<../webApp/resources/fonts/PROVENANCE.md>)。
- 图标来自 Miuix `miuix-icons-symbol`，不含 Apple 字体、SF Symbols 或来源不明素材；应用图标统一为蓝底白色双音符。

## 分发产物中的声明文件

- **Web**：`tools/finalize_web_dist.py` 会把 `LICENSE`、`NOTICE`、`THIRD_PARTY_NOTICES.md` 和整个 `licenses/` 复制到 dist，部署工作流也会在上线前逐项核对，同时确认音频文件数和 `AudioCatalog.kt` 一致。
- **Android**：`tools/package_release.py` 把上述许可文件放进 APK 的 `assets/licenses/` 并执行 zipalign，对外发布应使用脚本处理后的安装包（可用 `--check` 复查）。
- **应用内**：关于页展示版本、仓库地址和版权提示；致谢页列出第三方项目；开源许可证页内置四份许可全文，支持离线查看。内嵌文本由 `tools/sync_license_texts.py` 从 `licenses/` 同步生成，卫生检查会自动核对一致性。

## 音频版权

内置音频不提交进 Git 仓库，源文件放在仓库外目录（默认 `../NewNana-audio`）；Web 构建从 Release `audio-v1` 附件取回并随 Workers Static Assets 同源发布。音频与相关人物内容的版权归原作者及权利人所有，不属于 Apache-2.0 范围。公开部署或对外分发前请先确认权利人许可——光写“非商业”或“个人使用”并不能替代授权。

## 隐私与权限

### Android

- Manifest 只申请后台和网络播放所需权限：`INTERNET`、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_MEDIA_PLAYBACK`、`POST_NOTIFICATIONS`，不碰存储、位置、通讯录等无关权限。
- 内置音频默认读随包资源；只有填了真实 `AUDIO_BASE_URL` 时才会走 HTTPS 流式拉取（不落盘缓存，不上传任何用户数据）。
- 本地导入通过系统文件选择器（SAF）完成，副本和索引 `index.json` 放在应用私有目录 `filesDir/imported_audio/` 下。
- 设置保存在私有 SharedPreferences（`newnana_settings`），且 `android:allowBackup="false"`，不会随云备份离开设备，卸载即清空。
- 导出组件只有 `MainActivity`；`PlaybackService` 为 `exported="false"`；Compose 预览 Activity 在清单中已显式移除。
- 没有统计、广告、崩溃上报或推送 SDK，日志只写入本地 logcat。

### Web

- 纯静态站点，没有账号、业务后端或跟踪脚本。唯一的外部字体请求是小米官方 CDN 上的 MiSans（仅在非 `*.github.io` 域名加载），其余资源均同源提供。
- 用户在 Web 端如果使用本地导入功能，目前仅留在页面内存里，刷新即失，不会上传。
- 设置优先保存在 `localStorage`；只有当 `localStorage` 不可用或写入失败时，才会退回第一方 `newnana_*` 功能性 Cookie（`SameSite=Lax`，HTTPS 下 `Secure`），不用于跟踪。
- Service Worker 只在 HTTPS 下注册，只缓存应用壳和随包字体，不缓存音频；`/font-fallback/` 代理只放行合法相对 `.woff2` 路径（禁止 `..`、`//`），在服务端向 `fonts.gstatic.com` 取回分片，浏览器不直接请求 Google 域名。
- `_headers` 配置了 `X-Content-Type-Options: nosniff`、`X-Frame-Options: DENY`、`Referrer-Policy: strict-origin-when-cross-origin`、`Permissions-Policy`（禁用摄像头、麦克风、定位、支付、USB）和 HSTS。目前暂未开启 CSP，因为启动页含内联脚本且 Wasm 需要 `wasm-unsafe-eval`，启用前需先在 Chromium/WebKit 和真机上完整验证。

## 发布前检查

1. 跑通 `python tools/verify_all.py`（卫生检查、测试、Web 构建/烟雾、Android Debug 编译）。
2. 确认 `python tools/check_hygiene.py` 全绿。
3. 如果新增或升级了运行时依赖，记得同步更新 `THIRD_PARTY_NOTICES.md`、`ThirdPartyComponents.kt` 和 `licenses/`。
4. Android 发布包走 `package_release.py` 并 `--check`；Web dist 确认带有 `LICENSE`、`NOTICE` 和 `licenses/`。
5. 公开部署前，再确认一遍音频权利与本页的隐私说明是否与实际部署配置一致。
