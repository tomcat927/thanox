# Thanox (MyThanox)

个人版的 Android 后台/进程管理工具（自用），参考 Thanox 的思路：主体用 **Shizuku / root 命令**实现后台管控，另含**可选的 system_server Xposed 模块**（LSPosed 加载）承担需 hook 的能力（如通知亮屏、自启拦截、应用锁、唤醒锁拦截、权限提醒、隐匿等）。

> 仅 Android 构建由 GitHub Actions 完成；本仓库不要求在本地搭建 Android 环境。

## 范围说明（对外口径）
- **目标**：参考官方 Thanox Pro，复刻个人版（自用）；按页面/功能逐项对齐。
- **微信代收、卡片模糊：无需复刻开发，不在范围**（用户决定）。现有 NotificationListener 降级实现/磁贴仅作参考，**不计入对齐目标**；真实 `com.tencent.mm` 来源捕获与系统 Recents 模糊也不再作为完成条件。
- **达成度（“排除微信代收”口径）**：主页面视觉 ≈90%；真实功能（Shizuku/root + system_server Xposed hook）≈85%；若把微信代收等专有/Xposed 依赖项也计入，则总体 <90%。
- **能力边界**：可实现的用 Shizuku/root 命令 + Xposed(system_server) hook 做成真功能；依赖专有接口/更深 hook 的（如 移花接木、乖巧模式）在 UI 明确标注「需 Xposed/不支持」，**不做假开关**。
- **明确按「不做等价/降级」处理、不计入完成度分母的项**：①`打开其他应用`跨应用启动控制——system_server hook 只能同步拦截，无系统级悬浮「询问」窗，本版为「询问=阻止」降级；②`经典双开`——官方为 InfiniteZ 专有系统分身，本版为跳系统双开设置降级入口；③`情景模式`——官方为 JSON + `condition` DSL 脚本（需内嵌 JS 引擎与全套 fact/API），本版为固定事件枚举降级；④`微信代收`、`卡片模糊`——用户确认无需复刻。
- **模型**：自 v0.12 起采用 **白名单(allow) 模型** —— 后台运行=加入白名单免清理；一键加速/锁屏清理=清理全部后台第三方、白名单豁免；任务清理=独立“任务清理名单”；后台启动=禁止自启黑名单（`autostart_block`，Xposed 真拦截，默认允许/关闭即禁止）。
- 逐项对齐清单与证据见 [`docs/thanox-feature-parity.md`](docs/thanox-feature-parity.md) 与 [`docs/xposed-module.md`](docs/xposed-module.md)。

## 版本与更新

> **版本号**：`versionCode` 由构建自动生成 ——「自 2020-01-01 UTC 起的分钟数」，单调递增，不再手写成常量（历史上写死 `12` 会导致新包也是 12，`12 > 12` 恒为 false，从而永远「已是最新」）。`versionName` 默认取构建日期（如 `2026.12.21`）。CI/发布可用 `-PthanoxVersionCode` / `-PthanoxVersionName` 或环境变量 `THANOX_VERSION_CODE` / `THANOX_VERSION_NAME` 覆盖。
>
> **发布（热更新来源）**：`.github/workflows/release.yml` 在**打 `v*` tag（或手动 dispatch）**时构建 release APK，生成 `latest.json`（其 `version_code` 与 APK 内版本号一致），并发布 GitHub Release（资产 `app-release.apk` + `latest.json`）。App 通过 `releases/latest/download/latest.json` 检测更新。日常 push 到 `main` 只走 `build.yml` 产出 artifact，不产生 Release。发版步骤：`git tag v2026.12.21 && git push origin v2026.12.21`。
>
> **签名一致性（重要）**：更新是覆盖安装，Release APK 必须与手机上已装版本使用**同一签名证书**，否则下载校验通过后仍会 `INSTALL_FAILED_UPDATE_INCOMPATIBLE`。**GitHub Actions 的 debug 签名每次构建都不同**（实测两次 CI 包签名 `ba3bdef9` ≠ `c7e3ba06`），只能用于签名校验被绕过的设备（如 APatch+Vector），**普通手机不能用 debug 包互相覆盖**。正确做法：把固定 keystore 以 base64 存入仓库 Secret `THANOX_KEYSTORE_B64`（外加 `THANOX_KEYSTORE_PASSWORD` / `THANOX_KEY_ALIAS` / `THANOX_KEY_PASSWORD`），发布工作流会解码成文件并用于签名。首次从"旧的、不同签名的包"迁移到固定 key 时，老设备需**卸载重装一次**（数据可用 App 内导出/导入迁移）。
>
> **热更新链路（对齐 notion-app-android）**：manifest/APK 走 **GitHub Release 资产**（`releases/latest/download/...`）；下载交给**系统 DownloadManager**（进程冻结/被杀不中断），流式 **SHA-256** 校验后落盘并发「更新就绪」通知；安装走 **FileProvider + 系统安装器**，未授权时引导「安装未知应用」、返回 App 自动续装。

