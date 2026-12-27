# Thanox (MyThanox)

个人版的 Android 后台/进程管理工具（自用），参考官方 Thanox，采用**与官方同构的两层架构**：**App 层**只做 UI；核心后台管控由运行在 **system_server 的 Xposed 模块**完成——模块通过注册 Binder 服务 `thanox_xposed`，在系统进程内执行 AppOps、强停、冻结、停用、待机桶、进程/`dumpsys`、文件等操作，并承担自启拦截、应用锁、通知亮屏、唤醒锁拦截、权限提醒、隐私记录、隐藏应用等 hook 能力。**需安装 Xposed 框架（LSPosed / Vector）并启用本模块。**

> 仅 Android 构建由 GitHub Actions 完成；本仓库不要求在本地搭建 Android 环境。

## 环境要求 / 运行方式
- **必需：Xposed 框架**。安装 LSPosed / Vector，在管理器里**启用本模块**，作用域至少勾选「系统框架(system)」（需隐匿等按应用生效的能力时再勾目标应用），更新模块后重启生效。**未启用模块时，所有后台管控（AppOps/强停/冻结/停用/待机桶/进程等）都不生效**（更新检查、应用列表浏览等非管控功能仍可用）。
- **执行后端**：核心操作一律经模块在 **system_server** 内执行（Binder 服务 `thanox_xposed`）；`AppOps` / `Rules` / `CleanupService` 等均走该通道，**不依赖 root/Shizuku 命令**。
- **Shizuku / root**：历史保留项，**当前版本未接入实际执行路径**；设置页只用它做「后端状态」降级显示（正常工作时应显示 **Xposed hook**）。
- **系统**：Android（`minSdk 26` / `targetSdk 35`）。

## 范围说明（对外口径）
- **目标**：参考官方 Thanox Pro，复刻个人版（自用）；按页面/功能逐项对齐。
- **微信代收、卡片模糊：无需复刻开发，不在范围**（用户决定）。现有 NotificationListener 降级实现/磁贴仅作参考，**不计入对齐目标**；真实 `com.tencent.mm` 来源捕获与系统 Recents 模糊也不再作为完成条件。
- **应用锁：不需要（继续）开发/迭代，不在投入范围**（用户决定 2026-12-22）。现有实现（`LockActivity` PIN/系统锁屏验证 + Xposed 冷启动拦截 + 锁屏/任务移除/应用切换三档重新验证 + 解锁历史）**保留可用、不删除**，但不再作为对齐目标继续投入开发。
- **最近打开的应用：降级占位实现，暂不继续开发**（用户决定 2026-12-26）。官方通过 system_server 侧 RecentTasks hook 持久记录启动/移除历史；本版引擎无独立 recent 读取 op，`getLastRecentUsedPackages` 用**当前运行进程按已运行时长升序**近似（`P1IThanosBridge.kt` 注释已声明占位），后台被清干净时列表自然为空。真实 recency 需在 Xposed 模块加 task 记录 op，投入大收益低，**暂不对齐**。
- **设置页开发者开关「显示当前活动」「流量详情」：后端未实现，暂不开发**（用户决定 2026-12-26）。两开关分别走 `activityStackSupervisor.n` / `activityManager.n`（`IActivityManager.Default()` / `IActivityStackSupervisor.Default()` 桩未覆写，getter 恒 false、setter no-op），点开关立即弹回 false。官方实现：①显示当前活动 = system_server hook ActivityStackSupervisor + 悬浮窗显示前台 Activity 类名（纯开发者调试工具）；②流量详情 = hook 网络统计在进程页显示实时/累计流量（Android 系统设置已有同类）。均无后台管控价值，**不对齐**。
- **达成度（"排除微信代收"口径，粗略估计、非精确度量）**：主页面视觉 ≈90%；真实功能（system_server Xposed hook）≈85%；若把微信代收等专有/Xposed 依赖项也计入，则总体 <90%。
- **能力边界**：可实现的用 system_server 的 Xposed hook（+ 系统命令/接口）做成真功能；依赖专有接口/更深 hook 的（如 移花接木、乖巧模式）在 UI 明确标注「不支持」，**不做假开关**。
- **明确按「不做等价/降级」处理、不计入完成度分母的项**：①`打开其他应用`跨应用启动控制——system_server hook 只能同步拦截，无系统级悬浮「询问」窗，本版为「询问=阻止」降级；②`经典双开`——官方为 InfiniteZ 专有系统分身，本版为跳系统双开设置降级入口；③`情景模式`——官方为 JSON + `condition` DSL 脚本（需内嵌 JS 引擎与全套 fact/API），本版为固定事件枚举降级（另有 JSON/脚本高级入口）；④`微信代收`、`卡片模糊`——用户确认无需复刻。
- **管控模型（自 v0.12 起为白名单(allow)模型）**：后台运行 = 加入白名单免清理；一键加速 / 锁屏清理 = 清理**全部后台第三方**、白名单/protect 豁免；划卡即停 = 独立「任务清理名单」；后台自启 = 禁止自启黑名单（`autostart_block`，Xposed 真拦截，默认允许 / 加入即禁止）。详见下文「核心功能」。
- 逐项对齐清单与证据见 [`docs/thanox-feature-parity.md`](docs/thanox-feature-parity.md) 与 [`docs/xposed-module.md`](docs/xposed-module.md)。

