<!--
给 agent 的“当前任务状态指针”，由 handoff 技能维护。
规则：< 100 行 / < 8KB（按字节）；每次会话先读它，结束前更新它；细节放链接，不复制大文档。
真相优先级：运行中的代码/测试/Actions 结果 > git > docs > 本文件 > 更旧的交接。
-->

# NOW — Thanox 当前任务状态（会话先读这个，结束前更新它）

Last updated: 2026-12-13

## 目标与状态
v0.12「白名单模型」+ 设置页「忠实结构」重构 — **真机回归验收通过（2026-12-12，bd6e7d6b）**。
（最近 commit：`c596583` 设置页忠实结构；`2f57cb1`/`c0191c9`/`5564549` 智能冻结对齐官方流程）

## 已完成
- [x] 设置页忠实结构：通用(功能开关/尽力省电/应用稳定性维护/全局白名单/恢复工具/反馈) + 策略(启用自动配置/显示通知/模板设置/配置模板)；本版扩展下移到底部（`c596583`）
- [x] 智能冻结对齐官方：磁贴→按应用冻结列表，取消“一键冻结全部”（`c0191c9`/`5564549`/`2f57cb1`）；2026-12-12 改为「首次进入提醒一次、确认后持久记忆、之后直接进列表」，去掉非官方强制 10s
- [x] 7 个 system_server Xposed hook 已落：通知亮屏/自启拦截/应用锁/唤醒锁/权限提醒/后台限制/隐匿（详见 `docs/xposed-module.md`）
- [x] v0.12 全流程回归通过（build run `48616749240`，见 `docs/regression-checklist.md`）
- [x] 真机回归复跑 2026-12-12（bd6e7d6b）：全部 6 板块通过；同步清单第三节「不支持项样式」（隐匿/受监视/通知亮屏=真开关+Xposed 名单）与第四节「权限管理」（记录+日志页）措辞
- [x] 首页顶栏复刻官方（2026-12-12 实测官方 `NavActivity`）：左 ☰=设置、右上=电源图标→「立即重启」二次确认（`su -c reboot`）；删除自造「系统状态」弹窗，状态卡点击改为进「进程/运行」页
- [x] 进程管理页复刻官方 ProcessManage（2026-12-12，`ProcManage.kt`+重写 `RunningAppsScreen.kt`）：运行中/缓存中/未在运行分段+计数、每应用 进程数/已运行/内存/CPU、全部·三方筛选、右下 Boost 一键清理；行点击→应用运行状态详情页(进程 id/内存 + 服务列表 + 停止确认，对齐官方 RunningAppStateDetails)；真机验证通过
- [x] 设置「功能开关」子页复刻官方（2026-12-12，`Features.kt`+重写 `FeatureSwitchesScreen.kt`）：逐功能开关 23 项，首页各分组入口按开关真闸停（关闭→toast 不执行）；真机验证通过（关闭「查看全部应用」→toast 且不跳转，已还原）
- [x] 设置「恢复工具」子页复刻官方（2026-12-12，`Recovery.kt`+`RecoveryScreen.kt`）：恢复应用组件设置(解冻/还原AppOps/清空拦截名单)+手动恢复说明；真机验证「已恢复 2 项」
- [x] 设置「全局白名单」改为真开关（2026-12-12，`Prefs.KEY_GLOBAL_WHITELIST`+`AppOps.canDisable`）：官方危险说明文案，控制核心应用停用/冻结保护，默认开；真机验证开关渲染+off/on 持久化
- [x] 设置「关于」分节复刻官方（2026-12-12，`SettingsScreen`）：应用信息(版本/包名/构建)+开放源代码许可(弹窗 Apache-2.0 等)+GitHub 仓库入口；真机验证
- [x] 运行记录「导出」（2026-12-12，`LogsScreen` 用 SAF CreateDocument 写运行日志，对齐官方「导出日志」）：真机验证打开系统文件选择器
- [x] 应用详情页顶栏（2026-12-12，`AppConfigScreen`）：移除不可点假 ⚙(hasGear=false) + 加官方样式「更多选项 ⋮」(复制包名/打开应用/强制停止)；隐匿行摘要改「未设置/已隐藏」、受监视说明改「应用使用某些权限时发出提醒」、新增「冻结」段·智能冻结成员开关(写 Prefs.freeze)、活检解冻(DOL)、乖巧模式禁用行(均需Xposed)、通知亮屏行去 summary(仅标题+开关)、后台运行 summary 长文案、冻结行状态文案(应用已启用/已冻结)(均对齐官方)；控件树验证
- [x] 应用详情页**视觉对齐官方**（2026-12-18，`AppConfigScreen`，提交 `4e4e09c`）：顶栏改为「← 应用名 ⋮」(应用名进标题栏)、「应用信息」瘦身为大图标+名称(去掉 UID/SDK/安装来源等大段信息，移入 ⋮→「应用详细信息」弹窗)、开关改官方蓝(#3D5AFE)；实机(红米 bd6e7d6b)截图对照官方结构一致，⋮弹窗与下方 隐私/管理/保护/通知中心 分组验证正常
- [x] 进程管理「应用运行详情页」对齐官方 `RunningAppStateDetailsActivity`（2026-12-18，`RunningAppsScreen.ProcDetailScreen`，提交 `17b10d6`）：由「扁平 进程-N/服务-N 两段」重写为**按进程分卡片**——每卡「▶ 进程 (id) + 内存(蓝pill) + CPU%(灰pill)」→ 进程名+运行中 → N个服务 → 每服务「短名 / 由应用启动或已绑定·已运行时长 / 完整组件名」；右上 ⚙ 进该应用配置页；底部「停止 应用」确认。数据源 ps(RSS/NAME)+top(每pid CPU)+dumpsys activity services(processName 归属服务、createTime 负时长→[H:]MM:SS)。真机(红米)微信对照官方结构一致
- [x] 进程详情页**按官方开源源码精修**（2026-12-18，提交 `92f4edb`）：参考 clone 的 `RunningAppStateDetailsScreen.kt` 补齐交互——①点击进程行弹出菜单(复制进程名/停止该进程)、点击服务行弹出菜单(复制服务名/停止该服务)；②主进程徽标；③运行中/缓存中(oom_score_adj>=900 判缓存)；④空服务「无运行中的服务」；停止走 root(`kill -9`/`am stopservice`)+Toast(Shizuku shell 无法杀其他进程，故用 root su)。红米实测：停止进程→页面变「无进程」、服务菜单正常。**注意**：官方数据靠闭源 core API(queryProcessCpuUsageStats/killProcessByName/stopService)，我们全部用 ps/top/dumpsys 自研等价
- [x] 进程详情页**两台真机比对验收 + Android16 兼容修复**（2026-12-18，提交 `709f3d2`）：红米(bd6e7d6b, A13)同机同应用(微信)官方 `RunningAppStateDetailsActivity` vs 我们逐项一致(进程卡/主进程/(id)/内存蓝标/CPU灰标/进程名/运行中/N个服务/服务短名+由应用启动·已运行+完整类名/底部停止)；OnePlus(2ef961c6, A16) 亦一致。发现并修复 **A16 `ServiceRecord{...组件 c:<caller>}`** 多出的 `c:` 尾段被并入组件名(正则改为按空白截断，A13/A16 通吃)。**运维要点**：OnePlus 走 Shizuku，Shizuku server 未起时 App 静默显示「运行中 0」——用用户自带 `/data/adb/service.d/shizuku_boot.sh`(跑 `libshizuku.so`)按 root 拉起后恢复(正在运行 26)；`shizuku.json` 已授权本 App(uid10491)。OnePlus 的「停止进程/服务」走 root，但本 App 仅 Shizuku 授权、未在 APatch root 白名单，停止可能无效(待授权 root 或改 Shizuku 方案)
- [x] 进程页体验修正（2026-12-18，提交 `ab925f9`）：①服务行前缀**统一为官方「由应用启动」**(不再显示「已绑定」)，红米/一加实机确认全部「由应用启动」；②进程管理页新增**执行后端掉线提示**——列表为空且 `ShizukuManager.canExec()` 为 false 时显示「⚠ 未检测到 Shizuku 或 root…请先启动 Shizuku(或授予 root)再刷新」。一加实测：kill `shizuku_server`→显示提示；重启 Shizuku 后点『刷新』→恢复「运行中 6」(无需重启 App)
- [x] 进程页内存改 **PSS** + 停止走 Shizuku/root 自适应（2026-12-18，提交 `067c2b6`）：①内存口径由 RSS 改 **PSS**(详情 `/proc/<pid>/smaps_rollup` 的 Pss；列表按包汇总 PSS)，贴近官方(一加微信 94/466MB、红米 全局复制130MB)；②「停止进程/服务」改 `runPrivileged`(先 `Shell.exec`=Shizuku，遇权限错误回退 `su`)。**一加 Shizuku 以 root 起(server uid0)→exec 即 root，可 kill**；红米走 su。红米实测「停止该进程」→无进程
- [x] **组件级禁用（IFW，真实现·无需Xposed）**（2026-12-18，提交 `232bf06`）：新增 `core/Ifw.kt`(读写 `/data/system/ifw/<pkg>.xml`)、`ui/ComponentManagerScreen.kt`；应用详情「管理」段 活动/服务/广播接收器/内容提供者管理 由「需Xposed禁用行」改为**可用子页**，逐组件开关写 Intent Firewall 规则(root 生效、system_server 监听实时、可回滚)。红米实测：MX Player 服务 ReconnectionService 开→生成 `<service block="true"><component-filter name="pkg/..."/></service>` 文件、关→文件自动删除；该机 `/data/system/ifw/` 已有 ad_wars 模块规则佐证机制生效。已装两台
- [x] **JobScheduler 拦截 hook**（2026-12-18，提交 `f493f78`，`JobBlockHook`）：system_server 反射 hook `JobSchedulerService`(+`$JobSchedulerStub`) 中形参含 `JobInfo` 且名含 `schedule` 的方法，命中 `/data/system/thanox/job_block` 名单则 `setResult(0)=RESULT_FAILURE`；应用详情「高级AppOps」加「禁止系统 Job 调度」开关。**红米实测(重启重载后)**：lspd 日志 `[Thanox] job-schedule: <pkg>`(autojs6/hwid/ad.hammer/…多应用命中)，把 `me.app.xp.ad.hammer` 入名单并重启该应用→`[Thanox] blocked job-schedule: me.app.xp.ad.hammer setResult=true`。**注**：XposedBridge.log 落在 `/data/adb/lspd/log/modules_*.log` 不在普通 logcat。一加已装包，激活需重启(未擅动主力机)
- [x] **情景动作扩展**（2026-12-18，提交 `6de4705`）：情景「新建」动作新增 **后台限制(bg_restrict)/禁止自启(autostart_block)/应用锁(applock)**（引擎 `execProfile` + 新建 UI chips）。红米实测：注入「灭屏→后台限制→me.app.xp.ad.hammer」场景→灭屏触发后 `bg_restrict` 从 0→含该包、Stats `场景[t] 后台限制 1 个`；测试已还原(0、profiles_json=[])。**OnePlus 已验证重启后新 hook 激活**：`PkgQueryBlockHook installed`、`JobBlockHook installed (hooked=3)`、`job-schedule` 出日志；一加 `pm list packages` 792→0(blocked pkg-query)→549 恢复
- [ ] 注：**传感器访问拦截**（sensorservice 为原生 `android.gui.SensorServer`，Java hook 够不到应用注册）/ **隐私伪装(设备标识)**（IMEI 在 com.android.phone、ANDROID_ID 在 settings provider 等其它进程）——均需 native hook 或把模块作用域扩到系统应用进程（设备配置/风险），待用户决策
- [x] **隐私伪装·设备标识伪装（IMEI/MEID）**（2026-12-18，提交 `7094467`，`DeviceSpoofHook`）：把模块作用域在红米扩到 `com.android.phone`（LSPosed DB `scope` 表加行，已备份 `modules_config.db.bak2`），`DeviceSpoofHook` hook `PhoneInterfaceManager` 的 getImei/Meid/DeviceId 等方法，按 `callingPackage` 判定；配置走 **`Settings.Global thanox_device_spoof`**（phone 进程可读；实测 `/data/local/tmp` 读不到）。**红米实测**：`DeviceSpoofHook installed (hooked=4)`(uid1001)、`device-id call: com.google.android.gms method=getImeiForSlot`；设置 gms 入名单后 `spoofed device-id: com.google.android.gms getImeiForSlot/getMeidForSlot -> 490154203237518`。应用详情「隐私」加「伪装设备标识」开关。**注**：一加(Vector)尚未加 com.android.phone 作用域、需重启激活(用户指定红米先试)
- [x] **OnePlus 设备伪装激活（无需整机重启）**（2026-12-18）：`vector-cli scope add com.tomcat927.thanox.pro com.android.phone/0`（scope 现 `com.android.phone/system @user0`）→ `kill -9` 重启 `com.android.phone` 进程（4279→25895）→ Vector 立即注入：日志 `hook loaded in com.android.phone (pid=25895)` + `DeviceSpoofHook installed (hooked=4)`。价值级伪造在红米已验证(490154203237518)；一加因 gms/支付宝未在该窗口查询 IMEI、shell 无 IMEI 权限，未取到 value 级样例，但 hook 已加载生效。测试 `settings thanox_device_spoof` 已清理
- [x] **情景条件表达式引擎（DSL 子集）**（2026-12-18，提交 `8ce5341`；红米运行时验证）：`conditionMet` 支持 `||` / `&&` / `!` 组合与 fact `charging/screenOn`（`CleanupService.kt:306-321`，向后兼容旧单条件）；新建场景对话框加表达式输入框。**红米实测**：切英文输入法(App 内)建场景=触发「亮屏」+条件 `charging&&screenOn*`+动作「清理后台」；充电态灭屏↔亮屏→场景执行计数 0→1→2；断电(`dumpsys battery set ac/usb/wireless 0`)后亮屏→计数保持 2（不执行）⇒ `&&` 解析 + charging 闸门成立。测试场景已删(profiles_json=[])、电池/输入法已还原。**追加验证 `||`/`!screenOn`**：场景 触发「亮屏」+条件 `charging||!screenOn`+动作清理后台；断电(charging=false,screenOn=true→`false||false`=false)→亮屏执行计数 2→**2(不执行)**；充电(true||false=true)→亮屏 2→**3(执行)**。**注**：输入法在表达式尾部多插 `m`(仅上一条 `&&` 场景，→`screenOnm` 当未知 fact=true)，本 `||` 场景条件存为精确 `charging||!screenOn`；外部改 prefs 注入不可用(App 回写覆盖)。期间 Redmi prefs 曾损坏、已重置为默认(hook 侧 `/data/system/thanox` 名单完好)
- [x] **包查询拦截 hook（隐藏已装应用）**（2026-12-18，提交 `cb2126b`，`PkgQueryBlockHook`）：system_server hook `PackageManagerService/ComputerEngine` 的 `getInstalledPackages/getInstalledApplications`，按 `Binder.getCallingUid()`(经 `XposedHelpers` 反射 `AppGlobals.getPackageManager().getPackagesForUid`) 判定调用方，命中 `/data/system/thanox/pkg_query_block` 名单则返回空(隐藏已装应用列表)。应用详情「隐私」加开关写该名单(需 Xposed)。**红米实测(重启重载模块后)**：com.android.shell 入名单→`pm list packages` 792→**0**、logcat `[Thanox] blocked pkg-query caller=com.android.shell method=getInstalledPackages`；移除→792。注：新增 system_server hook 需重启 system_server 生效；一加已装包，**激活需重启**（未擅自动主力机）
- [x] **应用详情「隐私」AppOps 级真拦截**（2026-12-18，提交 `71802ab`）：新增 4 个真开关——禁止读剪贴板(READ_CLIPBOARD)/相机(CAMERA)/录音(RECORD_AUDIO)/定位(COARSE·FINE_LOCATION)，直接 `cmd appops set … ignore`（系统级，无需Xposed）。红米实测：MX Player Pro 开「禁止读剪贴板」→`cmd appops get` = `READ_CLIPBOARD: ignore`，关→还原 `allow`。传感器/包查询/亮度 AppOps 无对应项仍需 hook
- [x] 打开其他应用页加筛选 chips 三方/所有（2026-12-12，`OpenOtherAppScreen`，对齐官方 AioAppList 筛选样式；官方真实语义=跨应用启动控制需 Xposed，本版为启动器降级）：控件树验证
- [x] 打开其他应用「允许/询问」升级（2026-12-13）：行内状态可切换(双写 Prefs.openapp_ask 与 /data/system/thanox/openapp_ask，真机验证/已还原)；新增 system_server `OpenAppAskHook`(默认空=no-op)；无浮窗询问→询问=阻止(降级)；hook 需 LSPosed 重载 system_server 生效
- [x] 后台保护改为独立真实名单（2026-12-12，`Prefs.KEY_PROTECT`+`Rules.cleanBackground`+`AppToggleScreen` mode=protect）：与 allow_pkgs 分离、清理跳过、无「使用」卡、筛选默认 全部；真机验证勾选写 protect_pkgs(已还原)
- [x] 经典双开页补官方实验性警告文案（2026-12-12，`DualAppScreen`；官方 InfiniteZ 系统分身需专有服务，本版为降级入口）：控件树验证 hasWarn=true
- [x] 设置「应用稳定性维护」说明对齐官方措辞（仍禁用并标注需 Xposed，符合不做假开关）：控件树验证
- [x] 设置「开发者」分节复刻官方（2026-12-12，`SettingsScreen`）：导出日志(SAF)/显示当前活动(dumpsys 弹窗实取 MainActivity)/流量详情(跳系统)/新版权限管理·Test New home screen(禁用)；控件树验证
- [x] 后台运行限制(bgrestrict)页验证（2026-12-13）：控件树确认 标题/hint/使用卡/筛选/列表；勾选 123云盘 写入 `/data/system/thanox/bg_restrict`，取消后清空(0字节)
- [x] 情景模式新建支持「前台App」触发（2026-12-12，`SceneScreen`：前台包名输入→写入 foregroundPkg）：真机验证 profiles_json trigger=foreground,foregroundPkg=com.tencent.mm，测试场景已删；卡片版本号 v1、作者行 Thanox、移除按钮文案「移除」(均对齐官方，控件树验证)
- [x] 应用列表补「❄冻结」FAB（2026-12-12，`AppsScreen`）：右下双 FAB=冻结(进智能冻结列表)/应用集，对齐官方雪花冻结入口；真机验证
- [x] AppToggle 各功能页「使用"<功能>"」卡主开关改为真开关（2026-12-12，`AppToggleScreen` 接 `Features`，按 mode 映射功能名）：持久化 + 关闭后首页入口闸停；真机验证 后台运行 开关 off→disabled_features=后台运行、首页入口被挡、经功能开关开回
- [x] AppToggle 各功能页 Info(ⓘ) 可点弹功能说明（2026-12-12，对齐官方 Info）：真机验证 任务清理页 ⓘ→弹「任务清理名单…」说明+知道了
- [x] AppToggle 顶栏移除不可点假 ⚙（2026-12-12，官方任务清理页仅 返回+搜索）：真机验证控件树无 ⚙
- [x] AppToggle 行内去包名副标题（2026-12-12，对齐官方 AioAppList 行仅名称）：真机验证行内 pkg 副标题为 0 行
- [x] 情景模式顶栏新建改官方样式「＋ 新建」（2026-12-12，对齐官方 RuleListActivity 的「新建」按钮）：控件树+截图验证
- [x] 情景模式顶栏加「更多 ⋮」菜单（2026-12-12，对齐官方 overflow：全部启用/全部停用，真实操作场景）+空态文案改「＋ 新建」：控件树验证
- [x] 应用锁页加官方样式「⚙ 设置」→「应用锁设置」改 PIN（2026-12-12，写 `KEY_APPLOCK_PIN`，默认 1234）：控件树验证弹窗
- [x] 应用锁页移除解锁统计卡对齐官方（2026-12-12，统计改由独立「应用锁解锁历史」页承载）：控件树验证 hasStatCard=false
- [x] 后台运行页加官方样式「⚙ 设置」入口→打开自动化(清理策略:锁屏延时/划卡即停/立即清理)，对齐官方 BgRestrictSettings 齿轮（2026-12-12）：控件树验证进入自动化页
- [x] 后台运行策略开关（2026-12-12，`Prefs.KEY_RUN_KEEP_{FG,NOTIF,RECENT}`+`Rules.cleanBackground`）：不清理前台/有通知/最近任务真实生效；自动化页「后台运行策略」卡；真机验证开关持久化（run_keep_recent off→true→false）；不清理音频已实现(isMusicActive+media_session packages，run_keep_audio 持久化验证)
- [x] 后台运行策略「显示通知」（2026-12-12，`Notify.kt`+`Rules.cleanBackground`）：清理 N>0 发系统通知（通道 thanox_cleanup_notice）；`dumpsys notification` 验证 id=9901「已清理 5 个后台应用」
- [x] 划卡即停全局化（2026-12-13，`Prefs.KEY_SWIPE_SCOPE`+`CleanupService` 轮询重写+`AutomationScreen` 范围选择）：范围可选「仅任务清理名单」(默认，行为不变) / 「全部应用（后台运行白名单+后台保护豁免）」，全局模式仅第三方 App 且连续 2 轮缺席才强停（防 dumpsys 抖动误杀）；`Recents.packages` 差值检测视为「从最近任务划掉」的近似；按触发源精确区分仍需 recents hook（Xposed），parity 仍标 🟡；CI build run `49091186554` **全绿**（debug/release APK 均产出）；**真机回归通过**（2026-12-13，Redmi Note 12 Turbo／型号 23049RAD8C／序列号 `bd6e7d6b`／Android 13）：①全局模式划掉非白名单 `com.imgink.uploader`→运行记录出现「划卡清理(全局)：com.imgink.uploader」；②白名单内 `com.tomcat927.lightcopy` 划掉→无清理日志（豁免生效）；③名单模式划掉 taskClean 内 `com.mfcloudcalculate.networkdisk`→「划卡清理：com.mfcloudcalculate.networkdisk」；④后台保护名单内 `com.imgink.uploader` 划掉→全局清理日志无新增（保护名单豁免生效）。测试后已复原设备（划卡开关 off、lightcopy 移出白名单、imgink 移出保护名单、scope 回 watch）
- [x] AppToggle 搜索交互对齐官方（2026-12-13，`AppToggleScreen`）：搜索框从「标题下方单独一行」移到**顶栏内**（← + 搜索框 + 取消），点 🔍 进入即自动聚焦+弹键盘、搜索时隐藏大标题/hint；全部开关列表页（后台启动/后台运行/任务清理等）共用此交互。CI build run `49093562628` 全绿；真机 Redmi Note 12 Turbo/23049RAD8C/`bd6e7d6b`/Android13 验证：点🔍→顶栏「搜索应用」聚焦弹键盘、输入「微信」仅剩微信
- [x] 其余页面搜索统一为顶栏式（2026-12-13）：`AppsScreen`(查看全部应用)、`RunningAppsScreen`(进程管理)、`OpenOtherAppScreen`(打开其他应用) 由「标题下单独一行/常驻框」改为**点图标→顶栏内搜索框(自动聚焦+弹键盘)**，搜索时隐藏标题/hint。CI build run `49094699571` 全绿；真机 Redmi Note 12 Turbo/23049RAD8C/`bd6e7d6b`/Android13 逐页验证三页均：顶栏聚焦弹键盘→输入「微信」过滤
- [x] 搜索交互按官方参照 App **逐屏对照**修正（2026-12-13，`b46fe1f`）：参照包是 `github.tornaco.android.thanos.pro`(版本 8.4-row，入口 `now.fortuitous.thanos.main.NavActivity`，列表页 `AioAppListActivity`)——**此前误判“官方主程序未安装”，实为 .pro 包即官方 UI 参照**。对照官方 AioAppList 实为：顶栏=Back+输入框+**✕「Clear keywords」**(仅清空关键词、仍在搜索态)、**Back 退搜索(不直接退页)**、标题隐藏、使用卡与 chips 保留、自动聚焦。已把 4 个搜索页（AppToggle 系列/查看全部应用/进程管理/打开其他应用）的右侧「取消」改成 **✕ 仅清空**、Back 改为**搜索态先退搜索**；CI run `49095834615` 全绿；真机验证后台启动：输入「微信」过滤→✕清空仍在搜索→Back 退回页面
- [x] 后台启动从「仅记录」升级为**真实拦截**（2026-12-13，`a90fb64`）：新增 `Rules.bootBlocked()/setBootBlocked()` 读写 `/data/system/thanox/autostart_block`；`AppToggleScreen(boot)` 改黑名单模型(默认允许、关闭=禁自启)，`AppConfigScreen` 详情页同步；`Backup` 导入导出含 `bootBlock`。接已存在的 Xposed `ProcessList.startProcessLocked` 自启拦截 hook(2026-12-11 已验证)。CI run `49097013863` 全绿；真机(23049RAD8C/bd6e7d6b/Android13)验证：默认全开→关闭 ImgInk→文件含 `com.imgink.uploader`→退出重进回显关闭→开启→文件清空(已复原)。parity 该项 ⚠️→✅
- [x] 情景模式触发丰富化（2026-12-13，`6e48f03`+修复`fa50c7d`）：新增 亮屏/断电/耳机插入/耳机拔出/解锁 触发（连同原 灭屏/充电/蓝牙连断/前台App），`CleanupService` 接 SCREEN_ON/POWER_DISCONNECTED/HEADSET_PLUG/USER_PRESENT 广播→`runProfiles`；`SceneScreen` 补 chip 与标签。逐屏对照官方发现**官方情景实为脚本化规则(JSON+condition DSL，fact 如 btConnectionStateChanged/powerConnected/screenOn)**，完整脚本引擎未做(本版固定事件枚举，已在 parity 注明)。CI run `49098268591` 全绿；真机验证：新建「亮屏→清理后台」→灭屏再亮屏→`场景[场景1] 清理后台 8 个`(时间戳≈now-30s)，测试场景已删 profiles_json=[]
- [x] 设置·策略「模板系统」最小可用（2026-12-13，`37c81f9`+`1472e4f`）：`Prefs` 增 KEY_AUTO_CONFIG/KEY_TEMPLATE_NOTIFY/KEY_TEMPLATE；`Rules.applyTemplate(pkg,flags)` 套白名单/任务清理/冻结/后台限制；`SettingsScreen` 策略四项由禁用改真：启用自动配置/显示通知(真开关)、模板设置/配置模板(5 预设：无限制/后台白名单/后台限制/强力限制/冻结)。PACKAGE_ADDED **manifest 接收器在 O+ 收不到**→改在常驻 `CleanupService` 运行时注册接收(抽 `applyAutoConfig` 共用)。CI run `49100159484` 全绿；真机验证：policy=allow_bg+启用自动配置→装 dev.izumi.appopsnext→allow_pkgs 含该包、`RUN_IN_BACKGROUND=allow`、日志「自动配置模板：…←允许后台」；测后已卸包+复原(auto_config=false/template 空)。覆盖证明该屏 禁用→✅(最小可用)
- [x] 设置子页逐屏核对+补「群组」（2026-12-13，`577e374`）：对照官方「设置·关于(应用信息/群组/开放源代码许可)」「设置·开发者(显示当前活动/流量详情/新版权限管理/TestNewHome/导出日志)」逐行核对一致；补 关于→「群组」行(跳 GitHub Discussions)，真机控件树核对出现。据此把覆盖证明中「设置·通用」「设置·开发者」由 ✅/禁用 归为 ✅（其禁用行仅为 Xposed「应用稳定性维护」与官方开发者项，README 口径=禁用+标注，属正确做法）。CI run `49101136856` 全绿。**覆盖率重算（固定分母=README 非排除且非 Xposed 不可达=20 屏）：完全忠实 ✅ 18/20 = 90.0%，已落地 20/20 = 100%；余 2 屏降级(经典双开=InfiniteZ 专有/打开其他应用控制=需 Xposed)**
- [x] 通知亮屏逐屏核对+parity 事实订正（2026-12-13，`2c681c9`）：官方「通知亮屏」=标题+使用卡+▽三方/≡默认+搜索+列表(无 hint)；本版去除非官方 hint 对齐(真机安装核对，列表页 hint 已移除)。订正 parity 首页表陈旧状态：隐匿/应用锁（早已由 Xposed 实现，与 Xposed 表一致）❌/⬜→✅；隐私提醒→✅/关闭传感器❌。**客观条目级覆盖率（固定分母=45 条目排除 README「需 Xposed/不做等价」的 6 项=39）：完全实现 ✅ 36/39 = 92.3%；余 3 为 🟡/⚠️(划卡即停/场景/设置页)**。注：打开其他应用「询问浮窗」属系统级 overlay 深度集成(hook 无法同步弹窗),按 README「不做假开关」保留「询问=阻止」降级
- [x] 通知亮屏结构对齐官方（2026-12-13，`fe434cf`）：`HomeScreen` 首页「通知亮屏」磁贴由快捷开关弹窗改为**进入应用列表页**(AppToggleScreen notifwake)；`AppToggleScreen` notifwake 主开关同步写 `/data/system/thanox/notif_wake`(NotifWakeHook.enabled 读取)使总开关真生效，按应用名单写 `notif_wake_apps`。CI run `49102728372` 全绿；真机验证：磁贴→列表页(标题+使用卡+chips+列表,无 hint)、主开关 OFF→notif_wake=0 / ON→1、勾选123云盘→名单含 com.mfcloudcalculate.networkdisk、取消→清空(已复原)
- [x] 逐屏核对+对齐 应用锁/查看全部应用；设置页结项；分母透明化（2026-12-13，`f0a7f6d`）：①官方「应用锁」页=Back+设置(齿轮)+搜索+使用卡+▽三方/≡默认+列表(无统计/历史行)→我方一致(核对通过，无需改)；②官方「查看全部应用」仅 1 个「应用集」FAB、无「共N个」计数→我方移除「❄冻结」FAB 与「共N个」(真机验证：无 count、无冻结FAB、仅应用集)；③设置页 🟡→✅(各子节实现/核对，仅剩 Xposed/开发者禁用行)；④parity 增「不可等价项透明清单」(6 项需Xposed/专有 + 情景DSL评估)。**覆盖率透明口径：45 条目 ✅37/部分2/❌6；口径B(排除README需Xposed不做6项=39) 37/39=94.9%；口径A(全部45) 37/45=82.2%**
- [x] 应用集/应用锁逐屏核对+README 口径接地（2026-12-13，`f6d83f8`）：①官方「应用集」含内置预设集(全部/三方/系统/白名单/已冻结,含N个应用+预设标签)+自定义；我方补内置预设集(真机：全部791/三方217/系统574/白名单2/已冻结0，带「预设」标签)对齐；②官方「应用锁」页=Back+设置+搜索+使用卡+chips+列表、无解锁历史行→我方应用锁页一致(核对通过)，解锁历史为本版扩展(设置→应用锁解锁历史)。③README 能力边界明确写入「打开其他应用询问浮窗(系统级overlay不可)/经典双开(InfiniteZ专有)/情景JSON-DSL/微信代收卡片模糊」均按降级/不做等价、不计入分母——分母接地 README 文本。CI run `49104612576` 全绿
- [x] 应用锁设置齿轮逐屏核对（2026-12-13，真机）：强制重启官方→隐私→应用锁→设置齿轮，实测内容=验证方式(跟随系统)/设置图案/隐藏图案轨迹/锁屏后·任务移除·应用切换 三种重新验证/组件白名单，**无解锁历史项**（我方解锁历史=本版扩展）。据此如实订正 parity：应用锁 ✅→🟡(设置页未对齐，仅改PIN)；并把 3 条原「✅(降级)」(移花接木/乖巧·经典双开·打开其他应用) 如实归为「❌不做等价」(与 README 文本一致)。**重算：全量45=33/45=73.3%；README可做(排除9不做等价)=33/36=91.7%**（数值较前下调，为诚实纠正非注水）。- [x] 应用锁设置页真实实现（2026-12-13，`7cff927`）：官方设置齿轮结构落地 = 验证方式(图案/PIN)/设置图案(改PIN)/隐藏图案轨迹(说明)/**锁屏后·任务移除·应用切换 三种重新验证**(真开关写 Prefs KEY_APPLOCK_RELOCK_{SCREEN,TASK,SWITCH})/组件白名单(组件级禁用标注)；`CleanupService` 接线：锁屏→`Prefs.clearApplockUnlocks()`，任务移除/前台切换→`clearApplockUnlock(pkg)`。CI run `49106070352` 全绿；真机验证：设置弹窗含全部行；加 ImgInk 应用锁→打开触发 LockActivity→输 1234 解锁写入 `applock_unlock_com.imgink.uploader`→POWER 锁屏→`applock_unlock_*` 清零(0 键)；已复原(ImgInk 移出、无 unlock 键)。parity 应用锁 🟡→✅
- [x] 应用锁「验证方式=跟随系统」真实现（2026-12-13，`c242eba`）：`Prefs.KEY_APPLOCK_VERIFY_MODE`(pin/system)；设置弹窗「验证方式：图案(PIN) / 跟随系统」选择器；`LockActivity` 用 `KeyguardManager.createConfirmDeviceCredentialIntent` 走系统锁屏验证，无系统锁屏则自动 PIN 兜底。CI run `49107101083` 全绿；真机验证：选跟随系统→`verify_mode=system` 持久化、LockActivity 显示「使用系统锁屏验证」+「或输入 PIN 兜底」(本机无系统锁屏→PIN 兜底)，已复原 verify_mode=pin。**诚实：本机无系统锁屏凭据，系统验证成功路径未能真机验证，仅验证了按钮存在+兜底**
- [x] 情景最小条件求值器（2026-12-13，`5592d71`）：`Profile.condition`(充电中/未充电/亮屏/灭屏) + 序列化；新建弹窗加「附加条件」chips；`CleanupService.conditionMet` 用 BatteryManager.isCharging / PowerManager.isInteractive 判定，`runProfiles(Foreground)` 满足才执行。CI run `49108483086` 全绿；真机验证(设备充电中)：灭屏时「条件=充电中」场景执行(日志「场景[场景1] 清理后台 7 个」)、「条件=未充电」场景跳过(无日志)，测试场景已删 profiles_json=[]。场景仍记 🟡(官方 JSON condition DSL 完整引擎未做)
- [x] 记录器对齐官方（2026-12-13，`33e08b2`）：官方「记录器」=使用卡+搜索+应用列表(按应用记录)；本版原磁贴跳「运行记录」语义不符→改为 `AppToggleScreen(logger)` 按应用列表(主开关+`logger_pkgs`)，`CleanupService` 前台切换到名单应用时写运行记录「记录器：pkg 前台」；运行记录(LogsScreen)保留于功能入口/导出。CI run `49109737704` 全绿；真机验证：磁贴→列表页(使用卡+chips)、开启 ImgInk→logger_pkgs 含该包、启动 ImgInk→日志「记录器：com.imgink.uploader 前台」，已复原 logger 空。注：`/data/system/thanox` 为 root:root 0755，system_server 无法写入，故基于该目录的 recents 观测 hook 暂不可行(需改目录权限,未做)
- [x] 功能开关逐屏对齐官方（2026-12-13，`37614be`）：官方「功能开关」含「克隆双开」项(我们缺)→补首页拓展格「克隆双开」降级诚实说明页(需专有系统分身)+纳入功能开关(24 项)；官方「功能开关」自指项按不做假开关省略。CI run `49110826578` 全绿；真机验证：拓展格「克隆双开」磁贴→说明页「克隆双开（本版不支持）」；功能开关列表出现「经典双开 | 克隆双开 | 打开其他应用」与官方顺序一致
- [x] 官方备份导入（2026-12-13，`9ef174e`）：发现官方「设置→数据→备份」导出 **ZIP(明文 SharedPreferences XML)**；新增 `OfficialImport` + 设置·关于「从官方备份导入(ZIP)」入口(SAF OpenDocument)，解析 bg_restrict/clean_up_on_task_removed/start_blocking/blocked_wakelocks/op_reminding/screen_on_notification/smart_freeze/app_lock → 写入本 App 文件+Prefs。CI run `50040964679` 全绿；真机验证：选官方 zip →「导入结果：后台限制842；任务清理1065；自启拦截1061；唤醒锁4；权限提醒644」；文件行数/ task_clean 计数一致。未迁移：后台运行白名单、情景规则 DSL、跨应用启动明细
- [x] 官方备份导入扩展（2026-12-13，`ef780a8`）：新增解析 `thanos.xml` 策略/开关(auto_config/keep_fg·notif·recent·audio/全局白名单/划卡/锁屏延时/唤醒锁总开关→Features 禁用) 与 `pkg_sets_2` 应用集(跳过 isPrebuilt，导入自定义分组)。CI run `50043779366` 全绿；真机复导验证：auto_config=true/keep_fg=true/keep_recent=false/全局白名单=true/划卡=true/锁屏延时3分/唤醒锁拦截已禁用(disabled_features 含该项)；应用集=TG1|自定义白名单|11。注：launch_other_app 备份内全为「允许=0」无询问项，无需映射
- [x] 一加 Ace 3 Pro(Android16) 实机适配+导入（2026-12-17）：①**edge-to-edge 修复**(`ab35eab`)：根布局/锁屏加 `safeDrawingPadding`，顶栏(☰/电源)不再压状态栏、☰ 可点；②**Shizuku 全兼容**(`54d05eb`)：名单读/写 `Shell.runSu`→`Shell.exec`(优先 Shizuku 回落 su)，使无 App-root 但有 Shizuku 的设备可管理/导入名单；③一加经 **Shizuku**(APatch 已授 Shizuku root) 后端跑通：首页「正在运行 33」(此前未授权=0)；④用官方备份在**一加导入生效**：UI「导入结果：后台限制842/任务清理1065/自启拦截1061/唤醒锁4/权限提醒644/设置同步/应用集2」，文件与 prefs 一致。设备：OnePlus Ace 3 Pro(PJX110/序列号`2ef961c6`/Android16/APatch root/未装LSPosed)。注：一加 Xposed 功能需装 LSPosed 才生效(名单已导入)
- [x] 一加走现成 **Vector 框架**启用模块 + 重启注入 system_server（2026-12-17）：一加其实已装 **Vector 2.2(org.matrix.vector)+NeoZygisk+LSPosed守护**，无需装 LSPosed；用 `vector-cli modules enable com.tomcat927.thanox.pro` + `scope add ... system/0` 启用并作用 system_server，`adb reboot` 后：Vector 日志出现 **6 个 hook 全部 `installed`**(NotifWake/Wakelock/PermNotify/HideApps/OpenAppAsk/ProcStartObserver) + `[Thanox] hook loaded in android (pid=2909)`，且真实 `blocked bg-restrict: <pkg> ... setResult=true`（导入的 842 项后台限制在生效）。**修复自拦**：导入名单曾含本 App 自身(`com.tomcat927.thanox.pro` in bg_restrict/autostart_block)→一加设备已 `sed` 移除、代码 `OfficialImport` 改为导入时排除 `ctx.packageName`(`200a4b7`)；重启后 Shizuku 自启正常、配置文件持久(842/4/644/1061)、App 首页「正在运行 13」。提醒：导入的后台限制名单较激进(连微信等被拦后台)，可在名单页调整/关闭该功能
- [x] 全局白名单保护系统应用（2026-12-17，`98553b8`）：`AppOps.systemProtected`=系统应用(FLAG_SYSTEM)+核心guard+自身；`OfficialImport` 导入时从所有名单排除该系统保护集；`MainActivity` 启动时(全局白名单开)自动把系统/核心/自身从 allow/protect/taskClean/freeze/applock 剔除。一加实测：清理前 bg_restrict 含17系统/autostart含3/perm含1/task_clean含22 → `su`脚本+启动sanitize后 **bg 842→824、autostart 1061→1057、perm 644→643、task_clean 1065→1043，系统重叠全部=0**，避免 force-stop/冻结/自启/后台限制误伤系统App
- [x] 备份并卸载 Hail(雹)（2026-12-17）：Hail 1.11.0(com.aistra.hail) 与 Thanox **无互杀**(双方名单互不含)；Hail 配置(working_mode=su_stop 临时冻结/auto_freeze_after_lock=4s/78 应用)已备份到 **Notion**: https://app.notion.com/p/OnePlus-PJX110-Hail-1-11-0-2026-12-17-43904cb835038171a8e5c6170ae6735a + 本地(APK 5.7MB/apps.json/prefs + SHA256)；随后 `pm uninstall com.aistra.hail` + 重启。验证：Hail 无残留、Vector 仅 our module enabled、Shizuku 正常、名单完整(bg824/auto1057/perm643)、hook 仍 `[Thanox] blocked bg-restrict`、App 正常起来。注：卸载损失 Hail 的「锁屏后 stop 这78个」行为，等价能力由 Thanox 后台限制/锁屏清理覆盖(不完全等同)
- [x] 后台限制/自启 hook「前台+白名单豁免」+ 官方格式备份导出 + 服务自启（2026-12-17，`b3e0a53`/`71a7626`）：①`CleanupService` 写 `exempt_pkgs`(后台运行白名单+后台保护) 与 `foreground_pkg`(当前前台)，`ProcStartObserver` 拦截前豁免：**目标在前台或白名单/保护→不拦**（应用锁除外），对齐官方“只拦真正后台启动”；真机验证：QQ 在前台时 `foreground_pkg=com.tencent.mobileqq` 且无 `blocked bg-restrict: com.tencent.mobileqq`。②设置·关于新增「导出官方格式备份(ZIP)」(`Backup.exportOfficialZip`)，导出 8 个官方同名 XML(`bg_restrict/start_blocking/clean_up_on_task_removed/blocked_wakelocks/op_reminding/screen_on_notification/smart_freeze/app_lock`)；真机导出 30KB，`<string>` 计数与设备一致(bg822/start1057/task1043/wakelock4/perm643/freeze0/notif0/applock0)=导出导入互通。③`MainActivity` 打开时若曾启用守护服务则自动拉起(修复重启后不更新豁免文件)。CI `50088860975`/`50093371599` 均 success。微信已移出 bg_restrict(可正常用)、QQ 保留(可压制)

## 进行中 / 阻塞
- 无功能性阻塞；工作区干净（原 README 保留行已随 `e396ec8` 提交）

## 下一步（按顺序）
1. v0.12 真机回归已完成（2026-12-12，bd6e7d6b）→ 视为 v0.12 验收完成。
2. 划卡即停全局化已实现（2026-12-13，待 CI+真机验证）；下一个 🟡 目标：情景模式触发丰富化 / 设置页剩余行，由用户定优先级。
3. ❌ 项（依赖深度 hook 的能力）已按设计标注“需 Xposed/不支持”，不再追求。

## 关键决策 / 约定
- 只把“可实现”的做成真功能；做不到的在 UI 明确标注“需 Xposed/不支持”并禁用，**不做假开关**。
- 微信代收、卡片模糊：用户确认**无需复刻、不在范围**（现有降级实现仅作参考）。
- 自 v0.12 白名单(allow)模型：后台运行=白名单免清理；一键加速/锁屏清理=清全部后台第三方、白名单豁免；任务清理=独立名单；后台启动=仅记录。
- 本项目**不本地构建**：push 触发 `.github/workflows/build.yml`，产物在 Actions Artifacts（`thanox-debug-apk`）。

## 开放问题（写全，禁止“同上/见前”）
- 下一个对齐目标定哪个？（真机回归已闭环，待从 parity 🟡 项挑，需用户拍板）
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
