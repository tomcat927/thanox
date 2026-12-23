<!--
给 agent 的“当前任务状态指针”，由 handoff 技能维护。
规则：< 100 行 / < 8KB（按字节）；每次会话先读它，结束前更新它；细节放链接，不复制大文档。
真相优先级：运行中的代码/测试/Actions 结果 > git > docs > 本文件 > 更旧的交接。
-->

# NOW — Thanox 当前任务状态（会话先读这个，结束前更新它）

Last updated: 2026-12-23

## 目标与状态
逐项复刻官方 Thanox Pro（包名 `com.tomcat927.thanox.pro`），以官方源码/UI 为唯一基准。官方源码固定参考副本：`C:\data\vscode\android\Thanox-upstream`（`https://github.com/Tornaco/Thanox`，tag **v8.4**，commit `51e9419`，`--depth 1`；与真机官方 8.4-row 对应）。换版本：`git -C C:\data\vscode\android\Thanox-upstream fetch --depth 1 origin tag vX.Y && git -C ... checkout vX.Y`；不要 clone 到临时目录。
用户口径：**「继续复刻任务，不要再询问下一步」**。
核心调试结论以 **OnePlus Ace 3 Pro（PJX110，`2ef961c6`，Android 16，APatch + Vector v2.2）** 为准；Redmi `bd6e7d6b` 仅作副测试机/历史证据。
当前状态：**进行中**；固定 Release 签名已打通并发布 `v2026.12.21-3666625`（固定证书签名），工作区干净；无功能性阻塞。**官方 UI/壳移植**：P0 壳 ✅、P1 进程页 ✅、P2 首页 dashboard（状态头真实数据 + 修复自动连开进程页）✅，正逐页接线（下一处 `AioAppListActivity` 应用列表数据源）。

