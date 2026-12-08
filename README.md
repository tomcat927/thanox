# Thanox (MyThanox)

个人版的 Android 后台/进程管理工具（自用），参考 Thanox 的思路，用 **Shizuku / root（非 hook）** 实现后台管控，避免 Xposed 框架在 Android 16 上的崩溃问题。

> 仅 Android 构建由 GitHub Actions 完成；本仓库不要求在本地搭建 Android 环境。

## 目标功能（渐进开发中）
- 批量 AppOps（后台运行 / 自启类 / 唤醒锁）与待机分组（standby bucket）
- 组件禁用（IFW / pm）
- 锁屏延时清理（锁屏 X 分钟后强停名单）
- 划卡即停（从最近任务移除即 `force-stop`）
- 规则持久化、开机自动重放、导入/导出
- 场景/Profile（灭屏、充电、指定前台应用）

## 技术栈
Kotlin + Jetpack Compose + Shizuku API（root 兜底）+ 前台服务 + Room/DataStore；GitHub Actions 构建。

## 构建
- 推送即触发 `.github/workflows/build.yml`，产物在该次 Actions 运行的 Artifacts（`thanox-debug-apk`）。
- 本地不构建。

## 说明
非 hook 实现，天然规避 Thanox 在 Android 16 上 `ParceledListSlice` 等框架 hook 崩溃；但因此不做“按触发源精细自启/唤醒锁名拦截/隐私伪装/推送代收”这类深度 hook 能力。

## License
见 `LICENSE`。
