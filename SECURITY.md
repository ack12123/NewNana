# 安全策略

## 支持范围

仅对 `main` 分支上的最新代码提供安全修复。

## 报告漏洞

请不要在公开 Issue、讨论区或 Pull Request 中披露漏洞细节。请通过 GitHub 私密漏洞报告提交：

<https://github.com/ack12123/NewNana/security/advisories/new>

建议在报告中包含：

- 问题描述与影响范围（涉及 `shared/`、`androidApp/`、`webApp/`、`worker/` 或工作流中的哪一部分）
- 复现步骤或最小 PoC
- 受影响的提交/版本与运行环境
- 如可行的修复建议

## 范围

- 应用代码与 Web 前端（含 Service Worker、安全响应头）
- Cloudflare Worker 字体回退代理（`/font-fallback/`）与部署配置
- GitHub Actions 工作流及供应链配置

以下内容不属于安全漏洞范围：Cloudflare 账号权限、自定义域名 DNS 配置等第三方服务自身设置问题；音频与人物相关内容的版权问题（请另行联系权利人处理）。

## 响应

维护者会尽快确认收到报告，并在修复发布后于 GitHub Security Advisory 中说明。