## 已完成（近期，均有真机/CI 证据；细节见 parity 与 progress-log）
- **纯 Xposed 后端**：`XposedServer`（system_server 自定义 binder transaction `0x54484E58`）+ `core/Xposed.kt`；`Shell.exec/runSu` 实际调用 0。op：proc/forcestop/appops/suspend/disable/standby/dumpsys/ifw/pkgsmap/launch/global*/prop*/reboot/killpid/stopservice/removetask/file*。名单目录 `/data/system/thanox_x`。
- **进程管理 / 动作**：`proc` op 真机正常；强停、AppOps、suspend/disable、standby、IFW、文件读写均真机验证。
- **Recent**：`getRecentTasks` 过滤 + `RecentTasks$Callbacks` 移除写 `task_removed`；AppConfig 排除开关。
- **精细自启**：`StartRuleHook` 显式/隐式广播/服务/Provider 冷启动；`start_block_actions`/`start_block_callers`；**Provider caller 已取证（2026-12-22，`549004d`）**：hook `ContentProviderHelper.getContentProviderImpl` 取 `callingUid/callingPackage`（process 点 Binder 已被 clearCallingIdentity 归零），`start_block_callers` 对 Provider 冷启动真实生效。
- **场景**：`SceneFacts` 条件；`SceneScript` 行式；`SceneJson` 官方 JSON 子集（ui/killer/activity）；真机 `run demo; toast JSON OK`。
- **OnePlus 日用（2026-12-20/21，v0.12.0）**：Vector mid=931 enabled，scope=system/phone/settings；锁屏 3 分钟后清理后台（universalcopy 消失，Stats「已清理 18 个」，微信/revanced GMS 保留，CleanupService 存活、无 crash）→ **可日用**。
- **开关列表已开启优先排序（2026-12-21）**：`AppToggleScreen` 已勾选置顶（组内按名称/包名），覆盖后台运行/后台启动/任务清理/智能冻结/隐匿等；真机「后台运行」顶部=MicroG RE、微信。
- **下载强制 Clash 代理**：GitHub 下载一律 `HTTPS_PROXY=http://127.0.0.1:7897`，禁止直连（见 AGENTS.md 第4条、docs/devices.md）。
- **修复划卡即停误杀刚启动应用（雨见浏览器闪退，2026-12-21，`1e3a38b`）**：根因=轮询把「dumpsys 读不到/截断、陈旧 task_removed 事件」当成「被划掉」，叠加 watch 模式 threshold=1、不看白名单/前台；修复=读取失败返回 null 跳过本轮、threshold=2、watch 也看 allow/protect、强停前跳过前台+二次复核、task_removed 仅对确已不在最近任务的包生效、`dumpsys` join 8s+截断 `ERR|trunc`。CI `50719636114` 全绿；一加真机：雨见存活 35s+（旧版 ~5s 死）、负例划卡仍强停 lightcopy、陈旧事件不再秒杀。**注**：`dumpsys` 截断标记属 system_server 侧，需下次重启/重载模块生效。
- **修复「检查更新永远显示已是最新」并重建发布流水线（2026-12-21，`c8dd4c8`/`63291d6`/`5bca292`）**：根因=①`versionCode` 写死 `12`（新包仍 12 → `12>12` 恒 false）；②CI `build.yml` 只出 artifact、从不建 Release/`latest.json`，线上唯一 release 是 2026-12-09 的 `v0.11.0-test`（`latest.json` version_code=12）。修复=①`app/build.gradle.kts` versionCode 改为「自 2020-01-01 UTC 起的分钟数」自动递增（可覆盖），versionName 默认日期；②新增 `.github/workflows/release.yml`：打 `v*` tag/手动 dispatch 时构建 release APK + 生成 latest.json（version_code 与 APK 一致）+ `gh release create`，`build.yml` 加 `tags-ignore` 防重复；③`versionCodeFromTag` 兼容 `vYYYY.MM.DD`；④签名改为支持 Secret `THANOX_KEYSTORE_B64`。**证据**：CI `50725233513` 全绿；构建产物 `install -r` 实测 `versionCode 12→3666484`、`versionName 2026.12.21`。**签名坑**：CI debug 签名每次不同（实测 `ba3bdef9`≠`c7e3ba06`），普通机覆盖安装会 `INSTALL_FAILED_UPDATE_INCOMPATIBLE`（本机能装仅因 APatch+Vector 绕签名）→ 必须配固定 keystore，老设备首次需卸载重装。
- **检查更新 UX 修复 + 定位设备侧第三根因（2026-12-21，`6b6232d`）**：①`checkForUpdate` 原返回 null 把「抓取失败」与「无更新」混为一谈，UI 一律「已是最新」→ 改 `CheckResult`（Found/UpToDate/Error），失败显示「检查失败：<原因>（请检查网络/代理/DNS）」+错误色；②应用信息/诊断/历史版本版本号原写死 `v0.12.0 (12)`，改为读取真实包版本 `appVersionLabel`。CI `50728365617` 全绿。**设备侧根因（一加 Ace 3 Pro）**：Clash Meta VPN（`com.github.metacubex.clash.meta`，tun0/172.19.0.1，netid107）为「允许列表 `AcceptSelected`+`allow_bypass=false`」，Thanox（uid 10491）**不在分应用列表**；netd 仍给它 VPN 的 DNS `172.19.0.2`，但 `ip route get 172.19.0.2 uid 10491` 走 wlan0（到不了 tun0）→ App 内 `getaddrinfo` 报 `UnknownHostException`，取不到 `latest.json` 被旧 UI 显示「已是最新」。**修复（用户操作，非 App 可解）**：把 `com.tomcat927.thanox.pro` 加入 Clash「访问控制→允许列表」，或访问控制改「关闭」。**阻塞**：该机 on-demand frp 隧道掉线且不自启（`servers.adb.json`），新构建 UI 真机取证受阻（代码已 CI 编译通过）。细节见 progress-log。
- **固定 Release 签名 + 签名信息备份到 Notion（2026-12-21，`900df8b`/`4187994`）**：①用 cryptography 本地生成固定 PKCS12 签名（alias `thanox`，RSA-4096，有效期至 2054-05-08，证书 SHA-256 `4BCCDF8A…913C`，文件 `C:\Users\Administrator\.thanox-release\`）；②`app/build.gradle.kts` signingConfigs 显式设 `storeType`（.p12/.pfx→PKCS12）；③`release.yml`+`build.yml` 把 keystore 落地 `$RUNNER_TEMP/thanox.p12` 并设 `THANOX_KEYSTORE_TYPE=PKCS12`、传 4 个密码/别名 env（build.yml 曾漏传→空密码 `BadPadding`，已修）；④GitHub Secrets 配 `THANOX_KEYSTORE_B64/THANOX_KEYSTORE_PASSWORD/THANOX_KEY_ALIAS/THANOX_KEY_PASSWORD`；⑤已发布固定签名 Release `v2026.12.21-3666625`：实测发布 APK 证书 SHA-256=固定证书、`latest.json` version_code=3666625、gh-proxy/直连 HTTP200。**签名+密码已备份到私有 Notion（附件为 .p12 的 zip）**，公网仓库不含任何密钥。**兼容性**：与旧 debug 签名不兼容，旧安装首次需卸载重装；此后各版本签名一致可覆盖升级。
- **「检查更新失败」真根因=设备 netpolicy 把 Thanox UID 拉黑（`REJECT_ALL`），已修复**（2026-12-21，无代码改动）：`dumpsys netpolicy` 显示 `UID=10491 policy=262144 (REJECT_ALL)`（同批 7 个侧载 root/工具 App 均被拉黑），AOSP 命中 `RULE_REJECT_ALL`→整网阻断并剔除受限网络权限→`effective=RESTRICTED_MODE`，App 走系统 DNS 直接「无网」→`UnknownHostException`。**此前 `6b6232d` 记的「Clash 访问控制 AcceptSelected/不在列表」假设已证伪**（Clash 解析/代理均正常、`restricted_networking_mode` 亦非真因）。修复（仅 Thanox，可回退）：root `service call netpolicy 1 i32 10491 i32 0`（先备份 `netpolicy.xml`），改后 `getUidPolicy(10491)=0`、`effective=NONE`；真机点检查更新→Stats `update: http=200`+`current=3666510 latest=3666625`、UI「发现新版本 v3666625」。其余 6 个 App 未动。**App 无 bug、无需改码、未绑代理**。详见 progress-log 2026-12-21 末条。
- **讯飞输入法「老是被切换」根因=Thanox 锁屏清理强杀输入法；已修（2026-12-21，代码+设备白名单）**：一加 Ace 3 Pro（PJX110/`2ef961c6`/Android16）讯飞 `com.iflytek.inputmethod` 反复被切走。根因=「锁屏延时清理」开启（`lockscreen_delay_min=3`），`Rules.cleanBackground()` 只豁免白名单/后台保护、不区分输入法，讯飞不在任何名单→每轮锁屏把讯飞整包 4 进程强停（18:45:13 息屏→18:48:14 `Force stopping com.iflytek.inputmethod ... from pid system`；Stats 反复 `[锁屏 3 分] 已清理 N 个`）→输入法进程死→`default_input_method` 回落到 AOSP LatinIME。修复：①设备侧把讯飞加「后台运行」白名单（`exempt_pkgs` 已验证含讯飞、立即生效，未动系统设置）；②代码 `AppOps.protectedSystemPkgs()`（当前输入法+桌面）在 `canDisable()`/`forceStop()` 集中拦截 + `cleanBackground()` 跳过，任何清理/划卡/场景/一键加速/冻结不再动输入法/桌面（对所有设备生效）。详见 progress-log 末条。
- **「后台启动」页顶部/文案对齐官方（2026-12-22，`20110bd`→`08474fb`，CI `51075554199` 全绿）**：顶栏改官方大标题布局（返回 arrow_back + 图标「启动记录/规则/搜索」+ headlineLarge 32sp「后台启动」）；移除独立 hint 行，「使用"后台启动"」开关条 ⓘ 弹「允许选中的应用自启动、关联启动/确定」；移除列表行非官方副标题「查看该应用启动记录」。真机 Redmi `bd6e7d6b` 控件树逐项核对与官方截图一致。官方源码固定参考副本 `C:\data\vscode\android\Thanox-upstream`（Tornaco/Thanox tag v8.4，commit `51e9419`）已持久化记录，不 clone 临时目录。详见 progress-log 末条。
- **「后台运行」页顶部/文案对齐官方（2026-12-22，`30e438d`，CI `51083008350` 全绿）**：顶栏改官方大标题两行（`arrow_back` + 设置齿轮 `Icons.Filled.Settings` + 搜索；第二行 headlineLarge 32sp「后台运行」）；去独立 hint 行，「使用"后台运行"」开关条内 ⓘ 弹官方 `feature_desc_bg_restrict` 全文（标题「后台运行」/按钮「确定」）；齿轮→自动化/清理策略页（等价官方 BgRestrictSettings）。真机 Redmi `bd6e7d6b` 控件树与官方截图逐字一致。**语义**：沿用本项目白名单模型（勾选=允许后台/免清理，默认未勾选=会被清理），与官方默认全允许不同属既定白名单设计，未改引擎。详见 progress-log 末条。
- **进程管理筛选：改官方「应用集下拉」+ 补齐 系统/白名单/已冻结/快捷代理 桶（2026-12-23，`c300c98`/`c8ecc7b`，CI `51230210637`/`51234470483` 全绿，真机 Redmi Note 12 Turbo/`23049RAD8C`/`bd6e7d6b`/A13 逐桶核对）**：依据官方源码 `ProcessManageViewModel`+`PrebuiltPkgSets`——官方筛选=应用集下拉（全部/三方/系统/快捷代理/白名单/已冻结+自定义），默认三方、对三栏全过滤。改动 `ProcManage.kt` 加 `ProcFilter` 枚举（白名单=`Prefs.allow`、已冻结=`Prefs.freeze`、快捷代理=shortcut stub）+ 按桶过滤，`RunningAppsScreen` 由两胶囊→下拉（`▽当前`+`DropdownMenu`）。真机六桶全部正确：三方 7/缓存2、全部 28、系统 21、白名单 1=仅 frp（=`allow_pkgs`）、已冻结 0/0/0、快捷代理 说明+0/0/0。详见 progress-log 末条。
- **修复「检查更新」显示裸 versionCode 数字（2026-12-23，`ed8ad95`，CI `51239716103`，release 包真机验证）**：`UpdateManager.Info` 增 `versionName`+`display()`（版号/tag 优先取 `yyyy.MM.dd`，否则由 versionCode 反推构建日期），更新状态/下载标题改用可读日期；真机点「检查更新」由「v3669340」变为「已是最新（当前 2026.12.23）」；`release.yml` latest.json 补 `version_name`。详见 progress-log 末条。

## 进行中 / 阻塞
- **官方 UI/壳移植（P0 已达成 ✅、P1 进程页真机跑通 ✅，分支 `port/p0`）**：用户要求「直接 copy 官方 UI/壳」。官方 `android/` 整壳已搬入 `port/`（P0.1 `:base`、P0.2 `:module_common` CI 已绿）。**重要修正**：早期「UI 对私有模块零 import」不成立——`:app` 通过 `import github.tornaco.android.thanos.support.*` 依赖私有 `:modules:module_sub` 的 **support 客户端框架层**（公开仓不含）。已按用户决定**重建 support 框架**（P0.4）：`ThanoxAppContext`(ContextWrapper 委托 ThanoxManager)/`ContextExt.withThanos`/`FeatureComponents`(FeatureGrid/FeatureAccessDialog/clickableWithRippleBorderless)/`AppFeatureManager`/`support.main`/`support.subscribe`/`tornaco.apps.thanox` 桩 + `SuSupportService` 改纯 libsu6。目标：`:app:assembleRelease` 首次出壳 APK。**P0.5 `341be21`，CI `51276747972` 全绿；CI `51279990672` 产出 APK（artifact `thanox-port-p0-apk`）。真机 SM-F900F（序列号 9663c229…，A13，adb `127.0.0.1:15561`）`install -r` 成功、冷启动进官方 Onboarding 两页→ChooserActivity「你想用哪种激活方式使用 Thanox？」，无崩溃——P0 壳可装可起可翻页。**P1（`8cdf55c`→`b9d117c`，CI `51288420550` 全绿）：注入本地 `IThanos` 适配层（`p1/XposedClient`+`p1/P1IThanosBridge`，`extends IThanos.Default`，`asBinder()` 返回活 Binder、`whoAreYou` 含 Thanox，`ThanosApp.onCreate` 在 `initThanos` 前 `setLocalService`），把官方 UI 对 `proc/pkgmap/forcestop` 的调用转发到根模块 `XposedServer` op 通道；Redmi `bd6e7d6b` 真机：官方「进程管理」页渲染 7 个真实三方进程（含内存/CPU/运行时长），与 meminfo/ps 交叉一致，模块日志证实 `proc()` 经我们的 MAGIC_INT 钩子调用——进程渲染目标达成。`forcestop` 已接线、未做破坏性实测。** 方案/证据/分期见 **`docs/upstream-ui-transplant.md` 第 8 节**。
- **官方 UI/壳移植 P2 首页 dashboard ✅（2026-12-23，分支 `port/p0`，`dd40bf1`/`c2a86bb`/`ce7c31a`，CI `51292940251`/`51295832483`/`51299397734` 全绿，Redmi `bd6e7d6b` 真机）**：①`OurActivityManager` 补齐 `getRunningAppsCount/getMemoryInfo/getSwapInfo/getTotalCpuPercent`（app 侧 `/proc/meminfo`+`/proc/stat` 120ms 采样+`ActivityManager`）；②`OurIThanos` 补齐全部 17 子管理器 getter（返回 `Default()` 实例）修复 `SettingsViewModel` 因 `powerManager=null` 的启动 NPE；③重写占位 `NavHeaderContent` 为真实状态头卡片（运行数/内存+进度条/交换/CPU），参数改 `content:@Composable()->Unit`→`onClick:()->Unit` 仅点击触发——**根因**：旧占位在组合期直接调 `content()`=onHeaderClick→launch(ID_PROCESS_MANAGER)，致首页每次重组拉起进程页（实测一次冷启动连开 4 个）。真机结果：冷启动栈仅 NavActivity、首页渲染真实数据（`39 个应用运行中`/内存 `4.17~4.19G/11.72G`/交换 `0.96G/4.29G`/CPU 1%）、无 crash；点 header 正常开进程页（`运行中-6`）。**遗留（已解）**：`AioAppListActivity`（查看全部应用/应用集共用）此前列表仍是 support 层 `Dummy` 占位 → **P2-d（`5e4de9c`，CI `51307655390`）已接真实应用列表数据源**：`OurPkgManager.getInstalledPkgsByPackageSetId` + `OurActivityManager.isPackageRunning/isPackageIdle/getLastRecentUsedPackages`；真机「查看全部应用/后台运行/后台启动」均渲染真实三方应用列表（带图标/开关），不再 Dummy。**P2-e（`e42e42a`，CI `51311570671`）已把「后台运行/后台启动」逐行开关真实写回 `bg_restrict`/`autostart_block` 引擎文件**（切「核心破解」842→843 增 `com.coderstory.toolkit`、切回移除无丢失）；全局主开关与服务型名单（清理/冻结/白名单/保护，存核心 app prefs）待引擎 op/跨进程写。
- **进程管理重构（2026-12-22）✅已完成**：`proc` 数据源由「扫全量 /proc + cmdline 当包名」改为 **AMS `getRunningAppProcesses()`**（只保留 pkgList 非空、按 pkgList[0] 真实包名分组、系统/三方用 FLAG_SYSTEM），改 `XposedServer.proc()`/`ProcManage.loadXposed`/`RunningAppsScreen.loadProcGroups` 三处。**CI `51007609548` 全绿 + 一加真机核对通过**：三方视图仅第三方 App、全部视图运行 38/缓存 43 正确含系统应用、全列表 `keymint|camera|networkstack|.process` 零命中。详见 progress-log 末条。
- **进程管理：服务数「N个进程和M个服务」+ 三方过滤修复（2026-12-22，`0442764`→`857f930`）✅真机验证**：①列表行补服务数——`proc` op 增 `S|` 服务行（AMS `getRunningServices`）+ `ProcManage` 按包计数；模块未带 `S|` 时 app 侧 `dumpsys activity services`（约 180KB/83 条，远低 binder 上限）兜底，**无需重启即生效**。②修三方过滤失效根因：**Redmi/HyperOS 限制 app 进程批量列举**——`getInstalledApplications(0)`/`getInstalledPackages(0)` 返回空（但逐包 `getApplicationInfo`、`queryIntentActivities` 正常）。改三层分类：app 批量 → 空则 system_server 侧 `pkgmap(all/third)`（`sysN=575` 与 `pm list packages -s` 一致、`instN=792`=575+217）→ 运行中包逐包 `getApplicationInfo` 兜底（含 `android` 框架），并兼容 `FLAG_UPDATED_SYSTEM_APP`。**真机结果**：三方视图仅第三方（运行 7/缓存 2，系统应用 android/系统界面/GMS 已排除），全部视图含系统（运行 28）；详情页讯飞「2 进程 + 主进程 3 服务(含组件名/已运行) + assist 1 服务=4」与列表「2个进程和4个服务」及官方完全吻合。CI `51048572233` 全绿。**遗留（已于 2026-12-23 补齐，见上方新条 `c300c98`/`c8ecc7b`）**：官方另有「白名单/已冻结/快捷代理」桶会把 全局复制/Clash/HMS 等从三方隐藏；我方已实现这三桶 + 系统/全部，三方不再混入白名单/冻结应用。详见 progress-log 末条。
- 无代码半成品。
- 官方完整 JS 场景 DSL 未对齐（仅最小子集）。
- removeTask 有 op，官方 Recent 无按钮，未加 UI。
- 多数迁移动作仅 smoke，未逐项回归。

## 下一步（按顺序）
0. **【当前主线】官方 UI/壳移植（分支 `port/p0`）**：P0 壳 ✅（`341be21`）、P1 进程页 ✅（`8cdf55c`/`b9d117c`）、P2 首页 dashboard ✅（`dd40bf1`/`c2a86bb`/`ce7c31a`）、P2-d AioAppList 真实列表 ✅（`5e4de9c`）、**P2-e 后台运行/后台启动 per-app 开关真实写回引擎文件 ✅（`e42e42a`，CI `51311570671`：切「核心破解」→bg_restrict 842→843 增 `com.coderstory.toolkit`，切回移除、无丢失）**。**下一步 P2**：①接**全局主开关** `isBgRestrictEnabled/isStartBlockEnabled`（引擎无全局门控，需引擎加全局 op）与服务型名单（任务清理/冻结/白名单/保护，存核心 app prefs，需跨进程写/引擎 op）；②按页补 Recent/自启/场景等所需 ops；③补 `forcestop` 破坏性强停证据。详见 `docs/upstream-ui-transplant.md` 第 8 节。
1. ~~锁屏延时清理 1~2 天观察~~ **✅已完成（第 1 天 12-22 + 第 2 天 12-23 均通过）**：第 1 天 CleanupService 连续 12.7h 无系统杀/ANR、17h 内 14 次清理 37 个、白名单误杀 0、batterystats ~7.73mAh；第 2 天（当前 2026.12.22/3668291）CleanupService `isForeground` 连续存活 16h 无系统杀/ANR、锁屏清理完成 5 次清 22 个、白名单误杀 0、UID u0a491 估算 56.3mAh（占全局 1.84%）、无唤醒锁/闹钟；测试残留 `lock_kill` 已清空（false/空，备份 /data/local/tmp/thanox_prefs.xml.bak2），清空后「停止名单」事件 0 条无复发。稳定性观察通过、无异常需修复。详见 progress-log 2026-12-23 条。
2. ~~用 debug exported provider 补齐 Provider caller 取证~~ **已完成（2026-12-22，`549004d`）**：hook `ContentProviderHelper.getContentProviderImpl` 取 `callingUid/callingPackage`，`start_block_callers` 对 Provider 冷启动生效；限制=仅冷启动可拦。详见 progress-log 末条。
3. 扩展官方 JSON DSL（killer/ui/activity/power/globalVarOf$ 等），对照 prebuilt_profile/*.json 真机取证。
4. parity 剩余 🟡/未验证项逐个实现/取证。
5. 每项：只 add 本任务路径 → diff --cached --check → commit → push → CI → 真机日志/截图 → 文档。
6. **进程管理重构 ✅已完成（2026-12-22）**：CI `51007609548` 全绿 + 一加真机核对通过（三方视图无系统/HAL、全部视图运行 38/缓存 43、全列表 keymint/camera/networkstack.process 零命中）。
7. ~~**进程管理：补「白名单 / 已冻结 / 快捷代理」三个筛选桶**~~ **✅已完成（2026-12-23，`c300c98`/`c8ecc7b`，CI `51230210637`/`51234470483` 全绿 + Redmi 真机六桶逐桶核对）**：筛选改为官方应用集下拉（全部/三方/系统/白名单/已冻结/快捷代理，默认三方），`ProcFilter` 按桶过滤三栏；白名单=`Prefs.allow`、已冻结=`Prefs.freeze`、快捷代理=shortcut stub（本版无 stub，如实说明）。详见 progress-log 末条。

## 关键决策 / 约定
- 只做真功能；做不到的 UI 标「需 Xposed/不支持」并禁用，不做假开关。
- **应用锁：不需要（继续）开发/迭代**（用户决定 2026-12-22）。现有 `LockActivity`(PIN/系统锁屏)+Xposed 冷启动拦截+三档重新验证+解锁历史保留可用、不删除，但不再投入开发、不作对齐目标。
- 不本地构建：push main → GitHub Actions build.yml → artifact `thanox-release-apk`（固定 release 签名；debug 产物已停用）。
- **主测试机 OnePlus Ace 3 Pro（`2ef961c6`）可直接操作/安装/取证**；Redmi `bd6e7d6b` 作副。
- **所有 GitHub 下载走 Clash `127.0.0.1:7897`，禁止直连。**
- 禁止 git add -A / git add .；多命令写脚本 push /data/local/tmp/x.sh 再 `su -c 'sh x.sh'`。

## 开放问题（写全）
- removeTask 是否加非官方 UI 入口，还是仅保留 op？
- 官方 JS DSL 优先支持哪些对象/变量（由 parity 剩余项决定）？
- ~~核对「后台运行」页时 logcat 出现 `XposedServer.runningServices(XposedServer.kt:1190)/proc(XposedServer.kt:1134)` 的 LSPosed-Bridge 异常~~ **已查清（2026-12-23，P1）**：`runningServices` 内 `NoSuchMethodError: ActivityManagerService#getRunningServices(Integer)` 被 `catch(Throwable)` 吞掉，`proc()` 仍正常返回 P| 行、只是服务计数为 0，**无需修引擎**。

