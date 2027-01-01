# 音频素材管理

内置音频不放进 Git 仓库，源文件平时放在仓库外的目录（默认 `../NewNana-audio`，也可以用环境变量 `NEWNANA_AUDIO_DIR` 指向别处）。Web 构建时会从 GitHub Release `audio-v1` 的附件 `newnana-audio.zip` 拉回音频，随 Cloudflare Workers Static Assets 同源发布；仓库里只保留由脚本生成的索引 `shared/src/data/AudioCatalog.kt`。

> **版权提醒**：内置音频（曲目数以 `shared/src/data/AudioCatalog.kt` 和外部音频目录为准）版权归原作者及权利人所有，不随 Git 分发，也不适用 Apache-2.0 许可，详见 [THIRD_PARTY_NOTICES.md](<../THIRD_PARTY_NOTICES.md>)。对外托管或分发前请先确认授权。

## 目录结构与命名

```text
../NewNana-audio/              （仓库外，默认位置；可用 NEWNANA_AUDIO_DIR 覆盖）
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

- 目录即分类：一级目录是人物或系列，二级目录是娜娜的子分类（允许空目录占位）。
- 文件名去掉扩展名后就是界面上的标题，起名尽量简洁好认。
- 支持 `mp3 / wav / flac / aac / m4a / ogg`（不区分大小写）。
- 代码里的逻辑路径相对于音频根目录，例如 `娜娜/恢复了力气和手段/道歉.mp3`。
- `shared/composeResources/files/audio/` 已写入 `.gitignore`。本地调试可以把音频复制进来；CI 构建 Web 时会自动把 `audio-v1` Release 附件解压到这个位置。

## 引用与播放方式

- `shared/src/data/AudioCatalog.kt` 由 `tools/gen_catalog.py` 自动生成，平时不要手改。
- `shared/src/player/AudioEndpoint.kt` 的 `AUDIO_BASE_URL` 默认是占位地址：
  - **Web**：走同源路径 `composeResources/com.tutupai.newnana.resources/files/audio/...` 读取 Workers Static Assets。Service Worker 不接管音频请求，交给浏览器 HTTP 缓存；拖动进度时 `WasmAudioEngine` 才按需拉取整包 Blob 兜底，切歌或停止时会中止在途下载。
  - **Android**：占位地址下用 `AssetFileDescriptor` 读随包资源；本机导入的音频始终读应用私有目录。
- 如果你想改成对象存储（比如 Cloudflare R2），只需把 `AUDIO_BASE_URL` 换成真实的 HTTPS 基地址，两端都会自动切过去；Web 端记得给目标桶打开 CORS。
- Workers Static Assets 免费版每个版本上限 20,000 个文件、单文件 25 MiB。部署前 CI 会校验 dist 里的音频文件数和 `AudioCatalog.kt` 是否完全对得上。

## 更新音频包（Release `audio-v1`）

1. 在外部音频目录（默认 `../NewNana-audio`）里增删或替换文件；不在默认位置的话先设好 `NEWNANA_AUDIO_DIR`。
2. 重新生成曲库清单：

   ```powershell
   python tools/gen_catalog.py
   ```

3. 本地调试可顺手同步一份到随包目录：

   ```powershell
   robocopy "..\NewNana-audio" "shared\composeResources\files\audio" /MIR
   ```

4. 重新打包并覆盖上传 `audio-v1` 的附件（压缩包内保存相对音频根目录的路径）：

   ```powershell
   python -c "import pathlib, zipfile; root = pathlib.Path(r'..\NewNana-audio'); z = zipfile.ZipFile(r'newnana-audio.zip', 'w', zipfile.ZIP_DEFLATED); [z.write(p, p.relative_to(root).as_posix()) for p in sorted(root.rglob('*')) if p.is_file()]; z.close()"
   gh release upload audio-v1 newnana-audio.zip --repo ack12123/NewNana --clobber
   ```

5. 提交更新后的 `AudioCatalog.kt` 并推送，`deploy-web.yml` 和 `deploy-pages.yml` 会自动拉取新附件并重新发布；本地手动部署则直接跑 `npx wrangler deploy`。

## 压小音频体积

如果想给站点减重，可以用 `tools/slim_audio.py` 批量转码外部目录里的 MP3（同样支持 `--audio-root` 或 `NEWNANA_AUDIO_DIR`）：

```powershell
# 默认只做扫描预览，不会改动文件
python tools/slim_audio.py

# 确认无误后再真正转码（需要 ffmpeg 与 libmp3lame，执行前会先把原文件打包备份成 zip）
python tools/slim_audio.py --apply --ffmpeg "<ffmpeg.exe 路径>"
```

默认语音按 44.1 kHz 单声道 32 kbps 处理，「吟唱 / 贝塔 / AI处理娜娜」保留 64 kbps；文件名和目录层级不会变。压完之后按上面的步骤重新上传 `audio-v1` 附件即可，体积变化以脚本实际输出为准。
