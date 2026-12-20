# Thanox 个人版 · Xposed / LSPosed 模块方案

## 背景
纯 Shizuku/root（appops/am/pm）无法实现自启拦截、后台/唤醒锁拦截、权限提醒、通知亮屏、隐匿/应用锁等——这些都需要 **Xposed hook**。
本机（红米 Note 12 Turbo，`bd6e7d6b`）已装 **Magisk(alpha) + Zygisk + Zygisk-LSPosed**，具备加载 Xposed 模块的能力。

## 官方 Thanox 如何实现（已核实，APK 实测 + 源码）
- 许可：**Apache-2.0**（可参考/复用，需署名）
- 编译依赖：**经典 Xposed API 82**（官方仓库自带 `android/android_sdk/xposed-api-82.jar`）
- 自建抽象层 `patchx-lib`：
  - `IXposedHook`（钩子接口）
  - `ISystemServerLoaded`（system_server 加载完成时注册钩子）
  - `IPackageLoaded`（按目标包注入时注册钩子）
  - `XposedRuntime` / `XposedAdapter` / `Hooks.kt` / `XposedLogger`
  - 注解处理器 `@XposedHook`（`xposed_hook_annotation` + `xposed_hook_compiler`）自动生成钩子注册表
- 装机 Pro 版打包为**新版 LibXposed 模块**：`META-INF/xposed/{module.prop,java_init.list,scope.list}`
  - `module.prop`: `minApiVersion=53 targetApiVersion=100 staticScope=false`
  - `java_init.list`: `...services.xposed.LSPosedHookEntry`
  - `scope.list`: `system`（注入 system_server）

## 我们的落地方案（当前进度）
1. 采用与官方同源的 **xposed-api-82.jar**（已 vendor 到 `app/libs/xposed-api-82.jar`，`compileOnly(files(...))`）
2. AndroidManifest 声明经典模块元数据：
   - `xposedmodule=true` / `xposeddescription` / `xposedminversion=82` / `xposedscope=@array/xposed_scope`
3. `app/src/main/assets/xposed_init` → `com.tomcat927.thanox.pro.xposed.HookEntry`
4. `HookEntry`（`IXposedHookLoadPackage`）先只打日志验证加载；后续按「ISystemServerLoaded / IPackageLoaded」拆分各功能
5. 默认作用域 `xposed_scope` 仅 `com.tomcat927.thanox.pro`（安全验证，不动系统框架）

### 验证：LSPosed 已识别模块
查询 `/data/adb/lspd/config/modules_config.db` 的 `modules` 表：
```
com.tomcat927.thanox.pro | enabled=0   ← 被识别，待启用
github.tornaco.android.thanos.pro | enabled=1  ← 官方 Thanox
```
说明 APK 是有效 LSPosed 模块。

## 启用步骤（设备端，2026-12-20 已由 mobile-mcp 完成）
1. 用 mobile-mcp `mobile_launch_app` 打开 LSPosed 管理器（`org.lsposed.manager`）→ 模块 tab → 滚动/搜索到「Thanox」（`com.tomcat927.thanox.pro`，描述「Thanox 个人版 Hook 模块（LSPosed）」）
2. 点开详情 → 打开「启用模块」开关（首次会弹 Magisk su 授权）
3. 作用域列表勾选「系统框架 system」（自身 `com.tomcat927.thanox.pro` 已在列）
4. 重启手机（`adb -s bd6e7d6b reboot`，等 `sys.boot_completed=1`）
5. 验证：`su -c 'grep -i thanox /data/adb/lspd/log/modules_*.log'` 或 `/data/adb/lspd/config/modules_config.db` 的 `modules`/`scope` 表

## 2026-12-20 重新启用记录（mobile-mcp）
- 起因：重装 APK 后模块回到 `enabled=0`、scope 空，执行后端仍走 Shizuku/root。
- 用 mobile-mcp 在 LSPosed 管理器启用模块并勾选「系统框架 system」，重启后核验：
  - `modules`：`(7445, 'com.tomcat927.thanox.pro', ..., 1)`
  - `scope`：`(7445, 'system', 0)`、`(7445, 'com.tomcat927.thanox.pro', 0)`
  - 日志：`[Thanox] hook loaded in android (pid=1788)`（system_server uid=1000），随后有 `[Thanox] sensor call` / `serial call` 活动；开机稳定，uptime 正常。