## 版本与更新

> **版本号**：`versionCode` 由构建自动生成 ——「自 2020-01-01 UTC 起的分钟数」，单调递增，不再手写成常量（历史上写死 `12` 会导致新包也是 12，`12 > 12` 恒为 false，从而永远「已是最新」）。`versionName` 默认取构建日期（如 `2026.12.21`）。CI/发布可用 `-PthanoxVersionCode` / `-PthanoxVersionName` 或环境变量 `THANOX_VERSION_CODE` / `THANOX_VERSION_NAME` 覆盖。
>
> **发布（热更新来源）**：`.github/workflows/release.yml` 在**打 `v*` tag（或手动 dispatch）**时构建 release APK，生成 `latest.json`（其 `version_code` 与 APK 内版本号一致），并发布 GitHub Release（资产 `app-release.apk` + `latest.json`）。App 通过 `releases/latest/download/latest.json` 检测更新。日常 push 到 `main` 只走 `build.yml` 产出 artifact，不产生 Release。发版步骤：`git tag v2026.12.21 && git push origin v2026.12.21`。
>
> **签名一致性（重要）**：更新是覆盖安装，Release APK 必须与手机上已装版本使用**同一签名证书**，否则下载校验通过后仍会 `INSTALL_FAILED_UPDATE_INCOMPATIBLE`。**GitHub Actions 的 debug 签名每次构建都不同**（实测两次 CI 包签名 `ba3bdef9` ≠ `c7e3ba06`），只能用于签名校验被绕过的设备（如 APatch+Vector），**普通手机不能用 debug 包互相覆盖**。正确做法：把固定 keystore 以 base64 存入仓库 Secret `THANOX_KEYSTORE_B64`（外加 `THANOX_KEYSTORE_PASSWORD` / `THANOX_KEY_ALIAS` / `THANOX_KEY_PASSWORD`），发布工作流会解码成文件并用于签名。首次从「旧的、不同签名的包」迁移到固定 key 时，老设备需**卸载重装一次**（可用 `pm uninstall -k` 保留数据与 UID 后重装，数据不丢）。
>
> **热更新链路（对齐 notion-app-android）**：manifest/APK 走 **GitHub Release 资产**（`releases/latest/download/...`）；下载交给**系统 DownloadManager**（进程冻结/被杀不中断），流式 **SHA-256** 校验后落盘并发「更新就绪」通知；安装走 **FileProvider + 系统安装器**，未授权时引导「安装未知应用」、返回 App 自动续装。

## 核心功能（白名单模型）

### 后台管控
- **白名单（允许后台）**：把 App 加入白名单 → 设 `RUN_IN_BACKGROUND` / `RUN_ANY_IN_BACKGROUND` / `WAKE_LOCK` 为 `allow`、待机桶 `active`；清理与冻结时**豁免白名单**。
- **后台保护（protect）**：独立的保护名单，清理/冻结时额外豁免。
- **任务清理名单（task_clean）**：划卡即停监控的名单。
- **后台自启黑名单（autostart_block）**：Xposed 真拦截，默认允许 / 加入即禁止（按启动动作、按调用方分别配置，`start_block_actions` / `start_block_callers`）。
- **后台限制（bg_restrict）**：Xposed 侧限制后台。

### 一键加速 / 锁屏清理
- **一键加速 / 立即清理**：强停**全部有进程的第三方后台 App**；豁免自身、白名单、protect、当前输入法、桌面；按「后台运行策略」可选保留：前台应用 / 有通知应用 / 最近任务里的应用 / 正在播放音频的应用（`run_keep_*`）。
- **锁屏延时清理**：前台服务监听息屏，息屏 N 分钟（1–60 可调）后清理全部后台第三方（白名单豁免），亮屏取消。
- **锁屏停止名单（lock_kill）**：固定延时后对指定应用**额外强制 stop**。
- **划卡即停**：对「任务清理名单」生效；作用域 `swipe_kill_scope` = `watch`（仅该名单，默认）/ `global`（全部应用）。

### 智能冻结
- `pm suspend` / `pm disable-user` 冻结、`pm unsuspend` / `pm enable` 解冻（冻结方式可选）；可选**一键加速时冻结**、**锁屏后延时冻结**、**划卡冻结**；解冻/冻结 Toast 提示。冻结同样受白名单/输入法/桌面保护。

