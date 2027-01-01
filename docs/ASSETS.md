# 音频素材管理

内置音频不随代码仓库分发，统一放在仓库外的音频目录（默认相对仓库根目录的 `../NewNana-audio`，也可用 `NEWNANA_AUDIO_DIR` 覆盖），上传到 Cloudflare R2 后由 Android 与 Web 在播放时按逻辑路径远程加载。Android APK 与 Web 静态产物都不包含音频文件。

> **版权提示：** 内置音频（曲目数以 `shared/src/data/AudioCatalog.kt` 以及外部音频目录为准）的版权归原作者及权利人所有，不随仓库分发，也不适用项目的 Apache-2.0 许可，详见 [THIRD_PARTY_NOTICES.md](<../THIRD_PARTY_NOTICES.md>)。R2 公共访问地址或随安装包/站点分发都需先确认相应权利。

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
- 代码中的逻辑路径相对音频根目录（即 R2 桶根目录），例如 `娜娜/恢复了力气和手段/道歉.mp3`。
- `.gitignore` 忽略 `shared/composeResources/files/audio/`，避免音频被误放回仓库。

## 引用与播放

- `shared/src/data/AudioCatalog.kt` 由 `tools/gen_catalog.py` 扫描外部音频目录生成，是曲库的唯一索引；不要手改。
- R2 公共访问基地址配置在 `shared/src/player/AudioEndpoint.kt` 的 `AUDIO_BASE_URL`（HTTPS，结尾不带 `/`）。两端播放时通过 `audioUrl(path)` 拼接地址，并按路径分段做 UTF-8 百分号编码，保留 `/` 分隔符，确保中文、空格等字符在 Android 与 Web 上都能正确请求。
- `AUDIO_BASE_URL` 仍为占位地址时，两端回退到本地随包资源目录 `shared/composeResources/files/audio/`（已被 gitignore，仓库不含该目录），便于离线调试；填入真实地址后自动改走远程加载。
- Android 的 `AndroidAudioEngine` 对内置曲目调用 `MediaPlayer.setDataSource(url)` 流式播放，占位地址下改用 `AssetFileDescriptor` 读取随包资源；导入音频仍直接读取应用私有目录下的本地文件；因此 Manifest 声明了 `INTERNET` 权限，且只允许 HTTPS（`usesCleartextTraffic="false"`）。
- Web 的 `WasmAudioEngine` 把 `audio.src` 设为远程 URL（占位地址下为站点内随包资源路径）；拖动进度条时通过 `fetch` 拉取当前曲目为 Blob 以规避托管方 Range 兼容问题，因此需要 R2 桶允许站点来源跨域读取。

## 配置 Cloudflare R2

1. 创建 R2 桶（例如 `newnana-audio`），对象键保持与音频根目录相同的相对路径，例如 `娜娜/恢复了力气和手段/道歉.mp3`。
2. 开启公共访问：推荐给桶绑定自定义域名；也可以使用 R2 提供的 `https://pub-<hash>.r2.dev` 公共开发地址（仅建议本地测试）。把访问地址填入 `AUDIO_BASE_URL`。
3. 在桶的 CORS 策略中允许 Web 站点读取（Android 原生请求不受 CORS 限制；Web 的 `fetch` 与 Range 播放需要）：

   ```json
   [
     {
       "AllowedOrigins": ["https://newnana-web.abu2835181191-41a.workers.dev", "https://ack12123.github.io"],
       "AllowedMethods": ["GET", "HEAD"],
       "AllowedHeaders": ["Range"],
       "ExposeHeaders": ["Content-Length", "Content-Range", "Accept-Ranges", "ETag"],
       "MaxAgeSeconds": 86400
     }
   ]
   ```

   本地联调时可把 `AllowedOrigins` 暂时设为 `["*"]`，确认可用后再收紧到实际域名。

4. 上传音频（任选其一，推荐 rclone 同步）：

   ```powershell
   # rclone：先在 R2 控制台创建 S3 API 令牌，再配置 r2 远端
   rclone config create r2 s3 provider Cloudflare access_key_id <KEY_ID> secret_access_key <SECRET> endpoint https://<ACCOUNT_ID>.r2.cloudflarestorage.com
   rclone copy "..\NewNana-audio" r2:newnana-audio --transfers 8 --header-upload "Cache-Control: public, max-age=31536000, immutable"
   ```

   或用 wrangler 逐个上传（首次使用先 `npx wrangler login`）：

   ```powershell
   $bucket = "newnana-audio"
   $root = "..\NewNana-audio"
   $mimes = @{ ".mp3" = "audio/mpeg"; ".wav" = "audio/wav"; ".m4a" = "audio/mp4"; ".aac" = "audio/aac"; ".ogg" = "audio/ogg"; ".flac" = "audio/flac" }
   Get-ChildItem $root -Recurse -File | ForEach-Object {
     $key = $_.FullName.Substring($root.Length + 1) -replace '\\', '/'
     $mime = $mimes[$_.Extension.ToLower()]
     npx wrangler r2 object put "$bucket/$key" --file="$($_.FullName)" --content-type="$mime" --cache-control="public, max-age=31536000, immutable" --remote
   }
   ```

   上传后确认对象的 `Content-Type` 为 `audio/mpeg`（其他扩展名对应各自的音频 MIME），中文路径可直接用浏览器访问百分号编码后的地址验证。

## 增删音频

1. 在外部音频目录（默认 `../NewNana-audio`）中增删文件；如放在其他位置，设置环境变量 `NEWNANA_AUDIO_DIR`。
2. 刷新清单并同步上传到 R2：
   ```powershell
   python tools/gen_catalog.py
   ```
3. 重新构建 Android / Web（产物不再包含音频）。

## 体积精简

`tools/slim_audio.py` 可批量转码外部音频目录中的 MP3（默认目录 `../NewNana-audio`，也可用 `--audio-root` 或 `NEWNANA_AUDIO_DIR` 指定）：

```powershell
# 只扫描并预估（默认，不修改文件）
python tools/slim_audio.py

# 应用转码（需要 ffmpeg，含 libmp3lame；会先备份原文件到 zip）
python tools/slim_audio.py --apply --ffmpeg "<ffmpeg.exe 路径>"
```

默认语音类为 44.1 kHz 单声道 32 kbps，含「吟唱 / 贝塔 / AI处理娜娜」的目录按 64 kbps 处理；文件名、路径与目录结构保持不变。压缩后重新上传到 R2 即可。压缩前后的文件体积与汇总以脚本实际输出为准，文档不再记录会随曲库变动的固定数字。