- 后续：把 app 侧 `Shell.exec` 的采数据/动作逐项迁到 system_server hook，先迁进程管理（ProcManage）数据层；重装 APK 后每次复查 enabled/scope。

## 后续路线（逐功能移植，参考官方 patchx 结构）
- 自启拦截：hook `ActivityThread` / `Instrumentation` 或 `ActivityManagerService` 的启动路径（system_server 侧）
- 后台运行限制 / 唤醒锁 / JobScheduler / Service 名级拦截：system_server 侧 hook
- 权限访问提醒（剪贴板/传感器/包查询）：system_server `AppOps`/权限回调
- 通知亮屏：`NotificationManagerService` hook
- 隐匿/应用锁：`PackageManager` / Activity 启动拦截
- 每条 hook 必须窄作用域、可开关、失败不崩目标进程（try/catch + 远程配置）

> 注意：hook 写错会导致目标应用/系统进程崩溃。务必小步、可回滚、真机验证。

## 验证结果（成功）
- 在 modules_config.db 将本模块 enabled=1、scope=com.tomcat927.thanox.pro，重启后 LSPosed 注入成功。
- LSPosed 日志：Loading legacy module com.tomcat927.thanox.pro → Loading class ...xposed.HookEntry → [Thanox] hook loaded in com.tomcat927.thanox.pro (pid=11995)。
- 结论：Xposed 模块骨架端到端可用（识别→启用→注入→HookEntry 执行）。
- 下一步：把 scope 增加 system（注入 system_server）以承载自启/后台/唤醒锁等系统级 hook；逐功能实现。

## 第一个真实 hook 已跑通：通知亮屏（2026-12-11）
- 作用域新增 `system`（注入 system_server），开机稳定无 bootloop：`[Thanox] hook loaded in android (pid=...)`
- 实现：hook `com.android.server.notification.NotificationManagerService` 的 `enqueueNotificationInternal/enqueueNotification`（Android 13/SDK33），afterHooks 时若 `PowerManager.isInteractive()==false` 则 `wakeUp()`（反射调用，全 try/catch 防崩）
- 真机验证（红米 bd6e7d6b）：`mWakefulness=Asleep` → `cmd notification post` → `mWakefulness=Awake`；LSPosed 日志 `[Thanox] notif -> wake screen`
- 当前为全局生效（任何通知、屏灭即亮）；后续按 App/开关精细化

## 自启拦截·第一步（观测）完成（2026-12-11）
- Hook `com.android.server.am.ProcessList.startProcessLocked`（Android13 重载签名：`String(processName), ApplicationInfo, Boolean, Integer, HostingRecord, Integer, ...`）
- 从 `ApplicationInfo.packageName` 取包名，从 `HostingRecord.getType()` 取启动来源
- 实机验证：正确输出 `type=broadcast/service/content provider/activity`，例如
  `proc-start: com.android.deskclock type=broadcast`、`...com.android.inputmethod.latin type=service`
- 纯 after-hook 只读日志（前 100 条限流），零行为改变、零崩溃
- 下一步（第二步·拦截）：命中「包在黑名单 且 type∈{broadcast,service,content provider}」→ beforeHook `setResult(null)` 阻断进程启动；黑名单来自文件（默认空=完全惰性，安全）；再真机验证某 App 被阻止自启

