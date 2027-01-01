# 第三方声明

NewNana 自己的源代码按 [Apache License 2.0](<LICENSE>) 发布。项目用到的第三方组件、字体和音频各自遵循对应的许可或权利说明，四份开源许可全文保存在 [licenses/](<licenses/>)：

- [Apache-2.0](<licenses/Apache-2.0.txt>)
- [MIT（MaterialKolor）](<licenses/MIT-MaterialKolor.txt>)
- [SIL OFL 1.1（Noto Sans SC）](<licenses/OFL-1.1.txt>)
- [BSD-3-Clause（Skia）](<licenses/BSD-3-Clause-Skia.txt>)

这四份全文也同步内嵌在 `shared/src/feature/settings/license/` 里，方便 Android 和 Web 离线时在「关于 → 开源许可证」里直接阅读。内嵌文件由 `tools/sync_license_texts.py` 从 `licenses/` 生成，`tools/check_hygiene.py` 会检查它们是否逐字一致。应用内组件清单放在 `ThirdPartyComponents.kt`，与下面这张表保持同步。

## 运行时依赖

| 项目 | 版本 / 制品 | 用途 | 许可与版权 |
| --- | --- | --- | --- |
| [Miuix](https://github.com/compose-miuix-ui/miuix) | 0.9.5-rc07，`top.yukonga.miuix.kmp:miuix-ui`、`miuix-preference`、`miuix-glass`、`miuix-icons-symbol`、`miuix-nav` | 两端共用的 UI 组件、偏好设置、液态玻璃、符号图标与导航转场 | Apache-2.0；Copyright compose-miuix-ui contributors |
| [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform) | 1.13.0，`runtime`、`foundation`、`ui`、`animation`、`components-resources` | 共享 UI、布局、动画与资源管理 | Apache-2.0；Copyright JetBrains s.r.o.、AndroidX 及各文件贡献者 |
| [Kotlin](https://github.com/JetBrains/kotlin) | 2.5.0，标准库与 serialization 编译器插件 | 语言与标准库 | Apache-2.0；Copyright JetBrains s.r.o. 与 Kotlin contributors |
| [kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines) | 随 Compose Multiplatform 传递引入 | 协程调度与异步任务 | Apache-2.0；Copyright JetBrains s.r.o. 与 contributors |
| [kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization) | 1.13.0，`kotlinx-serialization-json` | 数据模型与返回栈序列化 | Apache-2.0；Copyright JetBrains s.r.o. 与 contributors |
| [AndroidX](https://android.googlesource.com/platform/frameworks/support) | `activity-compose` 1.13.1、`core-splashscreen` 1.2.0、`lifecycle-viewmodel-compose` / `lifecycle-runtime-compose` 2.11.0、`navigationevent-compose` 1.2.0 | Android Activity、启动页、生命周期、NavigationEvent 与 Compose 基础设施 | Apache-2.0；Copyright The Android Open Source Project |
| [MaterialKolor](https://github.com/jordond/MaterialKolor) | 6.1.0，`com.materialkolor:material-color-utilities` 封装层（Miuix 传递依赖） | HCT 配色接口与 Kotlin 移植 | MIT；Copyright (c) 2026 Jordon de Hoog |
| [Material Color Utilities](https://github.com/material-foundation/material-color-utilities) | 6.1.0 制品内嵌的上游算法 | HCT 等原始配色算法 | Apache-2.0；Copyright 2021 Google LLC |
| [Skiko](https://github.com/JetBrains/skiko) / [Skia](https://skia.org/) | Compose Web 运行时 | Web Canvas 与 Skia 2D 渲染 | Skiko：Apache-2.0；Skia：BSD-3-Clause，Copyright (c) 2011 Google Inc. |
| [MiSans](https://hyperos.mi.com/font/zh/) | 不随包分发；Web 端按 Miuix 官方示例从小米官方 CSS 按需加载未修改的 WOFF2 子集 | Web 主字体（Android 直接使用系统默认字体） | MiSans 字体协议：全球免费商用，不得单独修改字体外观或单独出售字体。本项目不修改、不本地子集化字体文件，仅运行时引用官方 CDN。Copyright © 2020-2023 Beijing Xiaomi Mobile Software Co., Ltd. |
| [Noto Sans SC](https://github.com/google/fonts/tree/main/ofl/notosanssc) | 仅 Web 打包的回退字体子集（WOFF2，取自 Google Fonts 的 `NotoSansSC[wght].ttf`），以及生僻字/emoji 按需回退 | Web 字体回退（MiSans 不可用或缺少字形时接管） | SIL OFL 1.1；Copyright 2014-2021 Adobe (http://www.adobe.com/)，Reserved Font Name 'Source'。OFL 允许嵌入、子集化修改与随软件再分发，不得单独出售；子集家族名保持 `Noto Sans SC`（不使用保留名），元数据保留原版权与许可。全文见 [OFL-1.1](<licenses/OFL-1.1.txt>)，来源见 [PROVENANCE.md](<webApp/resources/fonts/PROVENANCE.md>) |

界面图标来自 Miuix 的 `miuix-icons-symbol`，没有自绘图标库，也不含 Apple 来源素材。各依赖的声明同时保留在它们各自的发布制品中。

Robolectric、JUnit、Compose UI Test、Espresso 这类仅用于测试和检查的依赖不随 APK 或 Web 产物分发，不列在上表里。以后新增或升级运行时依赖时，需要同步更新上表、`ThirdPartyComponents.kt`，并在引入新许可类型时补齐 `licenses/`。

## 音频内容

内置音频与人物相关内容不提交到 Git 仓库，曲目清单以 `shared/src/data/AudioCatalog.kt`（由 `tools/gen_catalog.py` 扫描外部目录生成）为准，版权归原作者及权利人所有，不属于 Apache-2.0 许可范围。

`.gitignore` 会忽略 `shared/composeResources/files/audio/`：本地调试时如果你把仓库外的 `NewNana-audio` 复制到这里，构建产物会带上这些音频；Web 线上部署时由工作流从 GitHub Release `audio-v1` 的 `newnana-audio.zip` 取回并随 Cloudflare Workers Static Assets 同源发布；Android Release APK 默认不打包音频。

如果打算自行托管或随站点、安装包分发音频，请提前确认权利人授权——仅仅注明“非商业”或“个人使用”并不能替代许可。
