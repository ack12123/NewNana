# 工具脚本说明

`tools/` 下的脚本分为日常维护 / 发布脚本与历史诊断脚本。除特别说明外，均在项目根目录运行。

## 维护与发布

| 脚本 | 用途 |
| --- | --- |
| `gen_catalog.py` | 扫描仓库外的音频目录（默认 `../NewNana-audio`，可用 `NEWNANA_AUDIO_DIR` 覆盖）重新生成 `shared/src/data/AudioCatalog.kt`；增删或重命名音频后必须运行，并同步更新 GitHub Release `audio-v1` 的 `newnana-audio.zip` 附件（见 `docs/ASSETS.md`）。 |
| `gen_pinyin_table.py` | 生成 `shared/src/data/PinyinData.kt` 拼音静态表。 |
| `generate-robolectric-r-stubs.py` | 为 Robolectric 生成测试专用 `shared/test@android/androidx/**/R.kt` 桩类；依赖集合变化后重跑。 |
| `build_ui_test_host_apk.py` | 从 `shared/testResources@android/test-manifest.xml` 用 aapt2 重新生成 Robolectric 测试宿主 `ui-test-host.apk`；仅修改测试清单后需要运行。 |
| `check_hygiene.py` | 仓库卫生门禁：必填的隐藏配置与工作流是否入库、本机隐藏目录是否被忽略、工作流权限与依赖版本固定、密钥/TODO 扫描、许可文件与 Web 字体来源说明、音频不随仓库分发且曲库清单有效、文档不得写死音频数量、Python 语法与 Kotlin 未使用 import；另校验测试文件命名/布局、必备工具脚本、冒烟基线 JSON 有效性，并分类未跟踪生成物与源码残留（`--strict-untracked` 时未跟踪源码也判失败）。 |
| `verify_all.py` | 一键验证流程：仓库卫生 → shared 分层单测与 Robolectric 组件测试 → Web Release 构建与 finalize → 自动起停本地服务跑浏览器冒烟 / 交互回归 → Android Debug 构建；支持 `--skip`、`--skip-smoke`、`--skip-interactions`、`--record-web-baseline` 等阶段与基线开关，失败即停并统计耗时。 |
| `finalize_web_dist.py` | Web Release 后处理：资源指纹、预加载、`_headers`、manifest、Service Worker 版本号，并把 `LICENSE` / `NOTICE` / `THIRD_PARTY_NOTICES.md` / `licenses/` 复制进 dist；保留随包音频供 Workers Static Assets 同源提供。 |
| `test_finalize_web_dist.py` | `finalize_web_dist.py` 的 Python 回归单测（JS 依赖改写后再计算哈希、不重复生成字体样式表或 WASM preload）；运行：`python -m unittest discover -s tools -p "test_*.py" -v`。 |
| `package_release.py` | Android Release 发布打包：补充许可文件、zipalign 与可选签名。 |
| `sync_license_texts.py` | 把 `licenses/*.txt` 的四份许可全文同步为 `shared/src/feature/settings/license/` 下的 Kotlin 常量，供应用内离线查看；修改许可文件后必须运行，`check_hygiene.py` 会校验一致性。 |
| `subset_web_font.py` | 按实际渲染字符子集化 Noto Sans SC（SIL OFL 1.1）并生成 Web 内嵌 WOFF2 字体；需 `fonttools` 和 `brotli`。 |
| `slim_audio.py` | 扫描/批量转码外部音频目录（默认 `../NewNana-audio`）中的 MP3 以压缩体积；默认只预览，`--apply` 前会先备份；转码后需重新打包并上传到 GitHub Release `audio-v1`。 |
| `serve_web.py` | 本地静态服务 Web 构建产物，便于浏览器验证；同时提供与生产一致的 `/font-fallback/` 同源字体回退代理。 |
| `web_smoke_test.py` | 用 Playwright 对最终静态产物做 Chromium / WebKit 启动烟雾测试，校验 WOFF2 加载、中文语义文本与无控制台错误，并覆盖字体延迟时启动页保持可见、字体失败显示错误与重试恢复；交互回归 首页 → 设置 → 娜娜音频库，逐态断言语义文案、留存流程截图，并与 `tools/smoke-baselines/` 语义标签基线对比（`--record-baseline` 重录）；需 `playwright` 及对应浏览器。 |
| `repair_dependencies.py` | 校验并修复本机 Amper 依赖缓存中因下载截断损坏的制品，不修改项目源码。 |

## 历史诊断与复现脚本（`tools/archive/`）

以下脚本用于定位特定性能、滚动或 ART trace 问题，统一归档在 `tools/archive/` 下作排查参考，不被构建、测试或 CI 调用：

- `archive/measure_perf.py`、`archive/measure_click.py`：真机帧率 / 点击复现测量（需要 adb 连接设备）。
- `archive/run-and-log.ps1`：通过 adb 启动应用并抓取日志。
- `archive/parse_art_trace.py`、`archive/parse_art_trace_segments.py`、`archive/count_art_trace.py`、`archive/stacks_art_trace.py`、`archive/find_animation.py`：ART V1 trace 的解析、热点统计与调用栈定位脚本。