## 自启拦截·第二步（真拦截）完成（2026-12-11）
- 根因：system_server(uid1000) 因 SELinux 读不到 `/data/local/tmp` → 黑名单静默为空。改读 `/data/system/thanox/autostart_block` 解决。
- 拦截逻辑：`ProcessList.startProcessLocked` beforeHook，`dataOf()` 兼容两种重载（ApplicationInfo / ProcessRecord.info.packageName）取包名，`HostingRecord.getType()` 取来源；命中「黑名单 + broadcast/service/content provider」→ `setResult(null)`。
- 真机验证（红米 bd6e7d6b）：`am force-stop` 本应用 + root 发 `BOOT_COMPLETED -f 0x20` → 进程未被拉起（pid 空）+ 日志 `[Thanox] blocked autostart: com.tomcat927.thanox.pro type=broadcast setResult=true`。
- 清空黑名单后 App 正常启动（pid 存在），确认默认惰性、安全。

## 通知亮屏 可控开关（2026-12-11）
- hook 读 `/data/system/thanox/notif_wake`（默认开）；Home「通知中心→通知亮屏」磁贴弹窗开关，经 root 写入该文件。
- 门控真机验证：`notif_wake=0` 屏灭发通知仍 Asleep（不亮）；`notif_wake=1` 屏灭发通知 Asleep→Awake（点亮）。

## 应用锁（禁止打开）hook 完成（2026-12-11）
- 复用 ProcessList.startProcessLocked：名单 `/data/system/thanox/applock_block` 内应用**任何来源（含 top-activity 冷启动）**均 setResult(null) 阻断。
- App：首页「隐私→应用锁」磁贴 → AppToggleScreen(applock) 开关列表，经 root 重写该文件。
- 真机验证：锁住本应用 + force-stop + `am start` → pid 空、日志 `blocked applock: com.tomcat927.thanox.pro type=top-activity setResult=true`；清空后正常打开（pid 存在）。
- UI 写文件验证：在「应用锁」页开启「123云盘」→ `applock_block` = com.mfcloudcalculate.networkdisk。

## 唤醒锁拦截 hook 完成（2026-12-11）
- hook `com.android.server.power.PowerManagerService.acquireWakeLockInternal`（Android13）；从字符串参数用“lowercase 点分包名”正则取真实包名；名单 `/data/system/thanox/wakelock_block` 内 → `setResult(null)` 跳过申请。
- 真机验证：把微信加入名单 + force-stop + 拉起 → 日志多条 `[Thanox] blocked wakelock: com.tencent.mm … setResult=true`。清空后不再拦截。
- App：首页「拓展→唤醒锁拦截」磁贴 → AppToggleScreen(wakelock) 开关列表，经 root 重写该文件。

## 权限访问提醒 hook 完成（2026-12-11）
- hook `com.android.server.appop.AppOpsService` 的 noteOperation/noteOperationUnchecked/startOperation/startOperationImpl/checkOperation；从参数取包名(点分小写正则)与 op code，映射 `AppOpsManager.opToName`；敏感 op(相机/录音/定位/通讯录/SMS/CALL/剪贴板等) 命中名单则记录。
- 名单 `/data/system/thanox/perm_notify`（每行包名，或 "*" 全部；默认空=惰性）。
- 真机验证：perm_notify="*" 后日志出现 `perm-use: com.google.android.gms op=COARSE_LOCATION`、`perm-use: com.android.providers.blockednumber op=READ_CONTACTS` 等。
- App：首页「隐私→隐私提醒」磁贴 → AppToggleScreen(permnotify) 开关列表，root 重写该文件。

## 后台运行限制 hook 完成（2026-12-11）
- 在 ProcStartObserver 增加 `bg_restrict` 名单（`/data/system/thanox/bg_restrict`）：名单内应用的后台来源(service/broadcast/content provider)启动一律 setResult(null) 阻断（等同该应用无法后台运行）。
- 真机验证：本应用入 bg_restrict + force-stop + root 发 BOOT_COMPLETED(-f 0x20) → pid 空、日志 `blocked bg-restrict: com.tomcat927.thanox.pro type=broadcast setResult=true`；清空后正常启动。
- App：设置「功能入口→后台运行限制」→ AppToggleScreen(bgrestrict) 开关列表（root 写文件）。

