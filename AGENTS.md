# AGENTS.md — 本项目 agent 开场协议

个人版 Thanox（Android 后台/进程管理，Kotlin + Jetpack Compose，GitHub Actions 构建）。开始任何工作前：

1. **先读状态指针**：`docs/NOW.md`（当前里程碑 / 下一步 / 开放问题）+ `git log --oneline -5` + `git status --short`。
2. **大文档按需 grep，别整读**：`docs/thanox-feature-parity.md`（对齐清单）、`docs/regression-checklist.md`（验收）、`docs/xposed-module.md`（设计，约 25KB）。需要哪段用 grep / offset 读，不要整份塞进上下文。
3. **一个会话只做一个项目 / 一个功能**：不要把无关任务塞进同一线程（历史教训：单会话混多任务，上下文涨到约 95 万 tokens 被截断）。
4. **验证靠 CI**：本项目不在本地构建。push 到 `main` 触发 `.github/workflows/build.yml`，在 Actions Artifacts 取 `thanox-release-apk`（固定 release 签名；debug 产物已停用），再按 `docs/regression-checklist.md` 真机核对。
   - **下载一律走 Clash 代理，禁止直连**（直连 GitHub artifact 会卡死/极慢）。`gh` 前先设 `$env:HTTPS_PROXY='http://127.0.0.1:7897'; $env:HTTP_PROXY='http://127.0.0.1:7897'`（Clash Verge/verge-mihomo）。详见 `docs/devices.md`「网络/下载」。
5. **交接**：会话收尾或上下文偏大（>50%）时，用 `handoff` 技能更新 `docs/NOW.md` 并 commit（只暂存本任务相关路径，禁止 `git add -A` / `git add .`）。

规则细节以 `README.md` 与 `docs/` 为准；本文件只回答“从哪开始、别整读、怎么验证”。
