# 调试日志

NewNana 的日志门面是 `shared/src/util/AppLog.kt`（`com.tutupai.newnana.util.AppLog`）。Android 直接写进 logcat；Web 输出到浏览器控制台，同时在内存里留了一份最近 2000 条的缓冲区，方便排查问题时一键导出。

## 通道与级别

| 运行通道 | 怎么判定 | 输出级别 |
| --- | --- | --- |
| Android Debug | `ApplicationInfo.FLAG_DEBUGGABLE` | V / D / I / W / E 全开 |
| Android Release | 非 debuggable 构建 | 仅 W / E |
| Web 测试通道 | `localhost` / `127.0.0.1`（如 `tools/serve_web.py`，默认 8081） | V / D / I / W / E 全开 |
| Web Release | 部署在远端域名，或本地地址带上 `?log=off` | 仅 W / E |

启动时会先打一行当前通道信息：

```text
[NewNana] 10:00:00.000 I/App 应用启动 channel=DEBUG(verbose) platform=Web(wasmJs) ...
```

代码里可以直接读 `AppLog.channelLabel`、`AppLog.isDebugBuild` 和 `AppLog.platformName`。Release 模式下 `AppLog.v/d/i` 会在调用点直接短路返回；带字符串拼接的地方统一用 lambda 写法（例如 `AppLog.d(AppLogTag.SEARCH) { "query=$text" }`），关闭时不会做无谓的拼接。

## 常用标签

`AppLogTag` 定义了各模块标签，logcat 和控制台里都可以按 `NewNana/<标签>` 过滤：

| 标签 | 记录的内容 |
| --- | --- |
| `App` | 启动、字体加载、首帧就绪、通知权限 |
| `Nav` | 路由跳转、底栏/侧栏切换、Pager 落定、鼠标拖页 |
| `Search` | 搜索输入、命中数量、模糊匹配开关、清空和提交 |
| `Scroll` | 播放器面板拖拽松手速度与回弹目标 |
| `Player` | 播放、暂停、恢复、停止、跳转、播完、外部控制与错误 |
| `AudioEngine` | Android / Web 音频引擎生命周期（加载、就绪、seek、Blob 缓存与异常） |
| `Theme` | 颜色模式、Monet、主题色、配色风格、色彩规格与平滑圆角 |
| `Glass` | 液态玻璃、渐进模糊、悬浮栏、模糊强度、透明度与描边 |
| `Behavior` | 拼音模糊搜索、滑动返回等行为偏好 |
| `Import` | 本地音频导入链路中的异常 |

## 在 Web 上看日志

先起本地静态服务：

```powershell
.\kotlin.bat build -m webApp -v release
python tools\finalize_web_dist.py
python tools\serve_web.py --directory build\tasks\_webApp_buildWasmJsAppWasmJsRelease --port 8081
```

打开 <http://127.0.0.1:8081/> 后有两种查看方式：

1. 直接在 DevTools Console 里过滤 `[NewNana]`。
2. 读取内存缓冲区（不受 DevTools 日志级别过滤影响，最多保留最近 2000 条）：

```js
window.__newnanaLogChannel      // "DEBUG(verbose)" 或 "RELEASE(errors-only)"
window.__newnanaLogs            // 字符串数组：时间 级别/标签 消息
window.__newnanaLogsDump(200)   // 取最近 200 条并按行拼好
window.__newnanaLogsClear()     // 清空缓冲区
```

如果在 Playwright 脚本里抓日志：

```python
logs = page.evaluate("window.__newnanaLogsDump(200)")
print(logs)
```

想在本地模拟 Release 静默效果，访问：

```text
http://127.0.0.1:8081/?log=off
```

这时只会输出 `W` / `E`。远端部署域名始终是 Release 模式，URL 参数不会打开调试日志。

## 在 Android 上看日志

```powershell
# 构建 Debug APK（全量日志）
.\kotlin.bat build -m androidApp -p android

# 连上设备后按标签过滤
adb logcat -v time | findstr "NewNana/"
# 只看播放器
adb logcat -v time | findstr "NewNana/Player"
```

Release APK 同样只保留 `W` / `E`，比如 `NewNana/AudioEngine` 和 `NewNana/PlaybackService` 的错误日志。