## 关键文件 / 链接
- 规则 AGENTS.md；设备登记/基准 docs/devices.md；清单/证据 docs/thanox-feature-parity.md；归档 docs/progress-log.md；回归 docs/regression-checklist.md；Xposed 设计 docs/xposed-module.md。
- 核心：core/Xposed.kt、core/XposedFiles.kt、core/ProcManage.kt、core/SceneScript.kt、core/SceneJson.kt、ui/AppToggleScreen.kt；hook：xposed/HookEntry.kt、xposed/XposedServer.kt、xposed/StartRuleHook.kt。

## 如何验证（实操速查）
- CI：push main → `gh run list --branch main --limit 1 --json databaseId,headSha` → `gh run watch <id> --exit-status --interval 15` → success + headSha。
- 取包（先设代理）：`$env:HTTPS_PROXY='http://127.0.0.1:7897'`；`gh run download <id> -n thanox-release-apk -D C:\Users\admin\AppData\Local\Temp\opencode\thanox-apkNN`；`adb -s 2ef961c6 install -r <dir>\app-release.apk`；`am start -n com.tomcat927.thanox.pro/.MainActivity`。
- 主测试机 OnePlus（`2ef961c6`，Android16，APatch+Vector，`user_rotation=0`/`accelerometer_rotation=0`；日志 `/data/adb/lspd/log/modules_*.log`）。副机 Redmi（`bd6e7d6b`，LSPosed id7445，默认 rotation=1，取证 0/0，结束恢复 1/0）。
- 名单/状态文件：`/data/system/thanox_x/`；start_block_actions/callers、recent_exclude/task_removed、start_log。
- 收尾：清测试数据、git status 空、`git ls-remote origin refs/heads/main`==HEAD、按设备恢复旋转。
