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
- **纯 Xposed 通道打通（进程管理已切 hook，无 root/Shizuku）**：`XposedServer.kt` 在 system_server 采 `/proc`，hook `ActivityManagerService.onTransact` 自定义 code（0x54484E58）；app `core/Xposed.kt` 反射 `ServiceManager.getService("activity")` + `Parcel.transact`（同官方 Thanox binder 架构）。真机 bd6e7d6b：日志 `binder req op=proc`/`proc count=857`，进程管理显示真实标签、运行中 22，设置页后端显示 `Xposed hook`。动作 op `forcestop`/`appops`/`suspend`/`unsuspend`/`disable`/`enable`/`standby` 均已接：真机 `op=forcestop` 进程消失、`op=appops` CAMERA=ignore、`op=suspend` suspended=true→false、`op=disable` enabled=3→0、`op=standby` 强制 bucket 45↔10（以 shell uid 调 UsageStatsManager，与 `am set-standby-bucket` 等效）。
- **环境结论（勿再踩）**：本机 app 的 ActivityManager/PackageManager/AppOps/广播/startActivity/剪贴板调用不进入 system_server；各进程文件系统为隔离快照（文件邮箱/MemoryInfo 捎带均不可用）；唯一可靠通道是 Binder 自定义 transaction。
- **本轮续迁**：名单目录迁到 `/data/system/thanox_x`（system_server 自建，system:system），启动时从旧 `thanox` 复制名单；`filewrite/filedel` 真机已由 binder 完成（`cheat_log_off` 为 system 所有，日志 `op=filewrite`/`op=filedel`）；Rules/CleanupService/PrivacyRecords/WakeLocks 均 binder 优先；新增 `dumpsys` op（system_server 内 IBinder.dump 管道，不启 shell），Recents 真机验证 `dumpsys activity len=10932`；`ifw` op 规则文件（owner system，日志 ifw write/del）；场景名单/三方包/AppOps 读取改 binder（appopsget×11、standbyget×1 真机日志）；Rules/Cleanup/Proc 无 Shell(xp=36185)；Backup/LaunchRules/Recovery 文件读写 binder 优先（openapp_enabled owner system；关闭删除）。
- `863ab95`：**进程管理加载提速**——`ProcManage.load` 每 pid 外部 `cat`/`grep` 改单 shell 内建 `read/while`（红米 ~830 进程 16.9s+18.7s→0.01s+0.22s），真机加载秒开。
- `687fc23`~`f3920d3`：**UI 视觉/交互对齐官方 + 深色模式**——`OfficialUi.kt` 官方浅/深色板接入 `MainActivity`，全页统一官方组件，旧 Card/硬编码色清退；CI success；真机深色取证。
- `6050ba5`~`95b8699`：**打开其他应用四态/总开关/批量操作、AllowList 与规则页对齐官方**；真机取证批量询问/拒绝与规则增删，测试后已还原。
- `ad02706`：规则页对齐官方（详见 progress-log）。
- `7a57f98`：隐私记录页对齐官方（`PrivacyRecords`/`CheatRecordsScreen`：徽标、相对时间、清空、伪装开关）。
- `601efa0`/`16cae1b`/`b699fc6`/`e708374`/`9cd0fcd`：启动图表页、任务清理设置页、自启详细记录页、唤醒锁拦截页对齐官方（详见 progress-log）。

## 更早完成
细节见 `docs/progress-log.md`（2026-12-19 及之前已完成项全部归档）。

## 进行中 / 阻塞
- 无代码半成品；已提交功能均红米验证并还原设备。
- **native `sensorservice` 拦截**：纯 Java LSPosed 不可行（需 Zygisk/native hook），存档 `docs/sensorservice-feasibility.md`；不要做深 hook（防 bootloop）。
- **情景 DSL**：固定事件枚举 + 自研表达式子集（`core/SceneFacts.kt`），非官方 JS 引擎；parity 🟡。
- **红米 LSPosed 模块状态**：已启用（id 7445 `enabled=1`，scope=`system`+`com.tomcat927.thanox.pro`，2026-12-20 重启后 `[Thanox] hook loaded in android`）；更改启用/作用域后须重启并核对日志与启动稳定。
- **微信代收/卡片模糊**：用户确认无需复刻；移花接木/乖巧/DOL/应用稳定性维护按「需 Xposed」禁用标注。

## 下一步（按顺序）
1. 后端迁移（进行中）：进程管理数据 + `forcestop`/`appops` 动作已走 Xposed binder；继续迁 `freeze/suspend`、`standby bucket` 及其余 `Shell.exec`/`Shell.runSu` 调用点，失败才回退 shell。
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
