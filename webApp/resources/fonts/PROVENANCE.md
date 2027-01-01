# Web 字体来源与说明

Web 端默认使用 Xiaomi HyperOS / MIUI 的官方字体 **MiSans**。做法跟 Miuix 官方示例一致：运行时拉取小米官方 CSS（`https://i02.appmifile.com/i18n/fonts/MiSans/vf/index.css`），按 `unicode-range` 按需加载未修改的 WOFF2 分片。项目不随包分发 MiSans 文件，也不对它做任何改动或本地子集化。Android 端直接使用系统默认字体，不额外打包字体，也不包含任何 Apple 字体素材。

> 一点历史背景：站点早期曾打过 MiSans 本地子集，后来发现 MiSans 协议不允许对字体本身做改编或子集化，就切换成了 OFL 许可的 Noto Sans SC；现在改为直接按需引用官方 CDN 上未修改的 MiSans，并在 MiSans 不可用或托管环境不支持字体代理时（比如 GitHub Pages），回退到下面这份 Noto Sans SC 子集。

## 随包回退字体：Noto Sans SC 子集

这份字体同时用于两件事：MiSans 加载失败时的全局回退，以及 GitHub Pages 等纯静态托管下的主字体。生僻字和常见 emoji 的按需回退分片也同样来自 Noto Sans SC（经 `/font-fallback/` 同源代理获取）。

- **上游来源**：[Google Fonts · Noto Sans SC](https://github.com/google/fonts/tree/main/ofl/notosanssc)，原始文件 `NotoSansSC[wght].ttf`
- **上游大小**：`17,772,300` 字节
- **上游 SHA-256**：`a3041811a78c361b1de50f953c805e0244951c21c5bd412f7232ef0d899af0da`
- **可变字重轴**：`wght` 100–900（默认 Regular / 400）。Web 入口映射到四档常用字重：Normal → 400、Medium → 500、SemiBold → 600、Bold → 700。
- **子集文件**：`webApp/composeResources/font/noto_sans_sc_vf.woff2`
- **子集大小**：`1,072,980` 字节
- **子集 SHA-256**：`609b299e17d12557f666f45e29d9f9ce4ee9879cd10302169d0ee7c8d1a62618`
- **字符覆盖**：ASCII、常用中文标点、GB2312 一级汉字（3755 字）、界面和曲库 Kotlin 字符串里的用字，以及内置音频文件名字符，合计 3913 个字符（全部被上游覆盖）。保留了 `fvar` / `wght` 轴以及原有版权和名称记录，不含 `PinyinData.kt` 中的拼音表字符。
- **生成方式**：`python tools/subset_web_font.py --source <NotoSansSC[wght].ttf>`，底层调用 fontTools `pyftsubset --flavor=woff2`（`--layout-features=* --name-IDs=* --name-languages=* --notdef-outline --recommended-glyphs`）。脚本会核对原字体覆盖的字符是否都留下来了、`wght` 轴是否完整，并阻止修改版家族名出现 OFL 保留名 `Source`。
- **许可**：SIL Open Font License 1.1；Copyright 2014-2021 Adobe (http://www.adobe.com/)，Reserved Font Name 'Source'。OFL 允许子集化、嵌入和随软件再分发，前提是保留版权声明和许可全文，且不得单独出售字体。子集家族名为 `Noto Sans SC`，未使用保留名。全文放在 `licenses/OFL-1.1.txt`（随站点发布于 `/licenses/OFL-1.1.txt`），并在致谢页和 `THIRD_PARTY_NOTICES.md` 中说明。

这份子集作为 Compose 资源随站点一起下发，不依赖外部 CDN。入口会在它就绪并画完首帧后再撤掉 HTML 启动页，尽量避免用户一打开先看到缺字方块。
