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
当前状态：**进行中**；代码最新 `16cae1b`（文档随之更新），工作区干净；无功能性阻塞。

## 最近完成（2026-12-20）
- `601efa0` + `16cae1b`(修清空分类反向)：**启动记录图表页**对齐官方 `ComposeStartChartActivity`——`StartChartScreen` 允许/阻止/合并三分类环形图(Canvas 手绘、中心总次数、点扇区命中该应用记录、点中心进全部记录)、图例(应用名+次数可点)、按分类清空(`StartRecords.clearOf` 保留另一类)、排除 android/systemui、最多 24 段；`StartRecords.counts()` 统计；入口=后台启动页顶栏 📊。真机取证（bd6e7d6b）：合并 15 次(微信5/123云盘4/支付宝3/钉钉3)、允许 6、阻止 9；点扇区→123云盘 4 条、点中心→全部 10 条；允许分类清空后 `allow=0/block=10`。截图 `sc13.png`~`sc18.png`。
- `b699fc6`：**任务清理设置页**对齐官方 `CleanTaskRemovalSettingsActivity`——`TaskClean.kt`(三开关 + notifApps/audioApps/vpnApps 检测)、`TaskCleanSettingsScreen.kt`(策略三开关+实时命中数)；`CleanupService` 划卡强停按 `TaskClean.skipped()` 跳过；入口=任务清理页顶栏「⚙ 设置」+设置「功能入口」。真机取证：显示「3 个应用在通知栏」「1 个 VPN 应用」，三开关落盘 `clean_skip_notif/audio/vpn=true`。
- `e708374`：**自启详细记录页**对齐官方 `DetailedStartRecordsActivity`——`StartRecords.kt`(读取/清空 `start_log`)、`StartRecordsScreen.kt`(允许/阻止双 chip 多选筛选 + 方法/来源/时间 + 点条目详情弹窗 + 清空 + 目标应用过滤)、`ProcStartObserver` 落盘 `start_log`（`时间|allow/block|pkg|method|starter`，60s 去重、200KB 滚动）；「尽力省电」真暂停记录（写 `start_log_off`）；入口=后台启动页顶栏、应用行、应用详情、设置。
  - 真机取证（Redmi Note 12 Turbo `bd6e7d6b` 重新上线）：页面空态提示「暂无记录」；写入 5 条样例后刷新 → 5 条记录（微信/钉钉，允许绿/阻止红、方法、来源、时间）；关「允许」→ 3 条阻止、关「阻止」→「请至少勾选」提示；只勾「允许」→ 2 条；点微信条目→详情弹窗（结果/时间/方法/来源/包名/记录文件）。截图 `sr5.png`/`sr8.png`/`sr9.png`/`sr10.png`/`sr11.png`/`sr13.png`。已删测试 `start_log` 并恢复 `user_rotation 1`。
- `9cd0fcd`：`WakeLockScreen` 对齐官方 `WakeLockBlockerScreen`——总开关(`wakelock_enabled`)+实验性警告+应用集下拉(三方/系统/全部)+「只看持有中」+按应用展开真实 tag 列表(逐条勾选/「持有中」徽标/全部拦截·全部放行)；`WakeLocks.kt` 解析 `dumpsys power`(持有中) + `dumpsys batterystats` 历史；`HookEntry.WakelockBlockHook` 支持 `pkg#tag` tag 级拦截 + 总开关。真机取证见截图 `wl_scr5~8.png`（Redmi Note 7 `ad0061c`）。

## 更早完成（2026-12-19，见 progress-log 细节）
`PermissionScreen` 时间线/按应用切换+筛选+清空(`8e93e27`)；应用详情补 4 个 AppOps 开关(`ad93920`)；通知记录统计行可点跳筛选(`2ecdec4`)；设置反馈弹窗(`61ecec8`)；应用详情 ⋮ 系统应用信息/卸载(`8a32bff`)。

## 进行中 / 阻塞
- 无代码半成品；所有已提交功能均已红米验证并还原设备。
- **native `sensorservice` 拦截**：评估为纯 Java LSPosed 不可行（需 Zygisk/native inline hook，属独立工程），已存档 `docs/sensorservice-feasibility.md`；不要直接做深 hook（防 bootloop）。
- **情景 DSL**：仍是固定事件枚举 + 自研表达式子集（`&&`/`||`/`!` + facts，`core/SceneFacts.kt`），非官方完整 JS 引擎；parity 标 🟡。
- **红米 LSPosed 模块状态**：重装后新条目 `mid=7445 enabled=0`、scope 为空 → hook 类功能默认未激活；未获授权不要改动启用/作用域。
- **微信代收/卡片模糊**：用户确认无需复刻、不计入范围；移花接木/乖巧/DOL/应用稳定性维护按「需 Xposed」禁用标注。

## 下一步（按顺序）
1. 从 `docs/thanox-feature-parity.md` 未对齐/🟡 项挑下一项（官方 Activity 列表参考：`CheatRecordViewerActivity` 隐匿记录、`CheatFieldSettingsActivity` 伪装字段设置、`BuildPropActivity`、`LaunchOtherAppDenyActivity/AllowListActivity` 等）→ 改代码 + push → CI → 红米取证 → 更新文档/parity。
2. 每次改动前先 `grep`/读现有文件，**避免同名覆盖**（教训：曾误覆盖已存在的 `LogsScreen.kt`，`9715f44` 才修复）。
3. 文档更新后 `git add <仅本任务路径>` → `git diff --cached --check` → commit → push（SSH 偶发瞬断，重试直到 `git ls-remote origin refs/heads/main` 与本地 HEAD 一致）。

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
- 红米 Note 12 Turbo（序列号 `bd6e7d6b`，型号 23049RAD8C，Android 13，Magisk+LSPosed，测试机）：**默认横屏** `user_rotation=1`；用 mobile-mcp 按坐标点击前先 `adb -s bd6e7d6b shell su -c "settings put system user_rotation 0; settings put system accelerometer_rotation 0"`，取证后恢复 `user_rotation 1; accelerometer_rotation 0`。截图存 `C:\Users\admin\AppData\Local\Temp\opencode\thanox-op\*.png`。
- 一加 Ace 3 Pro（序列号 `2ef961c6`，Android 16，APatch root + Vector 2.2，主力机）——非必要不动。
- 本 App 红米 uid **10620**；prefs=`/data/data/com.tomcat927.thanox.pro/shared_prefs/thanox_prefs.xml`（属主 10620:10620 / chmod 660 / restorecon）。当前 `show_current_activity=false`、悬浮服务已停。
- 坑：`su -c "a; b"` 会被拆分导致非 root → 多命令写脚本 push 到 `/data/local/tmp/x.sh` 再 `su -c "sh /data/local/tmp/x.sh"`。
- 坑：红米 NMS 会重绑 `WeChatCollectorService` 自动拉起本 App，`sed` 改 prefs 后必须**立即** `am force-stop com.tomcat927.thanox.pro`，否则内存旧值会被写回覆盖。
- mobile-mcp：传 `device:"bd6e7d6b"`；`mobile_list_elements_on_screen` 读控件树（Compose Switch 无独立节点 → 行右侧 x≈960 点击）；`mobile_save_screenshot` 保存截图并用 read 看图。
- 验证完收尾：停悬浮服务、`show_current_activity=false`、恢复横屏、`git status --short` 空、远端 SHA 与本地一致。
