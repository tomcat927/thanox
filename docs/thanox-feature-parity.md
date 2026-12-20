# Thanox 功能对齐清单（诚实版）

对照对象：红米 Note 12 Turbo 上官方 **Thanox Pro v8.4-row**（仅通过 `screencap` + 无障碍控件树观察界面，未以用户身份使用）。

图例：✅ 真实实现（Shizuku/root 系统命令） / 🟡 部分 / ⚠️ 仅界面复刻（开关不生效） / ❌ 需 Xposed/hook（本 App 架构做不到同等） / ⬜ 未做

## 首页
| 入口 | 状态 | 说明 |
|---|---|---|
| 顶栏 ☰ / 电源 | ✅ | 左 ☰ 直接进设置；右上电源图标→「立即重启」二次确认（`su -c reboot`）——2026-12-12 实测官方 `NavActivity` 顶栏即此布局；原自造「◐ 系统状态」弹窗已移除，状态卡点击改为进「进程/运行」页（对齐官方进程管理） |
| CPU / Mem 环 | ✅ | Mem 走 `ActivityManager`，CPU 读 `/proc/stat`；Mem/Swap 图例均显示百分比+可用(GB)（对齐 Thanox） |
| 进程管理（点状态卡/正在运行卡进入） | ✅ | 复刻官方 ProcessManage：运行中/缓存中/未在运行分段+计数；每应用「N个进程和M个服务」/已运行/内存/CPU（服务数按 dumpsys activity services 统计）；全部·三方筛选；右下 Boost(一键清理)；行点击→应用运行状态详情页(按进程分卡片，见下)；顶部放大镜搜索。数据源 `ps`(RSS/ELAPSED)+`top`(CPU%)+`oom_score_adj`(分运行/缓存)+`pm`(uid/包) |
| 一键加速 | ✅ | 清理全部后台第三方（排除前台/自身/白名单），白名单模型 |
| 后台启动 | ✅ | **真实拦截**：页面开关默认允许，关闭某应用→写入 `/data/system/thanox/autostart_block`，由 Xposed `ProcessList.startProcessLocked` 拦截 broadcast/service/provider 自启（hook 2026-12-11 已验证 `blocked autostart…setResult=true`）；列表页(AppToggle boot)+应用详情页统一写该黑名单，`Rules.bootBlocked/setBootBlocked`，导入导出含 `bootBlock`；真机验证（2026-12-13 bd6e7d6b）：默认全开、关闭 ImgInk→文件含 `com.imgink.uploader`、退出重进回显关闭、开启→文件清空；**「查看详细记录」**（对齐官方 `DetailedStartRecordsActivity`：`StartRecordsScreen` 允许/阻止双 chip 多选 + 方法(广播/服务/内容提供者/Activity)+来源包+时间 + 点条目看完整字段 + 清空 + 目标应用过滤）；**「启动记录图表」**（对齐官方 `ComposeStartChartActivity`：`StartChartScreen` 允许/阻止/合并三分类环形图 + 中心总次数 + 点扇区/图例进该应用记录 + 点中心进全部记录 + 按分类清空，排除 android/systemui、最多 24 段，对齐 `StartChartViewModel`）；入口=后台启动页顶栏 📊 与「查看详细记录」、应用行「查看该应用启动记录」、应用详情「自启详细记录」、设置「功能入口」；真机验证（2026-12-20 bd6e7d6b）：合并 15 次/微信 5·123云盘 4·支付宝 3·钉钉 3，允许 6 次、阻止 9 次，点扇区→123云盘 4 条、点中心→全部 10 条，允许分类清空后 `allow=0/block=10`（截图 `sc13.png`~`sc18.png`） |
| 后台运行 | ✅ | 白名单：开启=允许后台+免清理（RUN/WAKE allow + 待机 active）；清理/冻结时白名单豁免；页内「使用"后台运行"」卡主开关=真开关(接 Features 持久化，关闭→首页入口闸停)，对齐官方主开关；顶栏「⚙ 设置」→自动化(清理策略:锁屏延时清理/划卡即停/立即清理，对齐官方 BgRestrictSettings 齿轮入口)；自动化页「后台运行策略」=不清理前台/有通知/最近任务 + 显示通知(清理N>0发系统通知，dumpsys 验证)、不清理音频(isMusicActive+media_session packages)，真实作用于 cleanBackground |
| 任务清理 | ✅ | 任务清理名单：名单内 App 从最近任务划掉即强停（CleanupService 轮询）；页内 使用卡 Info(ⓘ) 可点弹功能说明(对齐官方)、主开关接 Features 真启停；顶栏「⚙ 设置」→`TaskCleanSettingsScreen` 对齐官方 `CleanTaskRemovalSettingsActivity`（跳过有通知/正在播放音频/VPN 应用 三开关，实时显示命中数；VPN 由 `dumpsys connectivity` VPN 网络 OwnerUid/AdminUids 解析→`pm list packages -U` 反查），划卡强停按此跳过；真机验证（2026-12-20 bd6e7d6b）：设置页显示「3 个应用在通知栏」「1 个 VPN 应用」，三开关 `clean_skip_notif/audio/vpn` 落盘 true |
| 智能冻结 | ✅ | 点磁贴→**「智能冻结」应用列表页**(按应用 pm suspend/解冻，Prefs 回显)，**不再一键冻结全部**；首次进入弹一次警告(确定/取消)后持久记忆、之后直接进列表（去除了非官方的强制 10s；官方 smart-freeze 文档为 + 加入列表即冻结，无入口倒计时） |
| 最近打开 | ✅ | 独立页面：`dumpsys activity recents` 顺序列包名+图标，可强停；标题+▽三方/≡默认 筛选+「共N个」 |
| 查看全部应用 | ✅ | 逐屏对照官方(AioAppListActivity)：标题+▽三方/≡默认 真下拉+图标列表点进详情+右下**单个「应用集」FAB**；已移除非官方的「共N个」计数与「❄冻结」FAB（官方无），2026-12-13 真机核对 official 仅 1 个「应用集」FAB |
| 应用集 | ✅ | 逐屏对照官方：顶部**内置预设集**(全部/三方/系统/白名单/已冻结，带「包含N个应用」+「预设」标签，可展开只读) + 自定义分组；自定义组新建/加减 app(▽三方/≡默认)、整组一键 允许后台/任务清理/清理/冻结/删除 + Xposed 名单(自启/唤醒锁/后台限制/隐藏)；持久化 appsets_json。真机验证(2026-12-13)：预设集全部791/三方217/系统574/白名单2/已冻结0 均显示且带「预设」标签 |
| 隐匿 | ✅ | Xposed hook PackageManager 过滤 hide_apps 名单（见 Xposed 节，真机验证：隐藏后 pm 查不到，清空恢复）；App 页「隐私→隐匿」开关页写该文件 |
| 权限管理 | ✅ | 功能版记录/观察页：PermNotifyHook 把敏感权限使用写入 `/data/system/thanox/perm_log`；App 页含「记录权限使用」开关(perm_notify="*")+实时记录列表；真机验证 maps FINE_LOCATION / gms COARSE_LOCATION 记录并展示 |
| 应用锁 | ✅ | LockActivity 锁屏+PIN+自动触发+解锁历史(本版扩展)；**设置齿轮已对齐官方结构并真实现**：验证方式(图案(PIN) / **跟随系统:KeyguardManager 系统锁屏验证**，无系统锁屏自动 PIN 兜底)、设置图案(改 PIN)、隐藏图案轨迹(说明:本版PIN始终隐藏)、**锁屏后/任务移除/应用切换 三种重新验证**(真开关写 Prefs，接 CleanupService：锁屏清除 applock_unlock_*、任务移除/切换清除对应 pkg)、组件白名单(组件级禁用标注)。真机验证(2026-12-13)：设置弹窗含全部行；锁定 ImgInk→解锁写入 applock_unlock→锁屏后清除(0 键) |
| 卡片模糊 | ✅（无需复刻） | 用户确认**无需复刻开发、不在范围**；磁贴点击打开诚实说明页（本版不提供；官方依赖系统 Recents hook），不做假开关 |
| 隐私提醒 / 关闭传感器 | ✅/❌ | 隐私提醒✅：PermNotifyHook 记录敏感权限(perm_notify)；关闭传感器需 Xposed 不做（磁贴提示不支持） |
| 移花接木 / 乖巧模式 | ❌（不做等价） | 需 Xposed/专有，说明页标注不支持，不做假开关；README 列不做等价（不计入分母） |
| 经典双开 | ❌（不做等价） | 官方为系统级 InfiniteZ 分身(专有系统服务)；本版降级为说明页+「打开系统应用双开设置」+官方实验性警告，不自建克隆；README 列不做等价（不计入分母） |
| 打开其他应用 | ❌（不做等价） | 官方核心=跨应用启动控制，询问时**弹系统级悬浮「询问」窗**；system_server hook 只能同步拦截，无法同步弹浮窗，本版为「询问=阻止并记录」降级(行内四态 + OpenAppAskHook 拦截并记录，需 LSPosed 重载)；**四态+总开关+批量+部分允许已对齐官方 `AioAppListActivity.launchOtherConfig`/`AllowListActivity`/`LaunchOtherAppRuleActivity`**（2026-12-20）：`OpenOtherAppScreen` 顶栏=官方总开关（`openapp_enabled`/`isLaunchOtherAppBlockerEnabled`，关闭时 hook 不介入）、批量「全部 始终允许 / 全部 询问 / 全部 拒绝」（单次落盘）、每应用四态「允许 / 询问 / 拒绝 / 部分允许」（官方 `launch_other_app_options_*` 文案与图标色）；选「部分允许」进入官方同款允许列表页（顶栏 32dp 图标+应用名+＋、行高 min 68dp/42dp 图标、整行点击移除、无多余说明/计数），落盘 `/data/system/thanox/openapp_allowlist`；规则页对齐 `LaunchOtherAppRuleActivity`（级联查询模式+官方摘要、纯文本规则行+删除图标、顶栏「指南」、＋输入与语法校验，落盘 `openapp_rules`/`openapp_rules_cascade`）；`LaunchRules` 实现 `MODE 启动者 目标`（ALLOW/DENY/ASK，`*` 通配）、DENY>ASK>ALLOW 且越具体优先、级联查询；真机验证（bd6e7d6b，95b8699）：总开关→`openapp_enabled` 1/删、四选项弹窗文案/图标正确并落盘 `modes`（允许=0/询问=1/拒绝=-1/部分允许=2）、批量全部询问/全部拒绝/全部始终允许（217 包即时生效并清空）、允许列表增/整行删/空态、规则页指南按钮+规则显示/删除图标；截图 `al16~al32.png`；README 仍列不做完整等价（不计入分母），差的是悬浮询问窗 |
| 后台保护 | ✅ | 独立 protect 名单(protect_pkgs，与后台运行/白名单 allow_pkgs 分离)；`Rules.cleanBackground` 跳过保护名单；页面对齐官方：无「使用」主开关卡、筛选默认 全部(对齐官方，已控件树验证)、行内开关（真机验证勾选写 protect_pkgs，已还原）；逐行对照官方=全部/默认 chips + 行(仅名称+开关)、无副标题/无使用卡，本版一致 |
| 情景模式 | ✅ | 独立页(对齐官方 RuleListActivity：顶栏 返回+「新建」+「更多 ⋮」菜单〔全部启用/全部停用〕)；总开关 + 场景卡(名称/作者/#v1/描述/开关/移除) + ＋新建（多触发：灭屏/充电/蓝牙连接/蓝牙断开；目标可选应用集或**输入目标包名(逗号分隔)**；动作可多选：清理后台/允许后台/任务清理/冻结/隐藏/后台限制/禁止自启/应用锁/唤醒锁拦截/权限提醒/通知亮屏/后台保护）；CleanupService 真实执行（多动作循环）；真机验证 灭屏触发→allow_pkgs+hide_apps 双写；新建支持「前台App」触发(写入 foregroundPkg，已真机验证)；**唤醒锁拦截动作真机验证**(目标包名 com.mxtech.videoplayer.pro→wakelock_block 4→5 行、备份还原)；**权限提醒动作**(perm_notify 644→645、还原)；**冻结动作**(场景冻结目标→`suspended=true`、`pm unsuspend`→false 还原)；**隐藏动作**(hide_apps 0→1 含目标包、备份还原)；**允许后台/任务清理动作**(exempt_pkgs 含目标、Preps allow/task_clean 含目标，UI 关闭后均还原)；卡片版本号显示 `v1`、作者行显示 `Thanox`、移除按钮文案 `移除`(均对齐官方，原为 #v1/👤 Thanox/🗑移除，控件树验证) |
| 通知中心：通知亮屏/记录器/微信代收 | ✅ | 通知亮屏→真开关(notif_wake，支持按应用)；**记录器→按应用列表页(对齐官方:使用卡+筛选+应用开关)，开启的应用前台切换时写运行记录「记录器：pkg 前台」(logger_pkgs)**（原为跳运行记录页，语义不符已改）；**微信代收 = 无需复刻（用户确认不在复刻范围）** |

## 应用详情 / 规则
| 项 | 状态 | 说明 |
|---|---|---|
| 逐项 AppOps（后台/任意/唤醒锁/待机桶） | ✅ | `cmd appops` + `am set-standby-bucket` |
| 强停 / 停用应用 / 解冻冻结 | ✅ | `am force-stop` / `pm disable-user` / `pm suspend` |
| 应用详情页顶栏 | ✅ | 对齐官方 AppDetailsActivity：← + 应用名标题 +「更多选项 ⋮」(应用详细信息/复制包名/打开应用/强制停止/**系统应用信息(ACTION_APPLICATION_DETAILS_SETTINGS)**/**卸载应用(ACTION_DELETE)**)；无可点假 ⚙；「应用信息」瘦身为大图标+名称(UID/版本/目标SDK/安装来源/时间 移入 ⋮→应用详细信息弹窗，视觉对齐官方)；开关改官方蓝(#3D5AFE)；隐匿行摘要「默认/已隐藏」(对齐官方)；受监视说明对齐官方「应用使用某些权限时发出提醒」；应用详情加「冻结」段·智能冻结成员开关(写 Prefs.freeze，真机验证写入/还原)；冻结段含「活检解冻(DOL)」「乖巧模式」禁用说明行(标注需Xposed，不做假开关，控件树验证)；通知亮屏行仅标题+开关(去 summary，对齐官方)；后台运行 summary 对齐官方长文案(锁屏清理/一键加速保留语义)；高级AppOps 冻结行 summary 显示状态(应用已启用/已冻结)对齐官方 |
| 组件级禁用（IFW） | ✅ | **真实现（无需Xposed）**：应用详情「管理」→活动/服务/广播接收器/内容提供者管理，逐组件开关写系统 Intent Firewall `/data/system/ifw/<pkg>.xml`(root 生效、system_server 监听实时应用、可一键回滚删除)；红米实测：开→生成 `<service block="true"><component-filter .../>` 规则文件，关→文件删除；**交互已对齐官方：搜索+过滤(全部/已拦截/正常)+批量拦截/恢复(带确认)+多选批量(勾选/全选→拦截/恢复)+主题化**；红米实证拦截生效(有规则 `am start -W`→code102 不起，删规则→`Status: ok` 启动)，多选 2 项→IFW 生成 2 条规则 |
| 按触发源的精细自启拦截 | 🟡 | hook 已能取到 `HostingRecord` 的启动类型（broadcast/service/content provider/activity）并据此分流：自启拦截仅拦后台来源、应用锁拦全部来源、`exempt_pkgs`/前台包豁免；**并记录每次允许/阻止（方法+来源包）到 `start_log`**。仍未细分到具体 intent action / 调用方 uid 级别的规则匹配 |
| 唤醒锁 / JobScheduler 拦截 | ✅/🟡 | 唤醒锁：`WakelockBlockHook` hook `PowerManagerService.acquireWakeLockInternal`(名单 wakelock_block)；JobScheduler：`JobBlockHook` 反射 hook `JobSchedulerService(+Stub)` 的 `*schedule*(JobInfo)`(名单 job_block，命中 `setResult(0)=RESULT_FAILURE`)；应用详情「高级AppOps」加「禁止系统 Job 调度」开关。红米实测：`job-schedule: <pkg>` 触发多个应用、名单内 `me.app.xp.ad.hammer` 重启后 `blocked job-schedule … setResult=true`。Service 名级由 IFW 组件禁用覆盖 |
| 按 App 权限拦截（剪贴板/相机/录音/定位/联系人/短信/通话） | ✅/🟡 | **部分真实现（AppOps，无需Xposed）**：应用详情「隐私」→禁止读剪贴板(READ_CLIPBOARD)/相机(CAMERA)/录音(RECORD_AUDIO)/定位(COARSE·FINE_LOCATION)/读联系人(READ_CONTACTS)/读短信(READ_SMS)/读通话记录(READ_CALL_LOG)/拨打电话(CALL_PHONE) 直接设 `cmd appops set … ignore`；红米实测 READ_CLIPBOARD→ignore、还原→allow；2026-12-19 再扩展 4 项：123云盘掀开 4 开关→`cmd appops get` 四项均 ignore、关闭→default allow。传感器/亮度 AppOps 无对应项，仍需 hook |
| 包查询拦截（隐藏已装应用） | ✅ | **system_server hook**：`PkgQueryBlockHook` hook PackageManagerService/ComputerEngine 的 getInstalledPackages/getInstalledApplications，按 `Binder.getCallingUid()`(AppGlobals 反射取包) 判定调用方，命中 `/data/system/thanox/pkg_query_block` 名单则返回空；应用详情「隐私」加开关写该名单。红米实测：com.android.shell 入名单→`pm list packages` 792→0、日志 `blocked pkg-query caller=com.android.shell method=getInstalledPackages`；移除→792 |

## 自动化 / 场景
| 项 | 状态 | 说明 |
|---|---|---|
| 锁屏延时清理 | ✅ | 息屏延时强停压名单 |
| 划卡即停 | 🟡 | 已支持范围选择：仅「任务清理名单」或**全部应用（后台运行白名单/后台保护豁免）**；全局模式连续 2 轮缺席才强停防误杀；仍是轮询「离开最近任务」近似，**按触发源精确区分仍需 recents hook（Xposed）** |
| 开机自动重放 | ✅ | BOOT/MY_PACKAGE_REPLACED 恢复规则 |
| 场景（灭屏/亮屏/充电/断电/耳机/蓝牙/解锁/前台App） | 🟡 | 已扩充固定事件触发：灭屏/亮屏/充电/断电/耳机插入·拔出/解锁/蓝牙连接·断开/前台App（接 SCREEN_ON/POWER_DISCONNECTED/HEADSET_PLUG/USER_PRESENT/BT 广播→`CleanupService.runProfiles`）；**官方情景为脚本化规则(JSON+condition DSL，fact 如 btConnectionStateChanged/powerConnected/screenOn)**，完整脚本引擎未做，本版为固定事件枚举；真机验证：新建「亮屏→清理后台」场景，灭屏再亮屏→日志「场景[场景1] 清理后台 8 个」生效（2026-12-13 bd6e7d6b）；**新增最小条件求值**：场景可加附加条件(充电中/未充电/亮屏/灭屏，`Profile.condition` + `CleanupService.conditionMet` 用 BatteryManager/PowerManager 判定)，满足才执行；真机验证：灭屏时「条件=充电中」场景执行(日志「场景[场景1] 清理后台 7 个」)、「条件=未充电」场景跳过(设备充电中，无日志)，测试场景已删 profiles_json=[]；**条件求值已升级为表达式（支持 `&&`/`||`/`!`，fact charging/screenOn/lowBattery/airplane/wifi/bluetooth，新建框可输入）**，红米实测 `charging&&screenOn` 充电态亮屏执行(计数 0→1→2)、断电(`ac/usb/wireless 0`)后亮屏不执行(保持 2)；`lowBattery` 经 `dumpsys battery set level 10`→亮屏执行(3→4)、`level 80`→不执行(保持4)；`airplane` 经 `settings put global airplane_mode_on 1`→亮屏执行(4→5)、置0→不执行(保持5)；`wifi` 经 `svc wifi enable`(wifi_on=1)→亮屏执行(5→6)、`svc wifi disable`(0)→不执行(保持6)；`bluetooth` 经 `svc bluetooth enable`(bluetooth_on=1)→亮屏执行(7→8)、默认关→不执行(保持7) |
| 导入 / 导出 | ✅ | 自家备份 JSON(名单+设置+场景+应用集)；**另支持「从官方 Thanox 备份 ZIP 导入」**(设置·关于)：官方「数据→备份」导出 zip 内为明文 SharedPreferences XML，`OfficialImport` 解析 `bg_restrict/clean_up_on_task_removed/start_blocking/blocked_wakelocks/op_reminding/screen_on_notification/smart_freeze/app_lock` 名单并写入本 App(文件+Prefs)；真机验证(2026-12-13)：导入官方备份→后台限制842/任务清理1065/自启拦截1061/唤醒锁4/权限提醒644 生效；另同步 thanos.xml 策略/开关(auto_config=true/keep_fg=true/keep_recent=false/全局白名单=true/划卡=true/锁屏延时3分/唤醒锁总开关=false→禁用) 与 pkg_sets_2 应用集(导入「自定义白名单」「11」两个自定义分组)。未迁移：后台运行白名单(官方按 per-app ops，无单一 allow 名单)、打开其他应用明细(备份内全为 允许=0，无询问项)、情景规则 DSL、组件级白名单；**导出**：设置·关于「导出官方格式备份(ZIP)」=把各名单导出为官方同名 XML(bg_restrict/start_blocking/clean_up_on_task_removed/blocked_wakelocks/op_reminding/screen_on_notification/smart_freeze/app_lock)，真机核 `<string>` 计数与设备一致(bg822/start1057/task1043/wakelock4/perm643)=导入导出互通 |
| 运行日志 | ✅ | 环形缓冲 |

## 其他
| 项 | 状态 | 说明 |
|---|---|---|
| 热更新（检查→系统下载→SHA→安装） | ✅ | gh-proxy + GitHub API 回退，系统 DownloadManager |
| 设置页（通用/策略 分组） | ✅ | 逐节实现并核对：功能开关/尽力省电/应用稳定性维护(禁用标注Xposed)/全局白名单/恢复工具/反馈 + 策略(启用自动配置·显示通知·模板设置·配置模板 真实现) + 关于(应用信息/群组/许可) + 开发者(活动/流量/导出日志 实现，新版权限管理·TestNewHome 官方开发者项禁用标注)；仅剩禁用行均为 README「需Xposed/官方开发者项」。原分组：已换 Thanox 分组+行首图标：★顶部「功能入口」(全部应用/自动化/运行记录/后台运行限制) + ★「Xposed 功能状态」汇总卡(应用锁/白名单/任务清理/自启/唤醒锁/后台限制/隐匿计数 + 权限记录开关) + 通用 + 策略；左上汉堡=直接进设置(Thanox式)；不可实现项禁用并标注；「功能开关」子页=逐功能开关(2026-12-13 逐屏对照官方补「克隆双开」→24 项；官方「功能开关」自指项按不做假开关省略)，关闭后首页入口真闸停(toast 不执行)；「恢复工具」子页=官方样式(恢复应用组件设置:解冻/还原AppOps/清空名单 + 手动恢复说明)，实测「已恢复 2 项」；「全局白名单」=真开关(官方危险说明，控制核心应用停用/冻结保护，默认开，已验证持久化)；「关于」分节=应用信息+开放源代码许可(弹窗)+GitHub 仓库(官方样式)+**历史版本(版本信息+打开Releases)**；**捐赠入口不做**(用户要求，个人复刻版无需)；应用稳定性维护说明对齐官方措辞(仍禁用标注需 Xposed)；「开发者」分节=导出日志(SAF)/显示当前活动(dumpsys 弹窗)/流量详情(跳系统)/新版权限管理·Test New home screen(禁用)；**新增「界面」分组**(对齐官方 pre_category_ui)：应用列表显示版本/显示包名 真开关(写 Prefs，AppsScreen 列表生效；红米验证 开启后出现 pkg/版本子标题 8/6 项、关闭后 0/0)；**深色模式**=ThemeMode(system/light/dark)+MainActivity colorScheme，设置内可选；红米预置 dark 冷启动→设置页深色(MaterialTheme 页面生效)；首页等硬编码浅色页暂不随；**首页/设置/Apps/AppConfig/AppToggle/Scene/DualApp/Permission/WeChatCollect 均已随主题生效**；**动态取色(Material You)**=ThemeMode.dynamicColor+MainActivity Android12+ dynamic schema+设置开关(红米A13 实测 ON→蓝调/OFF→紫靛)；**开发者工具·显示当前活动**=CurrentActivityOverlayService 悬浮窗(root 解析 topResumedActivity，红米实测随前端 Thanox→Launcher→123云盘 三次更新)；**开发者工具·网络统计**=TrafficStats 设备/移动累计收发弹窗(红米实测 下 10MB 后 总接收 353→364MB 增长) |
| 推送代收 / 深度 hook 能力 | ❌ | 需 Xposed/专有（隐私伪装已在 Xposed 节实现：设备标识 IMEI/MEID） |

## Xposed 模块（真 hook，参考官方 Thanox Apache-2.0）
| 功能 | 状态 | 说明 |
|---|---|---|
| 通知亮屏 | ✅ | system_server hook `NotificationManagerService.enqueueNotification*`，屏灭收通知→`PowerManager.wakeUp`；真机验证 `Asleep→Awake`；**支持按应用白名单 notif_wake_apps（仅名单应用亮屏，已双向验证）** |
| 自启拦截 | ✅ | hook `ProcessList.startProcessLocked`，命中「包在黑名单 且 来源∈broadcast/service/content provider」→ `setResult(null)` 阻断；真机验证进程未起 + 日志 `blocked autostart … setResult=true`；黑名单 `/data/system/thanox/autostart_block`（默认空=惰性）；**并写入启动记录 `start_log`**（行 `时间|allow/block|pkg|method|starter`，同应用同方式 60s 去重、200KB 滚动），App「自启详细记录」页可查（见下） |
| 应用锁 | ✅ | LockActivity 锁屏页+PIN；自动触发(服务轮询→锁屏，60s宽限)；Xposed 冷启动拦截兜底；统计移至**独立「应用锁解锁历史」页(完整事件+成功/失败/拦截汇总)**，应用锁列表页不显示统计卡(对齐官方)；页顶栏「⚙ 设置」→应用锁设置(改 PIN)；受监视命中可跳转详情；页顶栏「⚙ 设置」→应用锁设置(修改 PIN，默认 1234，写 KEY_APPLOCK_PIN) |
| 唤醒锁拦截 | ✅ | hook `PowerManagerService.acquireWakeLockInternal`，名单 `/data/system/thanox/wakelock_block` 内 `setResult(null)` 跳过；**tag 级精确拦截**：行 `pkg#tag` 只拦该 tag、纯 `pkg` 行整包拦截（旧 `pkg-tag` 导入行按整包处理）；**总开关** `/data/system/thanox/wakelock_enabled`（`0` 关闭，缺省回落功能开关，设置页/首页磁贴同源）；**独立「唤醒锁拦截」页对齐官方 WakeLockBlockerScreen**：总开关卡 + 实验性警告 + 应用集下拉(三方/系统/全部) + 「只看持有中」+ 按应用展开的真实 tag 列表(逐条勾选/「持有中」徽标/全部拦截·全部放行)；数据源 `dumpsys power`(持有中) + `dumpsys batterystats`「All partial wake locks」段(历史，uid→包名用 `pm list packages -U`)；官方备份 `blocked_wakelocks.xml` 的 `pkg-tag` 导入转 `pkg#tag`、导出保留细粒度；真机验证(Redmi Note 7/A12)：微信 5 个 tag 展开、勾选 `MicroMsg.Alarm` 落盘 `com.tencent.mm#MicroMsg.Alarm`、全部拦截落盘整包 `com.tencent.mm`、全部放行清零、只看持有中 0/0 提示、总开关 `0↔1` 落盘；早前红米 A13 验证整包拦截 `blocked wakelock … setResult=true` |
| 权限访问提醒 | ✅ | hook `AppOpsService.noteOperation/startOperation`，名单 `/data/system/thanox/perm_notify`（或"*")内敏感权限使用记录 `perm-use: pkg op=…`；真机验证 READ_CONTACTS/COARSE_LOCATION 被记录；App「隐私→隐私提醒」开关页写该文件 |
| 后台运行限制 | ✅ | ProcStartObserver `bg_restrict` 名单：名单内应用后台来源(service/broadcast/provider)启动阻断 `setResult(null)`；真机验证 `blocked bg-restrict … setResult=true`、pid 空；App「设置→本版扩展→后台运行限制」开关页写 `/data/system/thanox/bg_restrict`；真机验证勾选写入 123云盘=com.mfcloudcalculate.networkdisk、取消后清空(0字节) |
| 隐匿（隐藏应用） | ✅ | hook `PackageManagerService`/`ComputerEngine` getInstalledPackages/Applications/queryIntentActivitiesInternal，按 `/data/system/thanox/hide_apps` 过滤结果（ParceledListSlice/List）；真机验证隐藏后 `pm list packages` 查不到、清空后恢复；App「隐私→隐匿」开关页写该文件 |
| 设备标识伪装 | ✅ | 模块作用域扩到 `com.android.phone`，`DeviceSpoofHook` hook `PhoneInterfaceManager` 的 getImei/Meid/DeviceId 等方法，按 `callingPackage` 判定，`Settings.Global thanox_device_spoof` 名单内返回伪 IMEI；红米实测 gms `getImeiForSlot/getMeidForSlot → 490154203237518`；App 详情「隐私」加「伪装设备标识」开关；**命中时写隐私记录**（`impl` 里按方法名区分 IMEI/MEID/IMSI/SIM 序列号） |
| ANDROID_ID 伪装 | ✅ | 模块作用域含 `com.android.providers.settings`；`AndroidIdSpoofHook` hook `SettingsProvider.call`（`GET_secure` / `android_id`），按 `callingPackage` 返回伪造 SSAID；配置 property `thanox.androidid_spoof`（2026-12-20 起应用详情也有真开关）。红米实测：`AndroidIdSpoofHook installed (hooked=1)`；prop=com.android.shell→`settings get secure android_id`=`9774d56d682e549c`(伪)、日志 `spoofed android_id`；清 prop→恢复真实 `425c505947c1ed72` |
| 序列号伪装 | ✅ | system_server `SerialSpoofHook` hook `DeviceIdentifiersPolicyService$DeviceIdentifiersPolicy` 的 `getSerial/getSerialForPackage`，按调用方返回伪序列号；配置 property `thanox.serial_spoof`（2026-12-20 起应用详情也有真开关）。红米实测：基线 `service call device_identifiers`→真实 `dbe6d7b6`；prop=com.android.shell→返回 `THANOXFAKE01`(Parcel hex 0054 0048…)、日志 `spoofed serial`；置 x→恢复 `dbe6d7b6` |
| 隐私记录（CheatRecordViewer） | ✅ | 对齐官方 `CheatRecordViewerActivity`：三个伪装 hook（设备标识/ANDROID_ID/序列号）命中时调 `CheatLog.write()` 追加 `/data/system/thanox/cheat_log`（`epochMillis|pkg|op|fakeValue`，同应用同字段 5s 去重、200KB 留 400 行）；文件由 App 侧 `PrivacyRecords.ensure()` 先建为 **666**（system_server/phone 进程无权在 755 的 root 目录建文件，这是能记录的关键）；`CheatRecordsScreen` 显示应用图标+名称、字段徽标（Android ID/IMEI/MEID/IMSI/SIM 序列号/序列号/设备 ID）、伪值、相对时间，新→旧排序，无总开关无筛选、行不可点（同官方），「清空」调 `clearPrivacyCheatRecords` 等价实现；入口=设置·功能入口「隐私记录」+应用详情「隐私」。真机验证（2026-12-20 bd6e7d6b）：进页面后 `cheat_log` 自动建为 `-rw-rw-rw-`；种子 6 条（微信 Android ID/IMEI/MEID、钉钉 序列号/Android ID、123云盘 设备 ID）→ 页面 6 条渲染、`6 条`计数与徽标/时间全部正确；点「清空」→确认后文件 `0` 字节、页面「已清空/0 条」；开「尽力省电」→`cheat_log_off` 出现（同时 `start_log_off` 出现），关掉→两文件均消失、`eco_saver_enabled=false`。截图 `pr9.png`~`pr15.png` |
| 传感器访问拦截（app 级） | ✅ | `SensorBlockHook` hook 目标 app 进程 `SystemSensorManager`(注册/查询)，按 property `thanox.sensor_block` 拦截；红米取证：注入 `com.tencent.mm`(`SensorBlockHook installed for com.tencent.mm`)；开机前设名单 `com.android.location.fused`→重启捕获 `blocked sensor: … registerListenerImpl` + 多次 `getFullSensorList`(注册 false/查询空)。UI「关闭传感器」开关(Settings.Global `thanox_sensor_block`)已接入；**UI→blocked 端到端取证**：AutoJs6 目标(Global 通道设为 org.autojs.autojs6)→`blocked sensor: org.autojs.autojs6 method=getFullSensorList`。**已扩大覆盖**：增 hook `android.hardware.SensorManager` 基类及 `requestTriggerSensor/createSensorEventQueue/createDirectChannel`(`061e258`)。原生 `sensorservice` 层**评估为不可行(纯 Java LSPosed 无法 hook C++ 原生进程，需 Zygisk/native inline hook，超出本版范围)**，详见 `docs/sensorservice-feasibility.md` |
## 结论
- **范围说明（用户确认）**：`微信代收` **无需复刻开发**，不计入对齐目标；现有 NotificationListener 降级实现仅作参考。
- **在「排除微信代收」口径下**：主页面视觉相似 ≈90%，真实功能(Shizuku/root + system_server hook) ≈85%；Xposed 已落 7 个 system_server hook（通知亮屏/自启拦截/应用锁/唤醒锁/权限提醒/后台限制/隐匿）+ 应用集联动 + 应用锁全链 + 情景模式多动作 + 权限管理/受监视 + 打开其他应用 + 经典双开降级。
- 若把微信代收等专有/Xposed 项也计入，则总体仍 <90%。
- 自 v0.12 起采用 **Thanox 白名单(allow) 模型**：`后台运行`=加入白名单（允许后台/免清理）；一键加速/锁屏清理=清理全部后台第三方、白名单豁免；`任务清理`=独立“任务清理名单”（划卡强停）；`后台启动`=禁止自启黑名单（`autostart_block`，Xposed 真拦截）。
- 原则：只把“可实现”的做成真功能；做不到的在 UI 明确标注“需 Xposed/不支持并禁用”，不再用空开关冒充。

## UI 视觉与交互对齐（2026-12-20）
- 新增 `ui/OfficialUi.kt`：官方 `Colors.kt` 色板（`OxColors`，浅/深）与官方 ColorScheme（`oxLightColorScheme`/`oxDarkColorScheme`，`MainActivity` 应用；`ThemeMode.dynamicColor` 为真时仍用 dynamic 方案）；原子组件 `OxCard`(20dp 圆角)、`OxLargeTopBar`、`OxMediumTopBar`、`OxTopIconButton`、`OxSwitchBar`、`OxSectionHeader`、`OxListItem`、`FilterChip`、`OxDivider`。
- 已按官方截图/源码对齐并真机取证（bd6e7d6b，`now_home4.png`/`now_settings2.png`/`now_freeze.png`/`now_recent.png`/`now_apps.png`/`now_openapp3.png`/`now_auto.png`/`now_logs.png`）：首页（官方像素：bg #F5F5F5、卡 #FEFEFE、CPU 环 track #DCE2F9/进度 #4D5C92/swap #75546F、磁贴 48px 圆）、设置（容器 #EDEEF0）、查看全部应用、打开其他应用、进程管理、开关列表页（后台运行/智能冻结/任务清理等）、最近打开的应用、智能冻结/一键加速设置、启动规则/允许列表、自动化、运行记录、应用集、应用信息、任务清理设置、情景模式、唤醒锁拦截、权限管理、通知记录、启动记录/启动图表/隐私记录、应用锁历史、组件管理、功能开关、经典双开、微信代收、恢复工具、菜单、不支持说明页。
- 收尾：旧 `Card`（非 `OxCard`）已全部移除；`CFaded`/`SwitchDefaults.colors`/旧硬编码浅色已清理为 `OxColors`；`OxColors.onSecondaryContainer`/`tracking` 补齐；剩余 `Button` 全换 `TextButton`(primary/error)；深色模式真机取证（`dark_home3.png`/`dark_scene.png`/`dark_dialog.png`）：首页环/图例走 `OxColors`、磁贴标签深色改用 `onSurface`、chip 选中用 `onPrimary`、弹窗`OutlinedTextField`/chip 随 ColorScheme 深色正常。
- 其它页面基础配色统一改走 `OxColors`（原 `MaterialTheme.colorScheme.*` 及旧硬编码浅色已替换）。
- 性能：`ProcManage.load` 每 pid 外部 `cat`/`grep` 循环改为单 shell 内建 `read/while`（红米 ~830 进程实测 16.9s+18.7s → 0.01s+0.22s），真机 `perf_running.png` 3s 内加载完。
- 执行后端 / Xposed：2026-12-20 用 mobile-mcp 重新启用 LSPosed 模块（`com.tomcat927.thanox.pro`，`enabled=1`，scope=`system`+自身），重启验证日志 `[Thanox] hook loaded in android (pid=1788)` 及 sensor/serial hook 活动 → 通知亮屏/自启/唤醒锁/权限提醒/隐匿/应用锁/后台限制等 hook 重新激活；进程列表等读取型数据仍走 Shizuku/root shell，后续迁 system_server hook。

## 复刻范围对齐清单（可验证口径，2026-12-12）
| 项 | 官方形态 | 本版状态 | 依据 |
|---|---|---|---|
| 微信代收 | 专有/通知监听 | **排除**（README） | 降级通知监听页仅供参照 |
| 卡片模糊 | Recents hook | **排除**（README） | 「本版不支持」说明页 |
| 移花接木 | Xposed hook | 不支持 | 说明页标注需 Xposed |
| 乖巧模式 | Xposed hook | 不支持 | 说明页标注需 Xposed |
| 经典双开 | InfiniteZ 系统分身（专有） | 降级入口 | 跳系统双开设置 + 官方实验性警告 |
| 打开其他应用（询问/允许控制） | Xposed 跨应用启动控制 | 四态+总开关+批量+规则+部分允许列表(降级询问=阻止记录) | 需 hook 生效 |
| 应用稳定性维护 | Xposed | 禁用+标注 | 官方措辞说明，不做假开关 |
| 开发者·新版权限管理 / Test New home screen | 官方开发者项 | 禁用+标注 | 本版不提供 |
| 自动化 / 运行记录 / 后台运行限制 | 官方无同名页（拆在 后台运行/任务清理/Profile；日志=导出） | 本版扩展 | 自动化(后台运行策略)/运行记录(查看+导出)/后台运行限制(bg_restrict) |

## 覆盖证明（官方屏幕/Activity → 本版，逐项真机取证，2026-12-13）
| 官方界面(Activity) | 本版对应 | 状态 | 取证 |
|---|---|---|---|
| 首页 NavActivity（☰设置/电源重启/状态卡/正在运行/加速7/隐私/拓展/通知中心） | HomeScreen | ✅ | 控件树；电源重启弹窗、状态卡点开进程页 |
| ProcessManageActivityV2（进程管理） | RunningAppsScreen | ✅ | 运行中/缓存/未运行分段、N进程M服务、Boost |
| RunningAppStateDetailsActivity（运行状态详情） | ProcDetailScreen | ✅ | 按进程分卡片：▶进程(主进程徽标/id/**PSS内存**/CPU%)+进程名+(运行中/缓存中) + N个服务(短名/由应用启动·已运行/完整组件名，空则「无运行中的服务」)；**点击进程行→菜单(复制进程名/停止该进程)、点击服务行→菜单(复制服务名/停止该服务)**；右上⚙进应用配置页；底部「停止 应用」。数据源 ps(NAME)+top(每pid CPU)+/proc/pid/smaps_rollup(PSS)+/proc/pid/oom_score_adj(缓存判定)+dumpsys activity services(processName 归属服务、createTime 换算已运行)；停止走 `runPrivileged`(Shizuku(含root)/su 自适应)。**A13/A16 均实测对齐** |
| AioAppListActivity·查看全部应用 | AppsScreen | ✅ | 三方/默认真下拉、共N个、应用集FAB、❄冻结FAB |
| AppDetailsActivity（应用详情） | AppConfigScreen | ✅ | 应用信息/配置项/冻结段(DOL·乖巧需Xposed禁用)/高级AppOps(冻结状态文案)/操作；⋮ overflow；隐匿未设置；受监视/后台运行/通知亮屏文案对齐 |
| AppLockListActivity（应用锁） | AppToggleScreen(applock) | ✅ | 无统计卡、⚙设置改PIN |
| AioAppList·后台运行 + BgRestrictSettingsActivity | AppToggleScreen(run)+自动化 | ✅ | 主开关真启停；策略五项(前后台/通知/最近任务/音频/显示通知)真生效 |
| AioAppList·任务清理 | AppToggleScreen(clean) | ✅ | 标题/hint/使用卡/筛选/列表、ⓘ弹说明 |
| FeatureToggleActivity（功能开关） | FeatureSwitchesScreen | ✅ | 24 项(补克隆双开)+首页闸门；官方「功能开关」自指项省略 |
| RuleListActivity（情景模式/Profile） | SceneScreen | ✅ | ＋新建/⋮(全部启停)/前台App触发/卡片 v1 |
| AioAppList·后台保护 | AppToggleScreen(protect) | ✅ | 独立 protect_pkgs、无使用卡、默认全部、清理跳过 |
| InverseZActivity（经典双开） | DualAppScreen | 降级 | 跳系统双开+官方实验性警告（InfiniteZ 需专有） |
| AioAppList·打开其他应用 | OpenOtherAppScreen | 已对齐四态/总开关/批量(降级询问=阻止) | 规则页、部分允许列表页(AllowListActivity)已对齐 |
| RecoveryUtilsActivity（恢复工具） | RecoveryScreen | ✅ | 恢复应用组件设置(已恢复2项) |
| 设置·通用(功能开关/尽力省电/应用稳定性维护/全局白名单/恢复工具/反馈) | SettingsScreen | ✅ | 除「应用稳定性维护」(Xposed，README 口径禁用+标注)外全部实现；全局白名单真开关；与官方逐行核对(2026-12-13)一致；**「反馈」升级为弹窗**(复制 Issues/运行日志/诊断信息，2026-12-19 红米取证) |
| 设置·策略(启用自动配置/显示通知/模板设置/配置模板) | SettingsScreen | ✅(最小可用) | 启用自动配置=真开关(KEY_AUTO_CONFIG)；显示通知=真开关；模板设置/配置模板=选择 5 预设(无限制/后台白名单/后台限制/强力限制/冻结)；新装 App 经 CleanupService 运行时收 PACKAGE_ADDED→`Rules.applyTemplate` 套白名单/任务清理/冻结/后台限制+可选通知；真机验证：policy=allow_bg 时装 dev.izumi.appopsnext→allow_pkgs 含该包+RUN_IN_BACKGROUND=allow+日志「自动配置模板」(2026-12-13)；官方为完整模板规则编辑器，本版为预设策略最小可用 |
| 设置·开发者(显示当前活动/流量详情/新版权限管理/TestNewHome/导出日志) | SettingsScreen | ✅ | 显示当前活动(弹窗)/流量详情(跳系统)/导出日志(SAF) 实现；新版权限管理·TestNewHome 为官方开发者项(README 口径禁用+标注)；与官方逐行核对(2026-12-13)一致 |
| 设置·关于(应用信息/群组/开放源代码许可) | SettingsScreen | ✅ | 应用信息+**群组(新增,跳 GitHub Discussions)**+许可弹窗+GitHub 仓库；真机控件树核对「群组」行出现(2026-12-13)；**再补「反馈建议(跳 GitHub Issues)」「复制诊断信息(版本/包名/机型/Android)」**(2026-12-19 红米渲染核对；官方 RSS/Telegram/Email 作者专属渠道，复刻版以 GitHub Issues+诊断信息 等价替代) |
| 权限管理(PermNotify) | PermissionScreen | ✅ | 记录开关(`perm_notify=*`)+日志列表；**加时间线/按应用统计视图切换、点击应用行筛选、清空**(2026-12-19 红米实测：按应用 123云盘2/微信1→点行筛选2条→清空后0字节) |
| 通知亮屏(按应用)/记录器 | AppToggleScreen(notifwake)/**NotifCenterScreen(通知记录)** | ✅ | 通知亮屏名单写文件；**记录器升级为「通知记录」页**：读 NotifLog(全量通知)按应用筛选/计数/搜索/清空(`NotifLog.clear`)，红米 UI 取证(全部3/微信1/QQ1/Shell1、筛选、清空)；原 logger 白名单页弃用。**真实通知采集端到端已打通**(红米: framework 重启+PM就绪后 allow→监听 live 连接→真实通知被记录并在页面按应用筛选展示)。注:反复 force-stop 会致 NMS 僵尸绑定,复现需先 disallow 再重启 framework、待 PM 就绪后 allow；**细节：点击条目→全文弹窗(时间/应用/标题/全文)+复制**(红米实测 200 条、首条详情弹窗)；**按时间分组**(今天/昨天/日期 标题+条数，红米实测「今天 · 200 条」)；**按应用统计视图**(时间线/统计切换，按应用计数+占比条，红米实测 Clash197/AdHammer2/android1)；**导出/分享**(全部记录拼文本→复制剪贴板+系统分享选择器，红米实测分享面板弹出+文本预览)；**单条删除**(长按条目→确认删除`NotifLog.remove`，红米实测 全部200→199)；**统计行点击跳筛选**(统计视图应用行可点→切回时间线并选中该应用，红米实测点 Clash 200 行→时间线 chip 高亮+时间戳条目) |
| 微信代收/卡片模糊 | 说明页/降级监听 | 排除 | README 排除（用户确认） |
| 移花接木/乖巧模式/应用稳定性维护/DOL | 说明页/禁用行 | 不做等价 | 需 Xposed hook，禁用+标注，不做假开关 |

## 不可等价项透明清单（README「需 Xposed/专有·不做等价」＝客观分母的排除依据）
| 条目 | 为何不做等价 |
|---|---|
| 关闭传感器 | 需 Xposed 传感器访问 hook |
| 按 App 权限拦截（剪贴板/相机/录音/定位） | 剪贴板/相机/录音/定位/联系人/短信/通话记录/拨打电话已用 AppOps 真拦截；包查询已用 system_server hook 实现；仅传感器/亮度仍需 hook |
| 按触发源的精细自启拦截 | 需 hook 启动来源细分 |
| 唤醒锁/JobScheduler/Service 名级拦截 | 唤醒锁(acquire 级)与 JobScheduler(schedule 级)已 hook 实现；仅 Service 名级若需按具体服务名再细分仍需处理(已由 IFW 组件禁用覆盖) |
| 推送代收 / 深度 hook 能力 | 专有/需 Xposed（README 排除微信代收）；隐私伪装(设备标识)已通过 com.android.phone 作用域 hook 实现(IMEI/MEID) |
以上 6 项、以及「移花接木 / 乖巧模式 / 应用稳定性维护 / DOL」「微信代收 / 卡片模糊（README 明确无需复刻）」均不计入"可做"分母。

**情景脚本 DSL 评估**：官方「情景」为 JSON+condition DSL（可引用 `btConnectionStateChanged`/`powerConnected`/`screenOn` 等 fact 与 io/hw/profileManager API）。完整支持需内嵌 JS 引擎(Rhino 等)+实现 Thanox 全套 fact/API 面，工作量大且易崩溃，故不引入；本版用固定事件枚举(灭屏/亮屏/充电/断电/耳机插拔/蓝牙连断/解锁/前台App)覆盖官方高频 fact 作为降级（parity「场景」标 🟡）。**条件 DSL facts 已由 `SceneFacts` 统一求值(共享给运行时与情景页「测试当前条件」)：charging/screenOn/screenLocked/lowBattery/powerSave/airplane/wifi/mobileData/bluetooth/headset/nfc/autoRotate；红米实测 airplane、autoRotate 随系统状态翻转 ✅/❌**

收口结论：可等价实现的官方页/行均已按上表落地并真机取证；"不做等价"项均为需 Xposed/专有能力的（微信代收·卡片模糊属 README 排除；其余按“禁用/降级 + 明示需 Xposed”呈现）。此为可核验的覆盖边界。
- 执行后端（2026-12-20 更新）：进程管理数据层已切纯 Xposed——`XposedServer` 在 system_server 采集 `/proc` 并经 hook `ActivityManagerService.onTransact` 自定义 transaction（0x54484E58）返回；app 反射 `ServiceManager.getService("activity")` + `Parcel.transact` 调用。真机 bd6e7d6b 日志 `binder req op=proc`、`proc count=857`，进程管理页显示真实标签/内存/运行时长，设置页后端显示 `Xposed hook`。其余动作类 shell 调用待继续迁入 `runOp`。

- 动作迁移（2026-12-20）：`XposedServer.runOp` 新增 `forcestop`（系统上下文 `ActivityManager.forceStopPackage`）与 `appops`（`AppOpsManager.setMode(opStr,uid,pkg,mode)`）；`AppOps.forceStop/setOp/restrict/allow` 优先经 `thanox_xposed` binder，失败回退 shell。真机 bd6e7d6b 证据：日志 `binder req op=forcestop` 后目标进程消失；日志 `binder req op=appops` 后 `cmd appops get com.camel.corp.universalcopy CAMERA` 返回 `CAMERA: ignore`。`freeze/suspend`、`standby bucket` 待继续迁移。

- 动作迁移（2026-12-20 第二轮）：`runOp` 新增 `suspend/unsuspend`（PackageManager.setPackagesSuspended）、`disable/enable`（setApplicationEnabledSetting）、`standby`（UsageStatsManager.setAppStandbyBucket），并在 binder 入口 `Binder.clearCallingIdentity()` 避免系统服务按 app uid 做权限校验。`AppOps.suspendApp/unsuspendApp/disableApp/enableApp/setStandby` 与 `Freeze.freeze/unfreeze/freezeList` 已改为 binder 优先、shell 回退。真机 bd6e7d6b：`op=suspend` → `dumpsys package ... suspended=true`（再切回 false）；`op=disable` → `enabled=3` 且 `pm list packages -d` 含该包，`op=enable` → `enabled=0`；`op=standby` 已成功调用系统 API；standby 以 shell uid 调 UsageStatsManager 获得强制语义，真机 bucket 10→45→10。剩余：组件级 IFW/任务清理等 shell 调用与 Scene/CleanupService 路径。
- 动作与名单迁移（2026-12-20 第三轮）：`runOp` 新增 `filewrite/fileappend/fileread/filedel`（限定 `/data/system/thanox/` 前缀，写后校验）。`Rules.reapplyAll/applyTemplate/setBootBlocked/setFileList/cleanBackground`、`CleanupService` 的强停/冻结/`foreground_pkg` 写入、`PrivacyRecords` 的读取/清空/开关、`WakeLocks` 的名单读写均改为 binder 优先、shell 回退。真机 bd6e7d6b：`op=filewrite`/`op=filedel` 日志出现，但 `/data/system/thanox` 为 root:root 0755、现有文件 0644，system_server 无 DAC 写权限，写后校验失败会回退 shell（文件由 shell 创建/删除）；读路径可走 binder。standby 以 shell uid 调 UsageStatsManager 已强制生效（bucket 10↔45）。- 名单目录迁移（2026-12-20 第四轮）：新目录 `/data/system/thanox_x` 由 system_server 在启动时 `mkdir` 并 owner=system；`XposedServer.ensureDir` 从旧 `/data/system/thanox` 一次性复制名单。全部 app/hook 路径改为 `thanox_x`。真机 bd6e7d6b：`cheat_log_off` 由 hook 创建（owner system、目录 0777），日志 `op=filewrite`；关闭后 `op=filedel` 且文件消失，证明 filewrite/filedel 已真正由 binder 完成。下一步继续迁组件 IFW/任务清理/Scene 等剩余 shell 调用。- dumpsys 迁移（2026-12-20 第五轮）：`runOp` 新增 `dumpsys` op —— system_server 内通过 `ServiceManager.getService(name)` + `IBinder.dump(pipeFd,args)` 读取，不启动 shell。`WakeLocks.held/history`、`Recents.packages/orderedPackages/foregroundPkg`、`Rules` 的 activity/notification/media_session 读取、`AppOps.isSuspended`、`CurrentActivityOverlayService` 均改为 binder 优先、shell 兜底。真机 bd6e7d6b：Recents 页正常显示 4 个应用，日志 `op=dumpsys`、`dumpsys activity len=10932`。剩余：Rules 的 `ps`、CleanupService 的 runSu/execPriv 段、Ifw/任务清理动作。- IFW/场景/进程读取迁移（2026-12-20 第六轮）：`runOp` 新增 `ifw`（pkg|base64 xml，写/删 `/data/system/ifw/<pkg>.xml`）；`Ifw.regen` 改 binder 优先。`CleanupService` 场景动作 hide/bg_restrict/autostart/wakelock/perm_notify/notif_wake 改为 `fileappend` op（失败回退 execPriv），exempt_pkgs 改 `filewrite`；`Rules.runningNames` 改用 `proc` op（失败回退 ps）。真机 bd6e7d6b：活动管理拦截 MainActivity → `op=ifw` + `ifw write`，规则文件 owner=system；取消拦截 → `op=ifw` + `ifw del`，文件删除。剩余：任务清理/Recents 动作态、CleanupService 其它 dumpsys/execPriv、ProcManage shell 回退。- AppOps 读取/三方包/启动迁移（2026-12-20 第七轮）：`runOp` 新增 `appopsget`（AppOpsManager.getOpsForPackage）、`standbyget`（UsageStatsManager.getAppStandbyBucket）、`pkgmap`（all/third/uid）、`launch`（系统上下文 getLaunchIntentForPackage+startActivity）。`AppOps.readOp/readBucket/launch`、`AppOps.listLaunchable` 与 `Rules`/`CleanupService` 的三方包列表、`TaskClean` 的 notification/media_session/connectivity dumpsys 与 uidmap 全部改为 binder 优先、shell 兜底。真机 bd6e7d6b 打开应用详情后日志：`op=appopsget`×11、`op=standbyget`×1（成功进入 system_server）。剩余：CleanupService 其它 execPriv、Backup/LaunchRules/Recovery 辅助读写、ProcManage shell 回退。- 文件读写迁移（2026-12-20 第八轮）：`Backup.filePkgs/wakeLockLines`、`LaunchRules.readFile/writeLines/setCascade/setEnabled/legacyAskSet`、`Recovery` 名单清空与 wakelock_enabled 写入均改为 `fileread/filewrite/filedel` binder 优先、shell 回退。真机 bd6e7d6b：打开「其他应用」总开关 → `/data/system/thanox_x/openapp_enabled` owner=system；关闭 → 文件删除。剩余：CleanupService 少量 fallback 分支、ProcManage shell 回退、任务动作态。- ProcManage 回退迁移（2026-12-20 第九轮）：`ProcManage.load` 的 shell 回退中，`pm list packages [-3]`、`pm list packages -U`、`dumpsys activity services` 均改为先走 `pkgmap`/`dumpsys` op，binder 都失败才 shell；uid→pkg 兼容 pkgmap 的 `pkg uid` 格式。真机 bd6e7d6b 打开「查看全部应用」触发 `op=pkgmap`，日志 `pkgmap all n=792`。CleanupService 剩余 shell 仅作为 filewrite/fileappend 失败兜底；任务清理/Recents 的强停动作已通过 `AppOps.forceStop` → `forcestop` op。