### 场景 / 统计
- **场景 Profiles（图形化 + JSON/脚本高级）**：触发条件（灭屏 / 亮屏 / 充电 / 解锁 / 指定前台应用，可叠加 `condition`）× 动作（清理后台 / 允许后台 / 任务清理 / 冻结 / 隐藏 / 压制 / 禁止自启 / 应用锁 / 禁止唤醒锁 / 通知亮屏 / 后台保护）× 目标 App；创建/编辑时图形化勾选+搜索，另有 JSON 与脚本入口。
- **运行记录**：清理、放行、场景触发等事件日志（环形缓冲，可清空）；**启动记录与图表**（自启来源/统计）。

### 隐私与安全
- **应用锁**：PIN 或系统验证；可选按屏/按任务移除/应用切换时重锁，并记录历史。
- **权限管理 / 隐私记录**：权限提醒（`perm_notify`）+ 隐私访问日志。
- **唤醒锁拦截**：唤醒锁拦截名单（`wakelock_block`）。
- **通知中心 / 记录**：通知亮屏（`notif_wake`）、通知记录（logger）。
- **隐藏应用（隐匿）**：`hide_apps`。
- **关闭传感器**：功能开关（可行性视机型，见 [`docs/sensorservice-feasibility.md`](docs/sensorservice-feasibility.md)）。

### 应用与规则
- **应用列表**：读取可启动应用，搜索、多选、应用集（AppSets 预设分组）。
- **应用详情页**：读回当前 AppOps / 待机 / 冻结状态；后台运行、后台任意、唤醒锁、待机桶逐项独立开关；快捷「强停 / 打开」。
- **组件管理**：`pm disable-user` 停用组件 / `pm enable` 启用，带确认弹窗与系统关键应用保护名单。
- **双开**：跳系统双开设置（降级入口）；克隆双开标记「不支持」。
- **打开其他应用**：跨应用启动控制，本版为「询问=阻止」降级。
- **自启规则**：启动拦截动作 / 调用方配置。
- **备份 / 导入**：各名单 + 设置 + 场景一键导出 JSON / 粘贴导入（便于跨机迁移），支持官方配置导入。
- **更新**：GitHub Release + 系统 DownloadManager 下载 + SHA-256 校验 + FileProvider 安装（见「版本与更新」）。

## 技术栈
Kotlin + Jetpack Compose（Material3，`compose-bom 2024.09.03`）+ **system_server Xposed 模块**（LSPosed / Vector，核心执行后端，Binder `thanox_xposed`）+ 前台 Service + BroadcastReceiver + SharedPreferences(org.json)；Shizuku API `13.1.5` 仅保留用于后端状态展示；GitHub Actions 构建。

## 构建
- 推送 `main` 触发 `.github/workflows/build.yml`，Artifacts 产出 `thanox-release-apk`（release，带固定签名）。debug 产物已停用（`assembleDebug` 步骤已从 `build.yml` 移除，统一用 release 包验证/交付）。
- 打 `v*` tag 或手动 dispatch 触发 `.github/workflows/release.yml`：构建 release APK + `latest.json` 并发布 GitHub Release（`app-release.apk` + `latest.json`）。
- 本地不构建。

## 说明
- **与官方同构的两层架构**：App 层只做 UI；后台管控与 hook 能力均由 system_server 的 Xposed 模块（LSPosed / Vector）执行，通过 Binder 服务 `thanox_xposed` 完成 AppOps/强停/冻结/停用/待机桶/进程等操作，以及自启拦截、应用锁、通知亮屏、唤醒锁拦截、权限提醒、隐私记录、隐藏应用等。**本版以 Xposed 模块为唯一执行后端**（Shizuku/root 命令后端为历史保留、当前未接入执行）。深度专有能力（移花接木、乖巧模式等）不做，UI 明确标注「不支持」。
- **以白名单为核心**：清理/冻结默认作用于**全部后台第三方**、白名单/protect/输入法/桌面豁免；划卡以**任务清理名单**为范围，避免误杀任意后台应用。
- **官方源码参考副本（固定路径）**：`C:\data\vscode\android\Thanox-upstream`（`https://github.com/Tornaco/Thanox`，tag **v8.4**，commit `51e9419`，`--depth 1`，与真机官方 8.4-row 对应）。仅作对照阅读，**不要 clone 到临时目录**；换版本：`git -C C:\data\vscode\android\Thanox-upstream fetch --depth 1 origin tag vX.Y && git -C C:\data\vscode\android\Thanox-upstream checkout vX.Y`。UI/文案以真机 APK 实测为准，源码用于交叉验证。

## License
见 `LICENSE`。