### 应用管理（v0.2 / v0.6 / v0.7 / v0.8）
- 读取可启动应用列表，搜索、多选、全选/清空
- **压所选**：`cmd appops set <pkg> RUN_IN_BACKGROUND ignore` + `RUN_ANY_IN_BACKGROUND ignore` + `WAKE_LOCK ignore` + `am set-standby-bucket <pkg> restricted` + `am force-stop`
- **放所选**：恢复 `default` + 唤醒锁 `allow` + 待机桶 `active`
- **立即清理**：强停「压名单」内所有 App
- **应用详情页（v0.6/v0.7）**：点单个 App 进入，读回当前 AppOps/待机状态；**逐项独立开关**（后台运行/后台任意/唤醒锁/待机桶各一键切换）；快捷「压全部/放全部/强停/打开」。
- **停用 / 启用应用（组件级禁用，v0.7）**：`pm disable-user` 停用、`pm enable` 启用，带确认弹窗与系统关键应用保护名单。
- **冻结 / 解冻（v0.8）**：`pm suspend --user 0` 冻结、`pm unsuspend --user 0` 解冻，详情页显示当前冻结状态。
- 执行后端：Shizuku(shell) 优先、`su` 兜底（顶部与设置页显示状态）

### 自动化（v0.3）
- **锁屏延时清理**：前台服务监听息屏，息屏 N 分钟后强停「压名单」，亮屏取消（N 可调 1–60 分钟）
- **划卡即停**：轮询最近任务，压名单 App 从最近列表消失即 `force-stop`
- **压名单持久化**：SharedPreferences 保存

### 规则重放 / 迁移（v0.4）
- **开机自动重放**：开机 / 应用更新后自动恢复压名单的 AppOps+待机桶规则
- **导入 / 导出**：压名单 + 设置 + 场景一键导出 JSON / 粘贴导入（便于跨机迁移 58 个 appops）

### 场景 / 统计（v0.5 / v0.7）
- **场景 Profiles（v0.7 图形化）**：触发条件（灭屏 / 充电 / 指定前台 App）× 动作（压 / 放 / 强停）× 目标 App；创建/编辑时可「图形化选择 App」（列表勾选+搜索），点场景卡片可编辑。
- **运行记录**：清理、放行、场景触发等事件日志（环形缓冲，可清空）
- 底部导航：应用 / 自动化 / 记录 / 设置

## 技术栈
Kotlin + Jetpack Compose(Material3) + Shizuku API（root 兜底）+ 前台 Service + BroadcastReceiver + SharedPreferences(org.json)；GitHub Actions 构建。

## 构建
- 推送即触发 `.github/workflows/build.yml`，产物在该次 Actions 运行的 Artifacts（`thanox-debug-apk`）。
- 本地不构建。

## 说明
非 hook 实现，天然规避 Thanox 在 Android 16 上 `ParceledListSlice` 等框架 hook 崩溃；但因此不做“按触发源精细自启/唤醒锁名拦截/隐私伪装/推送代收”这类深度 hook 能力。
`划卡即停` 以「压名单」为监控范围：压名单内的 App 被划掉后强停，避免误杀任意后台应用。

## License
见 `LICENSE`。
