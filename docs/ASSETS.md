# 音频素材管理

内置音频不提交到 Git 仓库，源文件统一放在仓库外的音频目录（默认相对仓库根目录的 `../NewNana-audio`，也可用 `NEWNANA_AUDIO_DIR` 覆盖）。Web 版构建时从 GitHub Release `audio-v1` 的附件 `newnana-audio.zip` 取回音频，随 Cloudflare Workers Static Assets 同源发布；`AudioCatalog.kt` 仍是曲库的唯一索引。

> **版权提示：** 内置音频（曲目数以 `shared/src/data/AudioCatalog.kt` 以及外部音频目录为准）的版权归原作者及权利人所有，不随 Git 仓库分发，也不适用项目的 Apache-2.0 许可，详见 [THIRD_PARTY_NOTICES.md](<../THIRD_PARTY_NOTICES.md>)。公开托管或随安装包/站点分发前请先确认相应权利。

## 目录与命名

```text
../NewNana-audio/              （仓库外，默认路径；可用 NEWNANA_AUDIO_DIR 覆盖）
├─ 娜娜/
│  ├─ 失去了力气和手段/
│  ├─ 恢复了力气和手段/
│  ├─ AI处理娜娜/
│  ├─ 来自娜娜的吟唱/
│  ├─ 王者全英雄/
│  └─ 贝塔系列音乐/
├─ 开心姐/
└─ 三梦/
```

- 目录即分类：一级为角色/系列，二级为娜娜的子分类（允许空分类占位）。
- 文件名（不含扩展名）即界面显示标题，建议使用可读中文名。
- 支持 `mp3 / wav / flac / aac / m4a / ogg`（大小写不敏感）。
- 代码中的逻辑路径相对音频根目录，例如 `娜娜/恢复了力气和手段/道歉.mp3`。
- `shared/composeResources/files/audio/` 被 `.gitignore` 忽略：本地构建可从 `../NewNana-audio` 复制到这里（Amper 会把它打进 Web/Android 调试产物），Git 仓库不跟踪音频；GitHub Actions 构建 Web 时自动从 `audio-v1` Release 附件解压到该目录。

## 引用与播放

- `shared/src/data/AudioCatalog.kt` 由 `tools/gen_catalog.py` 扫描外部音频目录生成，是曲库的唯一索引；不要手改。
- `shared/src/player/AudioEndpoint.kt` 的 `AUDIO_BASE_URL` 默认保持占位地址：
  - **Web**：按同源路径 `composeResources/com.tutupai.newnana.resources/files/audio/...` 请求 Workers Static Assets 上的音频（`finalize_web_dist.py` 会保留 dist 中的音频，Service Worker 不拦截音频请求，交给浏览器 HTTP 缓存；Workers Static Assets 对 Range 支持不完整，`WasmAudioEngine` 在拖动进度时通过同源 `fetch` 取整包 Blob 后跳转）。
  - **Android**：占位地址下用 `AssetFileDescriptor` 读取随包资源；导入音频始终读取应用私有目录下的本地文件。
- 如果把 `AUDIO_BASE_URL` 填成真实 HTTPS 地址（例如可选的 Cloudflare R2 桶），两端会自动改走远程 `audioUrl(path)` 流式加载；Web 跨域读取需配置对应桶的 CORS。
- Workers Static Assets 免费版每个 Worker 版本最多 20,000 个文件、单文件不超过 25 MiB；当前音频目录远低于这些限制。GitHub Actions 在部署前会校验 dist 中音频文件数量与 `AudioCatalog.kt` 的曲目数一致。

## 更新音频包（GitHub Release `audio-v1`）

1. 在外部音频目录（默认 `../NewNana-audio`）中增删或替换文件；如放在其他位置，设置环境变量 `NEWNANA_AUDIO_DIR`。
2. 重新生成曲库清单：

   ```powershell
   python tools/gen_catalog.py
   ```

3. 本地调试可把音频同步到随包目录（已被 gitignore）：`robocopy "..\NewNana-audio" "shared\composeResources\files\audio" /MIR`（或手动复制）。
4. 重新打包并上传/覆盖 `audio-v1` Release 附件（`newnana-audio.zip` 内为相对音频根目录的路径）：

   ```powershell
   python -c "import pathlib, zipfile; root = pathlib.Path(r'..\NewNana-audio'); z = zipfile.ZipFile(r'newnana-audio.zip', 'w', zipfile.ZIP_DEFLATED); [z.write(p, p.relative_to(root).as_posix()) for p in sorted(root.rglob('*')) if p.is_file()]; z.close()"
   gh release upload audio-v1 newnana-audio.zip --repo ack12123/NewNana --clobber
   ```

5. 推送提交后，`deploy-web.yml` / `deploy-pages.yml` 会在构建前下载该 Release 附件并解压到 `shared/composeResources/files/audio/`，再随 Worker Static Assets 或 GitHub Pages 发布；本地部署则使用本地随包目录，直接 `npx wrangler deploy` 即可。

## 体积精简

`tools/slim_audio.py` 可批量转码外部音频目录中的 MP3（默认目录 `../NewNana-audio`，也可用 `--audio-root` 或 `NEWNANA_AUDIO_DIR` 指定）：

```powershell
# 只扫描并预估（默认，不修改文件）
python tools/slim_audio.py

# 应用转码（需要 ffmpeg，含 libmp3lame；会先备份原文件到 zip）
python tools/slim_audio.py --apply --ffmpeg "<ffmpeg.exe 路径>"
```

默认语音类为 44.1 kHz 单声道 32 kbps，含「吟唱 / 贝塔 / AI处理娜娜」的目录按 64 kbps 处理；文件名、路径与目录结构保持不变。压缩后按上面的步骤更新 `audio-v1` Release 附件并重新部署即可。压缩前后的文件体积与汇总以脚本实际输出为准，文档不再记录会随曲库变动的固定数字。
