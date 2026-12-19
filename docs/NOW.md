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
- `ad02706`：**打开其他应用「规则」页**对齐官方 `LaunchOtherAppRuleActivity`——`LaunchRules.kt`(官方规则语法 `MODE 启动者 目标`、`*` 通配、DENY>ASK>ALLOW + 具体度取舍、级联查询模式、落盘 `openapp_rules`/`openapp_rules_cascade`)、`LaunchRulesScreen.kt`(级联开关+官方摘要、规则列表带模式色标、＋新增与语法校验、删除)；`OpenAppAskHook` 改为按规则判定并兼容单应用询问名单（ASK 无浮窗按阻止记录）。真机取证（bd6e7d6b）：级联开关→文件内容 `1` 且摘要出现；界面新增规则→文件出现该行、删除→该行消失；root 写 3 条→列表 3 条且色标正确。截图 `lr19.png`/`lr20.png`/`lr23.png`。测试数据已删、`user_rotation` 已恢复。
- `7a57f98`：**隐私记录页**对齐官方 `CheatRecordViewerActivity`——`PrivacyRecords.kt`(cheat_log 读写 + `ensure()` 建 **666** 文件 + `setRecording` 写 `cheat_log_off`)、`CheatRecordsScreen.kt`(应用/字段徽标/伪值/相对时间/清空/空态，无总开关无筛选、行不可点)；三个伪装 hook 命中写 `CheatLog`；补齐应用详情「伪装 Android ID」「伪装设备序列号」真开关；尽力省电同时暂停隐私记录。真机取证（bd6e7d6b）：进页面 `cheat_log` 自动建为 `-rw-rw-rw-`；6 条种子渲染正确、计数 6；清空→文件 0 字节、页面「已清空/0 条」；尽力省电开→`cheat_log_off`+`start_log_off` 出现，关→均消失。截图 `pr9.png`~`pr15.png`。
- `601efa0` + `16cae1b`(修清空分类反向)：**启动记录图表页**对齐官方 `ComposeStartChartActivity`——`StartChartScreen` 允许/阻止/合并三分类环形图(Canvas、中心总次数、点扇区→该应用记录、点中心→全部记录)、图例可点、按分类清空(`StartRecords.clearOf`)、排除 android/systemui、最多 24 段；入口=后台启动页顶栏 📊。真机取证：合并 15 次/允许 6/阻止 9；点扇区→123云盘 4 条、点中心→10 条；清空允许后 `allow=0/block=10`。截图 `sc13.png`~`sc18.png`。
- `b699fc6`：**任务清理设置页**对齐官方 `CleanTaskRemovalSettingsActivity`——`TaskClean.kt`(三开关 + notifApps/audioApps/vpnApps)、`TaskCleanSettingsScreen.kt`；`CleanupService` 划卡强停按 `TaskClean.skipped()` 跳过；入口=任务清理页顶栏「⚙ 设置」+设置功能入口。真机取证：「3 个应用在通知栏」「1 个 VPN 应用」，三开关落盘 `clean_skip_*=true`（已还原）。
- `e708374`：**自启详细记录页**对齐官方 `DetailedStartRecordsActivity`——`StartRecords.kt`、`StartRecordsScreen.kt`(允许/阻止双 chip + 方法/来源/时间 + 点条目详情弹窗 + 清空 + 目标应用过滤)、`ProcStartObserver` 落盘 `start_log`(60s 去重、200KB 滚动)；尽力省电暂停（`start_log_off`）；入口=后台启动页顶栏/应用行/应用详情/设置。真机取证：5 条样例渲染、chip 筛选、详情弹窗（`sr5~13.png`）。
- `9cd0fcd`：`WakeLockScreen` 对齐官方 `WakeLockBlockerScreen`——总开关(`wakelock_enabled`)+应用集下拉+「只看持有中」+按应用展开真实 tag(逐条勾选/全部拦截·放行)；`Wakelocks.kt` 解析 `dumpsys power`/`batterystats`；`WakelockBlockHook` 支持 `pkg#tag`；真机取证（Redmi Note 7 `ad0061c`，`wl_scr5~8.png`）。

## 更早完成（2026-12-19，细节见 progress-log）
`PermissionScreen` 时间线/筛选/清空(`8e93e27`)；应用详情 4 个 AppOps 开关(`ad93920`)；通知记录统计行可点(`2ecdec4`)；设置反馈弹窗(`61ecec8`)；详情 ⋮ 信息/卸载(`8a32bff`)。

