# 工具脚本说明

`tools/` 里放着日常维护、发布和验证脚本，另一批历史排查脚本归档在 `tools/archive/`。除另有说明外，命令都在项目根目录运行。

## 日常维护与发布

| 脚本 | 它做什么 |
| --- | --- |
| `gen_catalog.py` | 扫描外部音频目录（默认 `../NewNana-audio`，可用 `NEWNANA_AUDIO_DIR` 指定），重新生成 `shared/src/data/AudioCatalog.kt`。增删或改名音频后记得跑一次，并同步更新 Release `audio-v1` 的 `newnana-audio.zip`（见 `docs/ASSETS.md`）。 |
| `gen_pinyin_table.py` | 生成 `shared/src/data/PinyinData.kt` 静态拼音表。 |
| `generate-robolectric-r-stubs.py` | 为 Robolectric 生成测试专用的 `shared/test@android/androidx/**/R.kt` 桩类，依赖变动后重跑。 |
| `build_ui_test_host_apk.py` | 用 aapt2 把 `shared/testResources@android/test-manifest.xml` 编译成极小的 `ui-test-host.apk`，改过测试清单时才需要运行。 |
| `check_hygiene.py` | 仓库卫生检查：核对必填配置与工作流、本地隐藏目录忽略、工作流权限与版本固定、密钥和 `TODO`/`FIXME` 扫描、许可与字体来源一致、音频外置且曲库清单非空、文档不写死音频数量、Python 语法、Kotlin 未使用 import、测试目录布局、必备工具脚本与冒烟基线 JSON，并区分未跟踪的生成物和源码（加 `--strict-untracked` 时源码也会判失败）。 |
| `verify_all.py` | 串联完整验证流程：卫生检查 → `shared` 单测与 Robolectric 组件测试 → Web Release 构建与后处理 → 自动启停本地服务跑浏览器冒烟和交互回归 → Android Debug 构建。支持 `--skip`、`--skip-smoke`、`--skip-interactions`、`--record-web-baseline` 等参数。 |
| `finalize_web_dist.py` | Web Release 收尾：剥离 Wasm `name` 调试段、给核心资产加内容哈希并重写引用、注入模块预加载、复制 `_headers` / manifest / 图标与许可文件，并生成带 `BUILD_ID` 和预缓存清单的 `sw.js`。 |
| `test_finalize_web_dist.py` | `finalize_web_dist.py` 的回归单测，覆盖依赖改写后再算哈希、不重复生成字体样式表和 Wasm preload。运行：`python -m unittest discover -s tools -p "test_*.py" -v`。 |
| `package_release.py` | Android Release 打包：把许可文件写进 APK，执行 zipalign，并支持可选签名。 |
| `sync_license_texts.py` | 把 `licenses/*.txt` 四份全文同步成 `shared/src/feature/settings/license/` 里的 Kotlin 常量，供应用内离线查看。改过许可文件后必须重跑。 |
| `subset_web_font.py` | 把 Noto Sans SC（SIL OFL 1.1）按实际用字裁剪成 Web 内嵌 WOFF2；依赖 `fonttools` 和 `brotli`。 |
| `slim_audio.py` | 扫描并按需批量转码外部音频目录中的 MP3。默认只做预览，加 `--apply` 才会真正转码，并提前备份原文件；转完记得更新 `audio-v1` 附件。 |
| `serve_web.py` | 给本地 Web 产物起带单字节 Range 支持的静态服务，同时提供与生产一致的 `/font-fallback/` 代理。 |
| `web_smoke_test.py` | 用 Playwright 在 Chromium 和 WebKit 上检查最终静态产物：WOFF2 正常加载、中文语义文案可见、无控制台报错，还覆盖字体延迟与失败重试两种启动状态，以及「首页 → 设置 → 娜娜音频库」的交互回归和语义基线对比（`--record-baseline` 重录）。 |
| `repair_dependencies.py` | 检查并修复本机 Amper 缓存里因下载中断损坏的依赖制品，不碰项目源码。 |

## 历史诊断脚本（`tools/archive/`）

这些脚本是过去排查帧率、点击延迟和 ART trace 时留下的工具，不被构建、测试或 CI 调用，留着方便日后复查：

- `archive/measure_perf.py`、`archive/measure_click.py`：连接 adb 在真机上测帧率与点击复现。
- `archive/run-and-log.ps1`：通过 adb 启动应用并抓日志。
- `archive/parse_art_trace.py`、`archive/parse_art_trace_segments.py`、`archive/count_art_trace.py`、`archive/stacks_art_trace.py`、`archive/find_animation.py`：ART V1 trace 解析、热点统计和调用栈定位。
