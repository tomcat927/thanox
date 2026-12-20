<!--
给 agent 的“当前任务状态指针”，由 handoff 技能维护。
规则：< 100 行 / < 8KB（按字节）；每次会话先读它，结束前更新它；细节放链接，不复制大文档。
完整历史进度日志已归档到 docs/progress-log.md（2026-12-13 之前 + 全部 completed 条目）。
真相优先级：运行中的代码/测试/Actions 结果 > git > docs > 本文件 > 更旧的交接。
-->

# NOW — Thanox 当前任务状态（会话先读这个，结束前更新它）

Last updated: 2026-12-20

## 目标与状态
逐项复刻官方 Thanox Pro（包名 `com.tomcat927.thanox.pro`，对照只读 clone 在 `C:\Users\admin\AppData\Local\Temp\opencode\thanox-op\ref\Thanox`），持续对齐官方页面/动作/设置项，红米真机取证后提交并更新 parity。
用户口径：**「继续复刻任务，不要再询问下一步」**。
当前状态：**进行中**；工作区干净；无功能性阻塞。

## 最近完成（2026-12-20）
- **Xposed 模块已启用（移动端 mobile-mcp 操作）**：LSPosed 管理器（`org.lsposed.manager`）→ 模块 → Thanox（`com.tomcat927.thanox.pro`）→ 启用模块；作用域勾选「系统框架 system」。重启后实测 `modules_config.db`：id 7445 `enabled=1`，scope=`system`+`com.tomcat927.thanox.pro`；LSPosed 日志 `[Thanox] hook loaded in android (pid=1788)`（system_server uid1000）并有 `[Thanox] sensor/serial call` 活动，开机稳定无 bootloop。执行后端已具备 system_server hook 能力；后续逐步把 shell 采集/动作迁到 hook（先迁 ProcManage 数据层）。注意：上次重装 APK 后出现过 `enabled=0`/scope 空，装新包后需复查并重启用。
- `863ab95`：**进程管理加载提速**——`ProcManage.load` 原每 pid 外部 `cat`/`grep` 循环（红米 ~830 进程实测 16.9s+18.7s）改单 shell 内建 `read/while`（0.01s+0.22s），真机 `perf_running.png` 加载秒开。LSPosed 模块仍 enabled=0（id7445）→ 执行后端仍 Shizuku/root，后续迁 system_server hook。
- `687fc23`~`f3920d3`：**UI 视觉/交互对齐官方 + 深色模式收尾**——`OfficialUi.kt` 官方浅/深色板与 `oxLight/oxDarkColorScheme` 接入 `MainActivity`；全页统一 `OxColors.background`+`OxMediumTopBar`+`OxCard`；旧 `Card`/硬编码浅色/`Button` 清退，首页环/图例/磁贴与 chip 深色可读；CI `50569648705`/`50570192858` success；bd6e7d6b 深色/弹窗取证 `dark_home3/dark_scene/dark_dialog/light_home_final.png`。
- `6050ba5`~`95b8699`：**打开其他应用全套对齐官方**——四态（允许/询问/拒绝/部分允许，`launch_other_app_options_*` 文案+图标色）、总开关 `openapp_enabled`（hook 关闭态不介入）、批量「全部允许/询问/拒绝」；`AllowListActivity`/`LaunchOtherAppRuleActivity` 对齐官方顶栏/行/弹窗（详见 progress-log）。真机取证（bd6e7d6b，`al16~al32.png`）：开关落盘 1/删、四态弹窗落盘 0/1/-1/2、部分允许→允许列表增/整行删/空、批量 217 包询问/拒绝/清零、规则页指南+显示+删除；测试文件已删、恢复 1/0、总开关关。
- `ad02706`：规则页对齐官方（详见 progress-log）。
- `7a57f98`：**隐私记录页**对齐 `CheatRecordViewerActivity`——`PrivacyRecords.kt`(cheat_log 读写/666/`setRecording`→`cheat_log_off`)、`CheatRecordsScreen.kt`(徽标/伪值/相对时间/清空)、伪装 hook 写日志、详情两伪装开关；取证 `pr9~pr15.png`。
- `601efa0`/`16cae1b`/`b699fc6`/`e708374`/`9cd0fcd`：启动图表页、任务清理设置页、自启详细记录页、唤醒锁拦截页对齐官方（详见 progress-log）。

## 更早完成（2026-12-19，细节见 progress-log）
`PermissionScreen` 时间线/筛选/清空(`8e93e27`)；应用详情 4 个 AppOps 开关(`ad93920`)；通知记录统计行可点(`2ecdec4`)；设置反馈弹窗(`61ecec8`)；详情 ⋮ 信息/卸载(`8a32bff`)。

