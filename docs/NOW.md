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
- `11b33c9`~`f484185`：**UI 视觉与交互对齐官方（用户口径：先 UI 和交互对齐）**——新增 `OfficialUi.kt`（官方 `Colors.kt` 色板 `OxColors` 浅/深、官方 `oxLightColorScheme`/`oxDarkColorScheme` 已接 `MainActivity`、`OxCard`/`OxLargeTopBar`/`OxMediumTopBar`/`OxTopIconButton`/`OxSwitchBar` 等原子件）；首页按官方 360x800 截图逐项像素调（bg #F5F5F5、卡 #FEFEFE、CPU 环与双环、磁贴、运行胶囊、标题 28sp、卡间距 22dp）；设置/查看全部应用/打开其他应用/进程管理/开关列表页/最近应用/智能冻结与一键加速/启动规则/允许列表/应用集/应用信息/任务清理设置/情景模式/唤醒锁/权限管理/通知记录/启动与隐私记录/应用锁历史/组件管理/功能开关/经典双开/微信代收/恢复工具/菜单/不支持页逐一改 `OxColors.background`+`OxMediumTopBar`+`OxCard`+列表 38dp 图标 16sp/12sp 文案；全 ui 目录旧 `MaterialTheme.colorScheme.*` 换 `OxColors.*`。CI `50560961143` success，真机 bd6e7d6b 取证 `now_home4.png`/`now_menu.png`(设置)/`now_freeze.png`/`now_recent.png`。
- `6050ba5`~`95b8699`：**打开其他应用全套对齐官方**——四态（允许/询问/拒绝/部分允许，`launch_other_app_options_*` 文案+图标色）、总开关 `openapp_enabled`（hook 关闭态不介入）、批量「全部 始终允许/全部 询问/全部 拒绝」（单次落盘，修 217 包逐包 shell 卡顿）；`AllowListActivity` 对齐（顶栏 32dp 图标+应用名+＋、行 min 68dp/42dp 图标、整行点击移除、去多余说明/计数、过滤系统受保护应用）；`LaunchOtherAppRuleActivity` 对齐（顶栏「指南」、纯文本行+删除图标、去色标/计数/空态、级联开关读文件与 hook 同源）。真机取证（bd6e7d6b，`al16~al32.png`）：开关落盘 1/删、四态弹窗落盘 0/1/-1/2、部分允许→允许列表增/整行删/空、批量 217 包询问/拒绝/清零、规则页指南+显示+删除；测试文件已删、恢复 1/0、总开关关。
- `ad02706`：**规则页**对齐官方——`LaunchRules.kt`（`MODE 启动者 目标`、`*` 通配、DENY>ASK>ALLOW 具体度优先、级联查询、落盘 `openapp_rules`/`openapp_rules_cascade`）、`LaunchRulesScreen.kt`、`OpenAppAskHook` 按规则判定；取证 `lr19/lr20/lr23.png`。
- `7a57f98`：**隐私记录页**对齐 `CheatRecordViewerActivity`——`PrivacyRecords.kt`(cheat_log 读写/666/`setRecording`→`cheat_log_off`)、`CheatRecordsScreen.kt`(徽标/伪值/相对时间/清空)、伪装 hook 写日志、详情两伪装开关；取证 `pr9~pr15.png`。
- `601efa0`+`16cae1b`：**启动记录图表页**对齐 `ComposeStartChartActivity`——环形图/图例/按分类清空(`clearOf`)/最多 24 段；取证 `sc13~sc18.png`。
- `b699fc6`：**任务清理设置页**对齐 `CleanTaskRemovalSettingsActivity`——三开关+notif/audio/vpn 检测，`CleanupService` 按 `TaskClean.skipped()` 跳过。
- `e708374`：**自启详细记录页**对齐 `DetailedStartRecordsActivity`——`StartRecords.kt/Screen`(双 chip/详情弹窗/清空/目标过滤)、`ProcStartObserver` 落盘 `start_log`；取证 `sr5~13.png`。
- `9cd0fcd`：`WakeLockScreen` 对齐 `WakeLockBlockerScreen`——总开关+应用集+只看持有中+按应用展开 tag；取证（ad0061c）`wl_scr5~8.png`。

## 更早完成（2026-12-19，细节见 progress-log）
`PermissionScreen` 时间线/筛选/清空(`8e93e27`)；应用详情 4 个 AppOps 开关(`ad93920`)；通知记录统计行可点(`2ecdec4`)；设置反馈弹窗(`61ecec8`)；详情 ⋮ 信息/卸载(`8a32bff`)。

## 进行中 / 阻塞
- 无代码半成品；已提交功能均红米验证并还原设备。
- **native `sensorservice` 拦截**：纯 Java LSPosed 不可行（需 Zygisk/native hook），存档 `docs/sensorservice-feasibility.md`；不要做深 hook（防 bootloop）。
- **情景 DSL**：固定事件枚举 + 自研表达式子集（`core/SceneFacts.kt`），非官方 JS 引擎；parity 🟡。
- **红米 LSPosed 模块状态**：重装后 `mid=7445 enabled=0`、scope 为空 → hook 类功能默认未激活；未获授权不要改启用/作用域。
- **微信代收/卡片模糊**：用户确认无需复刻；移花接木/乖巧/DOL/应用稳定性维护按「需 Xposed」禁用标注。

## 下一步（按顺序）
1. 继续 UI 对齐：对照官方截图逐页校验剩余细节（首页标题/间距已按 now_home4 再收一版；子页面板、深色模式、场景/锁屏清理等弹窗内旧硬编码色、`AppConfigScreen` 内 `CFaded` 与 `SwitchDefaults.colors` 残留、删除各文件未使用的旧 `Card`/`CardDefaults`/`MaterialTheme` import）；对照 `docs/thanox-feature-parity.md` 未对齐/🟡 项继续功能复刻（候选：`CheatFieldSettingsActivity`、`BuildPropActivity` 等）→ 改代码 + push → CI → 真机取证 → 更新文档/parity。
2. 改动前先 `grep`/读现有文件，避免同名覆盖（教训：曾误覆盖 `LogsScreen.kt`）。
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