## 隐匿（隐藏应用）hook 完成（2026-12-11）
- hook `com.android.server.pm.PackageManagerService` 与 `com.android.server.pm.ComputerEngine`(Android13 实际实现) 的 getInstalledPackages / getInstalledApplications / queryIntentActivitiesInternal；afterHook 过滤结果中 `/data/system/thanox/hide_apps` 名单内的包（ParceledListSlice 重建 / List 直接过滤）。
- 真机验证：hide_apps=com.activitymanager → `pm list packages | grep activitymanager` 为空（隐藏），日志 `hide-filter applied: getInstalledPackages/getInstalledApplications/queryIntentActivitiesInternal`；清空名单后重新出现。
- App：首页「隐私→隐匿」磁贴 → AppToggleScreen(hideapps) 开关列表，root 写该文件。

## 应用集整组动作接入 Xposed（2026-12-11）
- AppSetsScreen 分组动作新增：自启拦截/唤醒锁拦截/后台限制/隐藏，一键把整组成员幂等追加进 /data/system/thanox/{autostart_block,wakelock_block,bg_restrict,hide_apps}（root，grep 去重）。
- 真机验证：TG1(360儿童卫士+123云盘) 点「隐藏」→ hide_apps 含两包、`pm list` 查不到；点「后台限制」→ bg_restrict 含两包；清空后 pm 恢复可见。

## 应用锁·真实锁屏页 + 密码校验（2026-12-11）
- 新增 `LockActivity`（Compose）：显示「🔒 应用已锁定 / 应用名 / 输入密码 / 解锁」；PIN 默认 1234（Prefs.KEY_APPLOCK_PIN）。
- 密码校验：错误→提示「密码错误」停留；正确→Toast 解锁成功 + finish。
- 真机验证（红米 bd6e7d6b，vb65）：`am start LockActivity` → 输 0000 → 「密码错误」仍在锁屏；改 1234 → 点解锁 → LockActivity 关闭（topResumedActivity=launcher）。
- 待接：被锁 App 打开时自动弹出该锁屏页（overlay / system_server 触发 + 后台弹页策略），下一步实现。

## 应用锁 自动触发 完成（2026-12-11）
- CleanupService 每 5s 轮询前台(Recents.foregroundPkg)；命中 Prefs.applockLocal 且不在 60s 解锁宽限内 → startActivity(LockActivity, NEW_TASK)。需 FGS + SYSTEM_ALERT_WINDOW(后台弹页豁免)。
- LockActivity 正确 PIN 后写 applock_unlock_<pkg>=now+60s，finish 揭示目标应用。
- AppToggleScreen(applock) 同时维护 Prefs.applockLocal(服务用) 与 /data/system/thanox/applock_block(Xposed 冷启动拦截用)。
- 真机验证（bd6e7d6b, vb66）：锁 com.activitymanager → 打开它 → topResumedActivity=LockActivity（自动弹出，显示 Activity Manager）；错 PIN 0000 → 密码错误停留；对 PIN 1234 → LockActivity 关闭、ResumedActivity=com.activitymanager；stats 记录开→弹锁屏→解锁失败→解锁成功→关；移出名单后打开不再锁。

## 情景模式深化（多条件/多动作）（2026-12-11）
- Profile 升级：新增 `actions: List<String>` 多动作；触发器新增 bluetooth_connected/bluetooth_disconnected（CleanupService 注册 BluetoothDevice.ACTION_ACL_* 接收）。
- execProfile 循环多动作：cleanall(清理后台)/allow_bg(允许后台)/task_clean(任务清理)/freeze(冻结)/hide(写 hide_apps)/clean。
- SceneScreen 新建对话框：多触发(灭屏/充电/蓝牙连/断)+目标应用集(无/某集)+多动作勾选；场景卡描述显示 触发→动作串联。
- 真机验证（bd6e7d6b, vb67）：新建「场景2」灭屏→[清理后台+允许后台+隐藏] 目标 TG1 → 灭屏触发后 allow_pkgs 与 hide_apps 均写入 TG1 两应用；随后删除场景、清空 hide_apps、profiles_json=[] 恢复。