## 进行中 / 阻塞
- 无代码半成品；已提交功能均红米验证并还原设备。
- **native `sensorservice` 拦截**：纯 Java LSPosed 不可行（需 Zygisk/native hook），存档 `docs/sensorservice-feasibility.md`；不要做深 hook（防 bootloop）。
- **情景 DSL**：固定事件枚举 + 自研表达式子集（`core/SceneFacts.kt`），非官方 JS 引擎；parity 🟡。
- **红米 LSPosed 模块状态**：重装后 `mid=7445 enabled=0`、scope 为空 → hook 类功能默认未激活；未获授权不要改启用/作用域。
- **微信代收/卡片模糊**：用户确认无需复刻；移花接木/乖巧/DOL/应用稳定性维护按「需 Xposed」禁用标注。

## 下一步（按顺序）
1. 从 `docs/thanox-feature-parity.md` 未对齐/🟡 项挑下一项（官方 Activity 列表参考：`CheatRecordViewerActivity` 隐匿记录、`CheatFieldSettingsActivity` 伪装字段设置、`BuildPropActivity`、`LaunchOtherAppDenyActivity/AllowListActivity` 等）→ 改代码 + push → CI → 红米取证 → 更新文档/parity。
2. 改动前先 `grep`/读现有文件，避免同名覆盖（教训：曾误覆盖 `LogsScreen.kt`，`9715f44` 修复）。
3. 文档更新后 `git add <仅本任务路径>` → `git diff --cached --check` → commit → push（`git ls-remote origin refs/heads/main` 与本地 HEAD 一致）。

## 关键决策 / 约定
- 只做真功能；做不到的在 UI 明确「需 Xposed/不支持」并禁用，不做假开关。
- 个人复刻版不做「捐赠」入口；官方 RSS/Telegram/Email 以 GitHub Issues + 复制诊断信息等价替代。
- 不本地构建：push `main` → GitHub Actions `build.yml` → artifact `thanox-debug-apk`。
- 新能力优先红米（测试机）验证；一加 Ace 3 Pro（主力机）不擅自动。
- 改完代码只用 `git add` 指定路径，禁止 `git add -A` / `git add .`。

## 开放问题
- 下一个对齐目标由 agent 按 parity 自行选择（用户要求不再询问）。

## 关键文件 / 链接
- 规则：`AGENTS.md`
- 对齐清单/证据：`docs/thanox-feature-parity.md`
- 完整历史进度日志（归档）：`docs/progress-log.md`
- 回归验收：`docs/regression-checklist.md`
- Xposed 设计：`docs/xposed-module.md`
- sensorservice 可行性：`docs/sensorservice-feasibility.md`

## 如何验证（实操速查）
- CI：`git push origin main` → `gh run list --branch main --limit 1 --json databaseId,headSha` → `gh run watch <id> --exit-status --interval 15` → `gh run view <id> --json conclusion,status,headSha`（期望 `success` + 对应 headSha）。
- 取包安装：`gh run download <id> -n thanox-debug-apk -D C:\Users\admin\AppData\Local\Temp\opencode\thanox-apkNN`；`adb -s bd6e7d6b install -r <dir>\app-debug.apk`；`adb -s bd6e7d6b shell am start -n com.tomcat927.thanox.pro/.MainActivity`。
- 红米 Note 12 Turbo（marble，23049RAD8C，`bd6e7d6b`，Android 13，Magisk+LSPosed，测试机）：默认 `user_rotation=1`；需要竖屏点击前 `su -c "settings put system user_rotation 0; settings put system accelerometer_rotation 0"`，取证后恢复 `1/0`。截图存 `C:\Users\admin\AppData\Local\Temp\opencode\thanox-op\*.png`。
- 一加 Ace 3 Pro（2ef961c6，Android 16）——非必要不动。
- 本 App 红米 uid **10620**；prefs=`/data/data/com.tomcat927.thanox.pro/shared_prefs/thanox_prefs.xml`（属主 10620:10620 / chmod 660）。当前 `show_current_activity=false`、悬浮服务已停。
- 坑：`su -c "a; b"` 会被拆分导致非 root → 多命令写脚本 push 到 `/data/local/tmp/x.sh` 再 `su -c "sh /data/local/tmp/x.sh"`。
- 坑：红米 NMS 会重绑 `WeChatCollectorService` 自动拉起本 App，`sed` 改 prefs 后必须**立即** `am force-stop com.tomcat927.thanox.pro`，否则内存旧值会被写回覆盖。
- mobile-mcp：传 `device:"bd6e7d6b"`；`mobile_list_elements_on_screen` 读控件树（Compose Switch 无独立节点 → 行右侧 x≈960 点击）；`mobile_save_screenshot` 保存截图并用 read 看图。
- 验证完收尾：停悬浮服务、`show_current_activity=false`、恢复横屏、`git status --short` 空、远端 SHA 与本地一致。
