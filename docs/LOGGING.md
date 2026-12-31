# 调试日志（Debug / 测试通道）

NewNana 的日志门面为 `shared/src/util/AppLog.kt`（`com.tutupai.newnana.util.AppLog`），
Android 落到 logcat，Web 落到浏览器控制台并同时在内存里保留一份可查询缓冲区。

## 通道与级别

| 构建 / 运行通道 | 判定方式 | 输出级别 |
| --- | --- | --- |
| Android Debug | `ApplicationInfo.FLAG_DEBUGGABLE`（Debug APK） | V / D / I / W / E 全开 |
| Android Release | Release APK（非 debuggable） | 仅 W / E（既有错误日志） |
| Web 测试通道 | 本地测试服务 `localhost` / `127.0.0.1`（`tools/serve_web.py`，默认 8081） | V / D / I / W / E 全开 |
| Web Release | 部署到远端域名的构建；或本地 `?log=off` 模拟 | 仅 W / E |

启动日志会打印当前通道：

```text
[NewNana] 10:00:00.000 I/App 应用启动 channel=DEBUG(verbose) platform=Web(wasmJs) ...
```

`AppLog.channelLabel` / `AppLog.isDebugBuild` / `AppLog.platformName` 也可以在代码里读取。
Release 下 `AppLog.v/d/i` 在调用点直接返回；带字符串拼接的日志统一写成 lambda
（`AppLog.d(AppLogTag.SEARCH) { "query=$text" }`），关闭时不会拼接字符串。

## 日志标签

`AppLogTag` 里集中定义了常用标签，logcat / 控制台按 `NewNana/<标签>` 过滤：

| 标签 | 覆盖内容 |
| --- | --- |
| `App` | 启动、字体加载、首帧就绪、通知权限请求 |
| `Nav` | 路由 push/pop/popToShell、底栏/侧栏选择、Pager 落定与鼠标拖拽切页 |
| `Search` | 搜索输入、结果数量、模糊匹配切换、清空、键盘搜索、点击结果播放 |
| `Scroll` | 播放器面板拖拽松手速度与回弹目标等滚动/回弹事件 |
| `Player` | 播放/暂停/恢复/停止/跳转/自然播完/外部媒体控制/错误 |
| `AudioEngine` | Web/Android 音频引擎生命周期（play/prepare/canplay/seek/Blob 缓存/错误） |
| `Theme` | 主题模式、Monet、主题色、配色风格、色彩规格、平滑圆角及外观应用快照 |
| `Glass` | 液态玻璃模糊、渐进模糊、悬浮栏、模糊强度、玻璃不透明度、描边 |
| `Behavior` | 拼音/模糊搜索、滑动返回开关 |
| `Import` | 导入链路错误（既有日志） |

## Web（测试版）：查看日志

本地测试服务：

```powershell
.\kotlin.bat build -m webApp -v release
python tools\finalize_web_dist.py
python tools\serve_web.py --directory build\tasks\_webApp_buildWasmJsAppWasmJsRelease --port 8081
```

打开 <http://127.0.0.1:8081/> 后：

1. DevTools → Console，过滤 `[NewNana]`（Info / Log 级别默认可见，Warn 黄色，Error 红色）。
2. 也可以用控制台里的内存缓冲区（最多保留最近 2000 条，不依赖 DevTools 级别过滤）：

```js
window.__newnanaLogChannel      // "DEBUG(verbose)" 或 "RELEASE(errors-only)"
window.__newnanaLogs            // 字符串数组（时间 级别/标签 消息）
window.__newnanaLogsDump(200)   // 最近 200 条，按行拼接
window.__newnanaLogsClear()     // 清空缓冲区
```

Playwright / 脚本读取：

```python
logs = page.evaluate("window.__newnanaLogsDump(200)")
print(logs)
```

验证 Release 静默（本地同一产物，但强制走 Release 通道）：

```text
http://127.0.0.1:8081/?log=off
```

此时只有 W / E；非本地域名（Cloudflare Pages 部署）恒为 Release，URL 参数不生效。

## Android：查看日志

```powershell
# Debug APK（全量日志）
.\kotlin.bat build -m androidApp -p android

# 连接设备后按标签过滤
adb logcat -v time | findstr "NewNana/"
# 只看某个模块
adb logcat -v time | findstr "NewNana/Player"
```

Release APK 只保留 `W` / `E`（例如 `NewNana/AudioEngine`、`NewNana/PlaybackService` 的错误路径）。