## 权限管理 功能化（记录/观察页）（2026-12-11）
- PermNotifyHook 命中敏感权限(op)时，追加记录到 /data/system/thanox/perm_log（时间 pkg op，行数上限裁剪）。
- PermissionScreen 改为功能页：记录开关(写 perm_notify="*"，并创建 perm_log 666) + 读取 perm_log 展示“近期敏感权限使用记录”，刷新。
- 真机验证（bd6e7d6b, vb68）：开启记录后打开地图/相机 → perm_log 出现 com.google.android.apps.maps FINE_LOCATION / gms COARSE_LOCATION；App「权限管理」页逐条展示（截图）；关闭记录并清空日志。

## 应用详情 应用信息增强（视觉/信息对齐）（2026-12-11）
- 应用信息区补：UID / 目标SDK / 安装来源(installerPackageName) / 安装时间 / 更新时间（真 PackageManager 数据）。
- 首页运行图标墙 6→8。
- 真机验证（bd6e7d6b, vb69）：360儿童卫士详情显示 包名/UID 10799/目标 SDK 33/安装来源 com.coolapk.market/安装·更新时间；截图核对。

## 应用锁解锁记录/次数（2026-12-11）
- 应用锁页顶部新增统计卡：解锁成功/拦截弹出/解锁失败 次数 + 最近 3 条应用锁日志（源自 Stats.recent 中的“应用锁 …”记录）。
- 真机验证（bd6e7d6b, vb70）：应用锁页显示“解锁成功 2 次 · 拦截弹出 1 次 · 解锁失败 2 次”+ 最近记录行。

## 设置页 Xposed 功能状态汇总（2026-12-11）
- 设置页新增「Xposed 功能状态」卡：应用锁/白名单/任务清理/自启拦截/唤醒锁拦截/后台运行限制/隐匿 计数 + 权限记录 开/关（读 Prefs + /data/system/thanox 名单）。
- 真机验证（bd6e7d6b, vb72）：设置页显示 应用锁0/白名单2/任务清理2/自启0/唤醒锁0/后台限制0/隐匿0/权限记录关；截图核对。

## 微信代收 降级实现（2026-12-11）
- 新增 NotificationListenerService WeChatCollectorService：监听通知写入 NotifLog(Prefs, 环形200)。重点微信，其余也记录。
- WeChatCollectScreen：展示「已代收通知(最新在上)」+「开启通知使用权」按钮(打开系统通知监听设置)；首页「通知中心→微信代收」接入。
- 真机验证（bd6e7d6b, vb73）：`cmd notification allow_listener` 授予后 `cmd notification post` 测试通知 → wechat_notif_log 记录 `{妈妈, 晚饭吃了吗…}`；页面显示「微信代收(降级)」+「已代收通知 共99条」+列表（截图）。
- 说明：不 hook 微信本体，完整代收需 Xposed；本页为可行子集（通知监听记录）。

## 受监视的应用 功能化（2026-12-11）
- 应用详情「受监视的应用」由禁用行改为可用开关：开启写入 /data/system/thanox/watch_apps（该应用敏感权限使用被监控）。
- PermNotifyHook 监控集合 = perm_notify(或"*") ∪ watch_apps；命中敏感 op 记录到 perm_log。
- 真机验证（bd6e7d6b, vb75）：watch_apps=com.google.android.apps.maps 且 perm_notify 空 → 打开地图仍记录 `maps FINE_LOCATION`（watch 链路生效）；UI 在 360儿童卫士详情开启「受监视」→ watch_apps 增加 com.qihoo360.antilostwatch。

## 受监视的应用 可见提醒（2026-12-11）
- PermNotifyHook 命中「watch_apps 中的应用使用敏感权限」时，从 system_server 发系统通知「受监视：<pkg> 使用了敏感权限 <op>」（HIGh 频道 thanox_watch，按 pkg 15s 节流）。
- 真机验证（bd6e7d6b, vb76）：watch_apps=maps 打开地图 → 日志 `remind posted: com.google.android.apps.maps FINE_LOCATION`；dumpsys notification 有 pkg=android channel=thanox_watch；通知栏截图显示「受监视：com.google.android.apps... 使用了敏感权限 FINE_LOCATION」。