## 进行中 / 阻塞
- 无代码半成品；已提交功能均红米验证并还原设备。
- **native `sensorservice` 拦截**：纯 Java LSPosed 不可行（需 Zygisk/native hook），存档 `docs/sensorservice-feasibility.md`；不要做深 hook（防 bootloop）。
- **情景 DSL**：固定事件枚举 + 自研表达式子集（`core/SceneFacts.kt`），非官方 JS 引擎；parity 🟡。
- **红米 LSPosed 模块状态**：已启用（id 7445 `enabled=1`，scope=`system`+`com.tomcat927.thanox.pro`，2026-12-20 重启后 `[Thanox] hook loaded in android`）；更改启用/作用域后须重启并核对日志与启动稳定。
- **微信代收/卡片模糊**：用户确认无需复刻；移花接木/乖巧/DOL/应用稳定性维护按「需 Xposed」禁用标注。

## 下一步（按顺序）
1. 后端迁移：把 Shizuku/root shell 的采数据与动作逐项迁到 Xposed system_server hook（先进程列表/内存/CPU，对齐官方快路径）；设置页「执行后端」显示 Xposed 状态。
2. 继续 UI 对齐：清理 ui 各文件未使用的旧 import（Card/CardDefaults/MaterialTheme）；对照 `docs/thanox-feature-parity.md` 未对齐/🟡 项继续功能复刻（候选：`CheatFieldSettingsActivity`、`BuildPropActivity` 等）→ 改代码 + push → CI → 真机取证 → 更新文档/parity。
3. 改动前先 `grep`/读现有文件，避免同名覆盖（教训：曾误覆盖 `LogsScreen.kt`）。
4. 文档更新后 `git add <仅本任务路径>` → `git diff --cached --check` → commit → push（`git ls-remote origin refs/heads/main` 与本地 HEAD 一致）。

## 关键决策 / 约定
- 只做真功能；做不到的在 UI 明确「需 Xposed/不支持」并禁用，不做假开关。
- 个人复刻版不做「捐赠」入口；官方 RSS/Telegram/Email 以 GitHub Issues + 复制诊断信息等价替代。
- 不本地构建：push `main` → GitHub Actions `build.yml` → artifact `thanox-debug-apk`。
- 新能力优先红米（测试机）验证；一加 Ace 3 Pro（主力机）不擅自动。
- 改完代码只用 `git add` 指定路径，禁止 `git add -A` / `git add .`。

## 开放问题
- 下一个对齐目标由 agent 按 parity 自行选择（用户要求不再询问）。

## 关键文件 / 链接
- 规则 `AGENTS.md`；清单/证据 `docs/thanox-feature-parity.md`；归档 `docs/progress-log.md`；回归 `docs/regression-checklist.md`；Xposed `docs/xposed-module.md`；sensorservice `docs/sensorservice-feasibility.md`。

## 如何验证（实操速查）
- CI：`git push origin main` → `gh run list --branch main --limit 1 --json databaseId,headSha` → `gh run watch <id> --exit-status --interval 15` → `gh run view <id> --json conclusion,status,headSha`（期望 `success` + 对应 headSha）。
- 取包安装：`gh run download <id> -n thanox-debug-apk -D C:\Users\admin\AppData\Local\Temp\opencode\thanox-apkNN`；`adb -s bd6e7d6b install -r <dir>\app-debug.apk`；`am start -n com.tomcat927.thanox.pro/.MainActivity`。
- Redmi Note 12 Turbo（marble，23049RAD8C，`bd6e7d6b`，Android 13，Magisk+LSPosed，测试机）：默认 `user_rotation=1`；竖屏取证前 `su -c "settings put system user_rotation 0; settings put system accelerometer_rotation 0"`，结束后恢复 `1/0`。截图存 `C:\Users\admin\AppData\Local\Temp\opencode\thanox-op\*.png`。
- 一加 Ace 3 Pro（2ef961c6，Android 16）——非必要不动。
- 本 App 红米 uid **10620**；prefs=`/data/data/com.tomcat927.thanox.pro/shared_prefs/thanox_prefs.xml`（10620:10620 / 660）。
- 坑：`su -c "a; b"` 会被拆分导致非 root → 多命令写脚本 push 到 `/data/local/tmp/x.sh` 再 `su -c "sh x.sh"`。
- 坑：红米 NMS 会重绑 `WeChatCollectorService` 拉起本 App，改 prefs 后必须立即 `am force-stop`。
- **坐标坑**：`adb screencap` 出的 PNG 是 1080x2400 设备坐标，但 read 到的缩略图宽约 463（比例≈2.33）；点击必须换算或直接用 `uiautomator dump` 的 bounds 中心。Compose Switch 无独立节点 → 按行右侧点击。
- 收尾：停悬浮服务、`show_current_activity=false`、恢复横屏、`git status --short` 空、远端 SHA 与本地一致。
