<!--
给 agent 的“当前任务状态指针”，由 handoff 技能维护。
规则：< 100 行 / < 8KB（按字节）；每次会话先读它，结束前更新它；细节放链接，不复制大文档。
真相优先级：运行中的代码/测试/Actions 结果 > git > docs > 本文件 > 更旧的交接。
-->

# NOW — Thanox 当前任务状态（会话先读这个，结束前更新它）

Last updated: 2026-12-11

## 目标与状态
v0.12「白名单模型」+ 设置页「忠实结构」重构 — 收尾 / 待真机回归验收。
（最近 commit：`c596583` 设置页忠实结构；`2f57cb1`/`c0191c9`/`5564549` 智能冻结对齐官方流程）

## 已完成
- [x] 设置页忠实结构：通用(功能开关/尽力省电/应用稳定性维护/全局白名单/恢复工具/反馈) + 策略(启用自动配置/显示通知/模板设置/配置模板)；本版扩展下移到底部（`c596583`）
- [x] 智能冻结对齐官方：磁贴→警告弹窗(`取消`/`确定10s`)→按应用冻结列表，取消“一键冻结全部”（`c0191c9`/`5564549`/`2f57cb1`）
- [x] 7 个 system_server Xposed hook 已落：通知亮屏/自启拦截/应用锁/唤醒锁/权限提醒/后台限制/隐匿（详见 `docs/xposed-module.md`）
- [x] v0.12 全流程回归通过（build run `48616749240`，见 `docs/regression-checklist.md`）

## 进行中 / 阻塞
- [ ] `README.md` 有 1 行未提交改动（用户保留，勿动 / 勿提交）
- 无功能性阻塞

## 下一步（按顺序）
1. 真机回归本轮改动（红米 Note 12 Turbo / adb `bd6e7d6b`），按 `docs/regression-checklist.md` 逐页核对 → 通过即视为 v0.12 验收完成。
2. 从 parity 剩余 🟡 项里挑下一个对齐目标（候选：划卡即停全局化、情景模式触发丰富化、设置页剩余行），由用户定优先级。
3. ❌ 项（依赖深度 hook 的能力）已按设计标注“需 Xposed/不支持”，不再追求。

## 关键决策 / 约定
- 只把“可实现”的做成真功能；做不到的在 UI 明确标注“需 Xposed/不支持”并禁用，**不做假开关**。
- 微信代收、卡片模糊：用户确认**无需复刻、不在范围**（现有降级实现仅作参考）。
- 自 v0.12 白名单(allow)模型：后台运行=白名单免清理；一键加速/锁屏清理=清全部后台第三方、白名单豁免；任务清理=独立名单；后台启动=仅记录。
- 本项目**不本地构建**：push 触发 `.github/workflows/build.yml`，产物在 Actions Artifacts（`thanox-debug-apk`）。

## 开放问题（写全，禁止“同上/见前”）
- 下一个对齐目标定哪个？我的倾向：先把本轮真机回归闭环，再从 parity 🟡 项挑（需用户拍板）。
- 设置页还有哪些行需进一步对齐官方？（当前为 🟡）

## 关键文件 / 链接（只放链接，不复制内容）
- 对齐清单（plan + backlog）：`docs/thanox-feature-parity.md`
- 全流程回归（验收）：`docs/regression-checklist.md`
- Xposed 模块（设计）：`docs/xposed-module.md`
- 范围/版本说明：`README.md`

## 如何验证
- push 到 `main` → GitHub Actions `build.yml` 全绿 → 下载 artifact `thanox-debug-apk`。
- 真机按 `docs/regression-checklist.md` 逐页用**无障碍控件树**核对关键控件。
- `git status --short` / `git log --oneline -5` 核对工作区与交付物一致。
