# Web 字体：MiSans 主字体（官方 CDN 按需加载）+ Noto Sans SC 回退子集

Web 主字体为 Xiaomi HyperOS / MIUI 默认字体 **MiSans**：按 Miuix 官方示例在运行时解析小米官方字体 CSS（`https://i02.appmifile.com/i18n/fonts/MiSans/vf/index.css`）并按 unicode-range 按需加载未修改的 WOFF2 子集到 Compose Web 字体解析器；不随包分发 MiSans 文件、不修改、不本地子集化。Android 使用系统默认字体（Xiaomi 设备即 MiSans），不分发字体文件，也不分发任何 Apple SF 字体或参考素材。

> 历史说明：本站点曾打包过 MiSans 子集，因 MiSans 协议禁止改编/二次开发、网页子集化属于修改而改用 OFL 的 Noto Sans SC；当前改为不修改字体文件的官方 CDN 按需加载，MiSans 不可用时回退到下方 OFL 子集。

下方记录仍作为 Compose Web 回退字体与生僻字回退分片保留的 Noto Sans SC 子集：

- 上游字体：[Google Fonts · Noto Sans SC](https://github.com/google/fonts/tree/main/ofl/notosanssc)，文件 `NotoSansSC[wght].ttf`
- 上游大小：`17,772,300` 字节
- 上游 SHA-256：`a3041811a78c361b1de50f953c805e0244951c21c5bd412f7232ef0d899af0da`
- 上游可变轴：`wght` 100–900（默认样式为 Regular/400）。Web 入口按常用档位映射四档字重：Normal→400、Medium→500、SemiBold→600、Bold→700。
- 子集文件：`webApp/composeResources/font/noto_sans_sc_vf.woff2`
- 子集大小：`1,072,980` 字节
- 子集 SHA-256：`609b299e17d12557f666f45e29d9f9ce4ee9879cd10302169d0ee7c8d1a62618`
- 子集覆盖：ASCII、常用中文标点、GB2312 一级常用汉字（3755 字）、界面与曲库 Kotlin 字符串字面量用字、内置音频文件名中的字符，共 3913 个字符（上游字体全部覆盖）；保留 `fvar`/`wght` 轴与字体版权/名称记录。不包含 `PinyinData.kt` 的拼音表数据；搜索框里的生僻字与 emoji 由 Compose Web 按需字体回退处理，同样走 Noto Sans SC 的 OFL 分片。
- 子集方式：`python tools/subset_web_font.py --source <NotoSansSC[wght].ttf>`，使用 fontTools `pyftsubset --flavor=woff2`（`--layout-features=* --name-IDs=* --name-languages=* --notdef-outline --recommended-glyphs`）。脚本校验原字体覆盖的字符全部保留、`wght` 轴存在，并拒绝在修改版家族名中出现 OFL 保留字体名 `Source`。
- 许可：SIL Open Font License 1.1；Copyright 2014-2021 Adobe (http://www.adobe.com/)，Reserved Font Name 'Source'。OFL 允许使用、修改、子集化、嵌入与随软件再分发，要求每一份副本附带版权声明与许可全文、不得单独出售字体；子集家族名为 `Noto Sans SC`，不含保留名 `Source`。许可全文见 `licenses/OFL-1.1.txt`（随站点发布于 `/licenses/OFL-1.1.txt`），并在应用致谢页与仓库根目录的 `THIRD_PARTY_NOTICES.md` 中注明；字体内部仍保留原始版权与许可记录。

该字体作为 Compose 资源随 Web 站点发布，不依赖远程 CDN；入口先完成字体读取再挂载 Compose 首帧，HTML 启动页在字体就绪且完成首帧前保持覆盖，避免出现缺字方块。
