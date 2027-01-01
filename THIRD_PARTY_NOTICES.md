# 第三方声明

NewNana 自有源代码以 [Apache License 2.0](<LICENSE>) 发布。第三方组件、字体和音频各自适用下列许可或权利声明，完整许可全文保存在 [licenses/](<licenses/>)：

- [Apache-2.0](<licenses/Apache-2.0.txt>)
- [MIT（MaterialKolor）](<licenses/MIT-MaterialKolor.txt>)
- [SIL OFL 1.1（Noto Sans SC）](<licenses/OFL-1.1.txt>)
- [BSD-3-Clause（Skia）](<licenses/BSD-3-Clause-Skia.txt>)

上述四份全文同时内嵌在共享源码 `shared/src/feature/settings/license/` 中，供 Android 与 Web 在离线状态下通过应用内「关于 → 开源许可证」查看；内嵌文件由 `tools/sync_license_texts.py` 从 `licenses/` 生成，`tools/check_hygiene.py` 会校验两者逐字一致。应用内组件清单位于 `ThirdPartyComponents.kt`，与下表运行时清单保持一致。

## 运行时依赖

| 项目 | 版本 / 制品 | 用途 | 许可与版权 |
| --- | --- | --- | --- |
| [Miuix](https://github.com/compose-miuix-ui/miuix) | 0.9.5-rc07，`top.yukonga.miuix.kmp:miuix-ui`、`miuix-preference`、`miuix-glass`、`miuix-icons-symbol`、`miuix-nav` | Android 与 Web 共用的 UI 组件、偏好设置、液态玻璃、符号图标与导航转场 | Apache-2.0；Copyright compose-miuix-ui contributors |
| [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform) | 1.13.0，`runtime`、`foundation`、`ui`、`animation`、`components-resources` | 共享 UI、布局、动画与 Compose 资源 | Apache-2.0；Copyright JetBrains s.r.o.、AndroidX 及各文件贡献者 |
| [Kotlin](https://github.com/JetBrains/kotlin) | 2.5.0，标准库与 serialization 编译器插件 | 语言与标准库 | Apache-2.0；Copyright JetBrains s.r.o. 与 Kotlin contributors |
| [kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines) | 随 Compose Multiplatform 提供的传递依赖 | 协程调度与异步任务 | Apache-2.0；Copyright JetBrains s.r.o. 与 contributors |
| [kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization) | 1.13.0，`kotlinx-serialization-json` | 数据模型与返回栈序列化 | Apache-2.0；Copyright JetBrains s.r.o. 与 contributors |
| [AndroidX](https://android.googlesource.com/platform/frameworks/support) | `activity-compose` 1.13.1、`core-splashscreen` 1.2.0、`lifecycle-viewmodel-compose` / `lifecycle-runtime-compose` 2.11.0、`navigationevent-compose` 1.2.0 | Android Activity、启动页、生命周期、NavigationEvent 与 Compose 基础设施 | Apache-2.0；Copyright The Android Open Source Project |
| [MaterialKolor](https://github.com/jordond/MaterialKolor) | 6.1.0，`com.materialkolor:material-color-utilities` 封装层（Miuix 传递依赖） | HCT 配色接口与 Kotlin 移植 | MIT；Copyright (c) 2026 Jordon de Hoog |
| [Material Color Utilities](https://github.com/material-foundation/material-color-utilities) | 6.1.0 制品内嵌的上游算法 | HCT 等原始算法 | Apache-2.0；Copyright 2021 Google LLC |
| [Skiko](https://github.com/JetBrains/skiko) / [Skia](https://skia.org/) | Compose Web 运行时 | Web Canvas 与 Skia 2D 图形渲染 | Skiko：Apache-2.0；Skia：BSD-3-Clause，Copyright (c) 2011 Google Inc. |
| [MiSans](https://hyperos.mi.com/font/zh/) | 不随包分发；Web 端按 Miuix 官方示例从小米官方静态字体 CSS 按需加载未修改的 WOFF2 子集 | Xiaomi HyperOS / MIUI 默认界面字体（Web 主字体，Android 使用系统默认字体） | MiSans 字体协议：全球免费商用，不得单独修改字体外观或单独出售字体；本项目不修改、不本地子集化字体文件，仅运行时引用小米官方 CDN。Copyright © 2020-2023 Beijing Xiaomi Mobile Software Co., Ltd. |
| [Noto Sans SC](https://github.com/google/fonts/tree/main/ofl/notosanssc) | 仅 Web 打包的回退字体子集（WOFF2，取自 Google Fonts 的 `NotoSansSC[wght].ttf`），并用于 Compose Web 生僻字/emoji 按需回退 | Web 字体回退（MiSans CDN 不可用或缺失字符） | SIL OFL 1.1；Copyright 2014-2021 Adobe (http://www.adobe.com/)，Reserved Font Name 'Source'。OFL 允许嵌入、修改（含子集化）与随软件再分发，不得单独出售字体；子集家族名为 `Noto Sans SC`（不使用保留名），字体元数据保留版权与许可。许可全文见 [OFL-1.1](<licenses/OFL-1.1.txt>)，说明见 [PROVENANCE.md](<webApp/resources/fonts/PROVENANCE.md>) |

界面图标使用 Miuix 的 `miuix-icons-symbol` 制品；项目不包含自绘图标库或 Apple 来源素材。各依赖的许可声明同时保留在其自身发布制品中。

仅参与测试与静态检查的依赖（Robolectric、JUnit、Compose UI Test、Espresso 等）不随 Android APK 或 Web 产物分发，也不在运行时组件清单中列出。新增或升级随应用分发的依赖时，必须同步更新上表、`ThirdPartyComponents.kt` 与 `licenses/`（如引入新许可类型）。

## 音频内容

内置音频及人物相关内容不提交到 Git 仓库；曲目清单以 `shared/src/data/AudioCatalog.kt`（由 `tools/gen_catalog.py` 从外部音频目录生成）为准，版权归原作者及权利人所有。音频不属于 NewNana 自有代码，不适用 Apache-2.0 许可。仓库将 `shared/composeResources/files/audio/` 保持在 `.gitignore` 中：本地构建若存在该目录（从仓库外 `NewNana-audio` 复制），会把音频一并打进本地 APK / Web 产物供调试；Web 部署时工作流从 GitHub Release `audio-v1` 附件 `newnana-audio.zip` 取回音频并随 Cloudflare Workers Static Assets 同源发布；Android 对外发布的 APK 默认不打包音频。

若自行托管或随安装包/站点分发音频，请事先确认录音与人物相关内容权利人的许可；仅标注“非商业”“个人使用”不能替代授权。