## 微信代收 来源分类（2026-12-11）
- NotifLog.entries() 结构化(pkg/title/text)；WeChatCollectScreen 增加来源筛选 chips 全部/微信(com.tencent.mm)/其他 + 计数 + 微信绿色来源标签；列表按来源过滤。
- 真机验证（bd6e7d6b, vb77）：通知监听授予后 chips 显示「全部 200 / 微信 0 / 其他 200」，列表来源标签(clash/shell 归其他)；截图确认。微信桶由真实 com.tencent.mm 通知填充（同一 pkg 判定）。

## 首页视觉对齐：Swap 可用（2026-12-11）
- 首页 Mem/Swap 图例均显示「百分比 + (可用 X GB)」，Swap 可用由 /proc/meminfo SwapFree 计算。对齐 Thanox。
- 真机（bd6e7d6b, vb78）截图：Mem 44%(可用6.1GB) / Swap 0%(可用4.0GB)。

## 权限记录点击跳转（2026-12-11）
- 权限管理页每条记录可点击 → 打开该应用的应用详情（AppConfigScreen）。
- 真机验证（bd6e7d6b, vb79）：watch=maps 生成记录后，权限管理点 com.google.android.apps.maps 记录 → 打开其应用详情（应用信息/包名 com.google.android.apps.maps）。

## 微信代收 来源分类 UI 验证（2026-12-11）
- （真实微信通知需他人来信触发，故用受控种子：将采集记录来源改写为 com.tencent.mm 以验证 UI 桶/标签/筛选，随后还原）
- 真机（bd6e7d6b, vb79）：微信代收页 chips「全部 200 / 微信 200 / 其他 0」，点“微信”仅显示微信行并带绿色「微信」来源标签；截图确认。
- 说明：实时微信桶依赖真实 com.tencent.mm 通知；分类=按 pkg 判定，逻辑与“其他”一致（已双向验证）。

## 查看全部应用 视觉微调（2026-12-11）
- 行图标 44→48dp、行距加大、仅显示应用名（无包名）、筛选 chip 加尾部「▾」，与 Thanox 一致。
- 真机（bd6e7d6b, vb80）截图：标题/▽三方▾/≡默认▾/48dp图标/应用名行/应用集 FAB，与 Thanox 版对比高度一致。

## 最近打开 视觉对齐（2026-12-11）
- 图标 42→48dp、仅应用名（去包名副行）、chip 加尾部「▾」、行距加大。
- 真机（bd6e7d6b, vb81）截图：标题/▽三方▾/≡默认▾/共N个/48dp图标/应用名行/强停/底部查看全部应用，与 Thanox 高度一致。

## 应用锁解锁历史页（2026-12-11）
- 新增 AppLockHistoryScreen：完整列出 Stats 中「应用锁 …」事件(时间+内容)+汇总(成功/失败/拦截弹出)；设置「功能入口→应用锁解锁历史」进入(tab6)。
- 真机验证（bd6e7d6b, vb82）：页面显示「共 8 条 · 成功 2 · 失败 2 · 拦截弹出 1」+ 事件列表(如 应用锁 com.activitymanager -> 关 / 解锁成功 / 解锁失败)。

## 设置页 功能入口 行图标（2026-12-11）
- 设置「功能入口」各行加左侧图标徽章(全部应用/自动化/运行记录/后台运行限制/应用锁解锁历史)，对齐 Thanox 行图标风格；保留 Xposed 功能状态卡。
- 真机（bd6e7d6b, vb83）截图：5 行均带图标徽章 + 箭头，下方 Xposed 功能状态计数卡。

## 通知亮屏·按应用（2026-12-11）
- NotifWakeHook 增 per-app：读 /data/system/thanox/notif_wake_apps，非空时仅这些包的通知会点亮屏幕；空=全部（受全局 notif_wake 控制）。从 String 参数取通知包名。
- App：设置「功能入口→通知亮屏(按应用)」→ AppToggleScreen(notifwake) 写名单(tab7)。
- 真机（bd6e7d6b, vb84）：名单=com.tencent.mm 时发 shell 通知 → 保持 Asleep（不亮）；清空名单后同通知 → Asleep→Awake（点亮）。按应用门控双向验证通过。

