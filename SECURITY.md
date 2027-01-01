# 安全策略

## 维护范围

目前只对 `main` 分支上的最新代码提供安全修复。

## 如何报告漏洞

如果发现了安全问题，请不要直接发在公开 Issue、讨论区或 PR 里。可以通过 GitHub 的私密漏洞报告渠道提交：

<https://github.com/ack12123/NewNana/security/advisories/new>

报告里尽量带上这些信息，能帮我们更快定位：

- 问题现象和影响范围（比如涉及 `shared/`、`androidApp/`、`webApp/`、`worker/` 还是工作流）。
- 复现步骤或最小 PoC。
- 受影响的提交/版本和运行环境。
- 如果有现成的修复思路，也欢迎一并附上。

## 受理与排除

受理范围包括：

- 应用代码与 Web 前端（含 Service Worker 和响应头）。
- Cloudflare Worker 字体回退代理（`/font-fallback/`）与部署配置。
- GitHub Actions 工作流及供应链配置。

Cloudflare 账号权限、DNS 配置这类第三方平台自身的问题，以及音频与人物内容的版权争议，不在这个安全策略的处理范围内，请按对应渠道处理。

## 响应方式

收到报告后我们会尽快确认，并在修复发布后通过 GitHub Security Advisory 同步说明。