## 应用详情 隐匿/通知亮屏 真开关（2026-12-11）
- 详情「隐匿」开关→写 hide_apps（本应用对其他应用隐藏）；「通知亮屏」开关→写 notif_wake_apps（本应用通知点亮屏幕）。至此详情配置项全部为真开关/真记录（受监视、隐匿、通知亮屏均接 hook）。
- 真机（bd6e7d6b, vb85）：360儿童卫士详情开「隐匿」→ hide_apps 增 com.qihoo360.antilostwatch；开「通知亮屏」→ notif_wake_apps 增同包；清理后恢复。

## 设置页 分组头/间距优化（2026-12-11）
- SectionHeader 字号13/中黑/上间距16下6，分块更清晰（Thanox 风格）；功能入口 6 行(新增 通知亮屏(按应用))带图标徽章。
- 真机（bd6e7d6b, vb86）截图：功能入口/Xposed 功能状态 分组清晰，6 行图标 + 箭头。

## 打开其他应用 + launch 兜底（2026-12-11）
- 新增 OpenOtherAppScreen：应用选择器(搜索)，点选即拉起该应用；拓展「打开其他应用」磁贴接入。
- AppOps.launch 增强：getLaunchIntentForPackage 为 null 时用 monkey 兜底拉起（解决红米 queryIntentActivities 受限、pm 回退列表中部分应用拉起失败）。
- 真机（bd6e7d6b, vb88）：打开其他应用 → 点 123云盘 → top=com.mfcloudcalculate.networkdisk/.activity.LauncherActivity, pid 12300（拉起成功）。

## 首页磁贴视觉微调（2026-12-11）
- 磁贴圆 56→58dp、图标 28→30dp、网格间距12→14、标签上距6→8，观感更接近 Thanox 首页。
- 真机（bd6e7d6b, vb89）截图：加速7磁贴+隐私4磁贴配色/字形与 Thanox 一致（LSPosed/Magisk 横幅为系统弹窗，非本 App）。

## 经典双开 降级子集（2026-12-11）
- DualAppScreen：说明（同时运行两实例依赖系统应用双开/工作资料，本版不自建克隆）+「打开系统应用双开设置」按钮（尝试 com.miui.securitycenter 双开 Activity，失败回退系统设置）。
- 真机（bd6e7d6b, vb90）：拓展「经典双开」→ 页面(降级说明+按钮)；点按钮 → top=com.android.settings/.homepage.SettingsHomepageActivity（回退系统设置，跳转生效）。

## 移花接木/乖巧模式 诚实说明页（2026-12-11）
- 新增 FeatureUnsupportedScreen：标题+说明“本版不支持（需 Xposed/专有实现）”，不做假开关。
- 拓展「移花接木」「乖巧模式」磁贴点击打开该说明页（替换原 toast）。
- 真机（bd6e7d6b, vb91）：两磁贴分别打开「移花接木（本版不支持）」「乖巧模式（本版不支持）」说明页。

## 范围变更：微信代收 无需复刻（用户确认，2026-12-11）
- 用户明确指示：`微信代收` **无需复刻开发**，不计入对齐目标。
- 因此上文各「微信代收」相关记录仅作过程参考；真实 com.tencent.mm 来源捕获的验证不再作为完成条件。
- 其余对齐项（7 个 system_server hook、应用集联动、应用锁全链、情景模式多动作、权限管理/受监视、打开其他应用、经典双开降级、视觉对齐）为实际交付范围。

## 系统返回键导航修复（2026-12-11）
- 之前子页/页签按系统返回会直接 finish 退到桌面（缺 BackHandler）。对照官方 Thanox：页内返回是回到首页（同 Activity pop）。
- 修复：ThanoxApp 加 BackHandler(tab!=0)->tab=0；HomeScreen 加 BackHandler(sub!=null)->sub=null；LockActivity 加空 BackHandler 防返回绕过锁屏。
- 真机（bd6e7d6b, vb92）：任务清理页返回→首页(☰/Thanox Pro/一键加速，仍在 MainActivity)；设置页返回→首页；首页返回→退出到上一层。均不再误退桌面。

## 范围变更：卡片模糊 无需复刻（用户确认，2026-12-11）
- 用户明确指示：`卡片模糊` 也 **不做 / 无需复刻**，不计入对齐目标。
- 该功能官方依赖系统 Recents(最近任务) UI 的 hook（Launcher3/SystemUI 的 TaskView 施加 RenderEffect），本 App 不实现；磁贴点击仅打开诚实说明页，不做假开关。

## 智能冻结 交互对齐 + 解冻事故处理（2026-12-11）
- 事故：此前「智能冻结/冻结后台」测试把 10 个第三方 App（含官方 Thanox Pro 自身）`pm suspend`，导致 Thanox Pro 弹“应用无法使用/由 root 管理”。已逐个 `pm unsuspend --user 0` 全部解冻（官方 Thanox 恢复首页）。
- 官方核对（2026-12-12 复核官方文档 smart-freeze）：官方「智能冻结」是右上角 `+` 加入列表后**立即冻结**，**没有“每次进入先弹窗等 10s”**这一步；上文原先记录的“警告弹窗(取消/确定10s)”系误记（实为 Suspend 方式的“卸载后仍持久”提示，被错当成入口倒计时）。
- 我方改造：点磁贴直接打开「智能冻结」按应用开关列表页（toggle=pm suspend/解冻，Prefs.freeze 回显），不再一键冻结全部；2026-12-12 起**首次进入弹一次警告（确定/取消，仅一次、无强制倒计时），确认后持久记忆，之后直接进列表**（`Prefs.KEY_FREEZE_WARN_ACK`）。

## 纯 Xposed 数据通道：Binder 自定义 transaction（2026-12-20）
- 背景实测（bd6e7d6b / JetBrains 模拟环境）：app 侧 ActivityManager/PackageManager/AppOps/广播/startActivity/剪贴板 调用不会进入被 hook 的 system_server；各进程文件系统是隔离快照（app 与 system_server 互看不到对方新建文件，MemoryInfo 参数捎带也不触发）。因此全部放弃文件邮箱/参数捎带方案。
- 最终方案（与官方 Thanox binder 架构一致）：
  - system_server：`XposedServer.install` 用 `hookAllMethods(ActivityManagerService, "onTransact")` 拦截自定义 transaction code `0x54484E58`；从 `data.readString()` 取 `seq|op|arg`，执行 `runOp(op,arg)`（`proc` 采集 `/proc`：cmdline/uid/elapsed/oom_score_adj/smaps_rollup Pss/utime/stime），`reply.writeString(seq+"\n"+body)` 后 `param.setResult(true)`。
  - app：`core/Xposed.kt` 反射 `android.os.ServiceManager.getService("activity")` 得到 IBinder，`Parcel.writeString(payload)` + `ib.transact(0x54484E58, data, reply, 0)` + `reply.readString()`；`seq` 校验前缀。
- 进程管理 `ProcManage.load` 优先走该通道（`ProcApp` 聚合：uid→包名 cmdline、uid>=10000 判三方、`AppOps.listLaunchable` 补标签），失败才回退 shell；`SettingsScreen.backendLabelText` 用 `Xposed.request(ctx,"ping")=="ok"` 显示 `Xposed hook`。
- 真机证据：`/data/adb/lspd/log/modules_*.log` 出现 `[Thanox] XposedServer binder hooks=1`、`[Thanox] xposed binder req seq=... op=proc`、`[Thanox] xposed proc count=857`；`进程管理` 页 `运行中 - 22`、标签「媒体存储设备/Google Play 服务」、内存/运行时长正常；prefs 调试键 `xposed_dbg=xp=36082 hasP=true`。
- 注意：`ActivityManagerService.onTransact` 自定义 code 必须避开系统既有 transaction code（选 0x54484E58）；只在 code 命中时 `setResult(true)`，其他 code 原样放行。
