<!--
给 agent 的"当前任务状态指针"，由 handoff 技能维护。
规则：< 100 行 / < 8KB（按字节）；每次会话先读它，结束前更新它；细节放链接，不复制大文档。
真相优先级：运行中的代码/测试/Actions 结果 > git > docs > 本文件 > 更旧的交接。
-->

# NOW — Thanox 当前任务状态（会话先读这个，结束前更新它）

Last updated: 2026-12-29（划卡即停→即时通道，一加真机验证）

## 目标与状态
逐项复刻官方 Thanox Pro（包名 `com.tomcat927.thanox.pro`），以官方 UI 为唯一界面。官方源码固定参考副本：`C:\data\vscode\android\Thanox-upstream`（Tornaco/Thanox tag v8.4，commit `51e9419`）。
用户口径：**「继续复刻任务，不要再询问下一步」**。
主线调试机 OnePlus Ace 3 Pro（PJX110，`2ef961c6`，Android 16，APatch+Vector）；Redmi Note 12 Turbo（`23049RAD8C`，`bd6e7d6b`，A13，LSPosed）为 4.4 单包验证机（adb `127.0.0.1:15569`，经 frp 隧道）。
当前状态：**Phase 4.4 全部完成，合并包已成为 main 主线**（merge `f1217b4`，main CI `51707292910` success，根 `:app` 兼容层仍可编译出 artifact）。release 线已切换到 port 合并包，首次发版 `v2026.12.25-3672099` 真机验证通过。后续日常：功能迭代走 port/，发版走 release.yml（workflow_dispatch 或打 tag）。

## Phase 4.4 已完成（分支 feat/single-apk，细节见 progress-log 2026-12-24 各条）
- **4.4 核心 `959e1eb`**：进程内直连去 PrefsProvider（`EnginePrefs` 同进程调引擎 `Prefs`）；appId 覆盖升级迁移；minSdk 26；versionCode=分钟数/versionName=日期；CI `51498517589`。
- **legacy 入口 `406c865`+`c281527`**：补回 `assets/xposed_init`、删 `META-INF/xposed/*`；LSPosed 1.9.2 走 legacy 装载（modules.log `Loading legacy module com.tomcat927.thanox.pro`）。
- **`proc` op 修复 `154795a`**：`NoSuchMethodError getRunningServices` → 改 `getServices(int,int)`，进程页真实加载（「运行中 - 5」）。
- **隐匿页 NPE 修复 `8aa63dc`+`a972e72`**：`allFieldsProfiles.orEmpty()`；APK `2026.12.24(3671025)` 真机验证无 crash。
- **覆盖升级/写回验证**：`freeze_pkgs`/`task_clean_pkgs` 直写 `thanox_prefs.xml`、`bg_restrict` 写引擎文件，均与备份 diff 核实。
- **scope 补全（2026-12-24 下午）**：`modules_config.db` mid=8011 增 `com.android.phone`、`com.android.providers.settings`（备份 `backup-44/modules_config.db.bak`）；**注意 lspd daemon 内存缓存 scope，改 db 必须整机重启生效**（system_server 软重启只对 system 域生效）。重启后证据：`hook loaded in com.android.providers.settings (pid=1825)`、`hook loaded in com.android.phone (pid=3768)`、`device-id call ... getImeiForSlot`（telephony 隐私伪装实际拦截 GMS）。
- **XposedClient op 全量取证（2026-12-24 下午）**：port 实际调用 7 种 op 全部有真机证据——`proc`（进程页+trace count=74 svc=78）、`pkgmap`（应用列表）、`fileread`（先读后写前提）、`fileappend`（开飞书开关→autostart_block 增 lark 行）、`filewrite`×2 路径（关飞书开关全量重写〔末行无换行=joinToString 特征〕；全局开关→哨兵 `autostart_block_off` 内容 `1`）、`filedel`（重开全局开关→哨兵删除）、`forcestop`（进程页停止 Clash→ps 无进程、5→4）。`ping/dumpsys/appopsget/standbyget/launch/pkgstate` port 无调用点（引擎保留能力，如实记录）。证据归档 `%TEMP%\codex\apk44\run_a972e72\`（op-evidence.md + oplogs/）。
- **现场已还原**：飞书开关关、全局开关开、Clash VPN 已恢复运行、`autostart_block`/`bg_restrict` 与备份一致（仅 perm_log/start_log 运行时日志差异，按 hook 运行时追加接受）；/sdcard 与 /data/local/tmp 本会话临时文件已清理（backup-44 保留）。

## post-4.4 修复（release 线，2026-12-25）
- **minify 装载崩溃 `db7e3d1`**：release minify 把引擎入口 `com.tomcat927.thanox.pro.xposed.HookEntry` 混淆 → OnePlus 报 `ClassNotFoundException`（port-base-build 一直 `-PnoMinify` 未暴露）。proguard 补 keep `com.tomcat927.thanox.pro.xposed.**`/`core.**`/`LockActivity`。最新 release `v2026.12.25-3672250` 一加装载链全绿（`modules_*.log`：`Loading legacy module com.tomcat927.thanox.pro` → `Loading class ...HookEntry` → `[Thanox] hook loaded in android (pid=2851)` + 9 hook + `XposedServer installed (methods=5)`）。
- **设置页开关接线 `bc019f0` + `607918c`**：全局白名单/尽力省电/启用自动配置/自动配置模板通知 四个开关此前走 AIDL `Default` 桩（读恒 false、写空操作，UI 显示与实际背道而驰且点了无效），现映射引擎 `Prefs`（`KEY_GLOBAL_WHITELIST`/`KEY_ECO_SAVER`/`KEY_AUTO_CONFIG`/`KEY_TEMPLATE_NOTIFY`）。`v2026.12.25-3672250` 一加真机实测：四开关 UI 显示与 pref 一致，逐个 tap 均双向落盘（eco false↔true、auto_config true↔false、template_notify true↔false、global true↔false），已还原原值。
- **一加 frp 是「按需模式、不开机自启」**：重启后 adb `15566` 会断（offline），需在手机 frp App 手动启动 `adb-stcp-oneplus-ace3-pro-500814` 配置才能恢复隧道。经验：设置类修复属 App 进程、装包即生效，验证时**不必重启**，尽量别再触发重启以免断隧道。
- **一键加速无提示修复 `23437aa` + `9a07ff3`（release `v2026.12.25-3672419`）**：官方 UI 首页「一键加速」/进程页清理/快捷方式/QS 磁贴都**只发广播** `thanox.a.running_process.clear`，接收端原本在私有 ThanosService(system_server)，合并单包缺失 → 点击无任何反应。`23437aa` 新增 `OneKeyClearReceiver`（接收→`Rules.cleanBackground()`→Toast「已经清理部分后台任务（n 个）」）。但 `3672395` 实测仍 `ClassNotFoundException`：该类放 app 包 `now.fortuitous.thanos.main` 被 release `-repackageclasses <随机包名>` 改名/删（APK dex 无其描述符，而同 APK `com.tomcat927.thanox.pro.core.BootReceiver/UpdateDownloadReceiver/CleanupService` 描述符都在）。`9a07ff3` 把接收器移到引擎 core 包 `com.tomcat927.thanox.pro.core`（命中 `-keep class com.tomcat927.thanox.pro.core.** {*;}`），Manifest 指向新类。
- **`v2026.12.25-3672419` 已验证**：APK dex 含 `Lcom/tomcat927/thanox/pro/core/OneKeyClearReceiver;`（旧 app 包描述符已消失）；`dumpsys package` 显示 `com.tomcat927.thanox.pro/.core.OneKeyClearReceiver` 注册该 action；root 显式广播 → `Force stopping`=5（lark/Alipay/clash/universalcopy/idlefish）+ Toast「已经清理部分后台任务（5 个）」（截图）。system_server 旧 hook 未重启仍活（lspd 日志 `[Thanox] blocked autostart ... pid 2851` 持续到装包后），清理走 `Xposed.request("forcestop")` 正常。
- **一键加速 UI 隐式广播修复 `cf337e5`（release `v2026.12.25-3672451`）**：Redmi Note12 Turbo（`bd6e7d6b`，A13）真机实测 UI 点「一键加速」仍无反应，logcat：`W BroadcastQueue: Background execution not allowed: receiving Intent { act=thanox.a.running_process.clear flg=0x10 } to ...OneKeyClearReceiver`——官方 UI 发的是隐式广播，Android 8+ 拦截投给清单接收器。修法：`ThanosApp.onCreate` 用 `ContextCompat.registerReceiver(..., RECEIVER_NOT_EXPORTED)` 动态注册（动态接收器不受限），接收器加 1 秒去重；清单声明保留兼容显式广播。**已验证**：Redmi 真实 UI 点击 → `Force stopping`=5（com.huawei.hwid/org.autojs.autojs6/com.camel.corp.universalcopy/com.github.metacubex.clash.meta/zn.qhrzxfrz.hbdf.o），证明链路通。（`am broadcast` 从 shell uid 2000 发会被 `not exported` 拒绝，测试应走 UI 或 root/同 uid。）
- **一键加速会误杀 frp 隧道（已修）**：`Rules.cleanBackground()` forceStop 所有非白名单第三方后台应用；`Prefs.allow()` 默认空 → 点一键加速把 `io.github.acedroidx.frp` 杀掉，forceStop 后 app 进 stopped 不自动重启，adb 隧道永久断。修法：`thanox_prefs.xml` 加 `allow_pkgs` 含 `io.github.acedroidx.frp`（`exempt_pkgs` 本就有 frp，hook 层不拦）；实测清理 5 个其它应用后 frp pid 14840 存活、`Force stopping frp`=0。凡要靠 frp/常驻后台的 App 都应加白名单。
- **首页"变成另一个样子"非改 UI**：`NavActivity.kt:97` `if (applyNewHome) AllNewNavScreen() else NavScreen()`，`applyNewHome=isFeatureNoticeAccepted("NEW_HOME")`（设置页 `Test New home screen` 开关，官方代码，默认 false）。`NavScreen.kt`/`AllNewNavScreen.kt`/`NavActivity.kt` 与官方 `Thanox-upstream` 逐字节相同（0 差异）。Redmi 上 `NEW_HOME` 被开成 true → 显示官方新版首页；改回 false 后恢复经典首页（截图确认）。
- **`autostart_block`/`bg_restrict` 巨名单已收敛**：清理前 1061/842 条（仅 216 个第三方已装，命中的 188/191，即 88% 第三方被拦）；**来源已确认**：与该机官方 Thanox 备份 `Thanox-Backup-20261217191542.zip` 的 `start_blocking_pkgs`(1061)/`bg_restrict_pkgs`(842) 过滤后条数一致（不是模板/场景/自动配置生成）。已备份（设备 `/sdcard/thanox_bak_autostart_block.txt`/`thanox_bak_bg_restrict.txt` + PC `%TEMP%\codex\rel7\bak\`）后清空为官方默认空名单；hook `refresh()` 3 秒重读，无需重启。
- **设置「数据→备份/恢复」已接真实现 `1ffeadd`（release `v2026.12.25-3672611`）**：此前走 `IBackupAgent.Default()` 空桩（弹成功但不落盘）；现「备份」=`Backup.exportOfficialZip()`（8 名单 XML+`thanos.xml` 开关子集），「恢复」ZIP=`OfficialImport.importFile`（兼容旧 JSON），「恢复默认」=`Recovery.restoreAll()`，Snackbar 显示导入摘要。**Redmi `bd6e7d6b` 真机 UI**：导出 9157B 官方格式 ZIP；恢复该机官方备份（1.5MB）→「后台限制 823；任务清理 1041；自启拦截 1055；唤醒锁 4；权限提醒 642」，`/data/system/thanox_x` 写入生效。**兼容边界**：仅名单类+`thanos.xml` 部分开关，`rules/db`(情景 DSL)/模板/跨应用启动/传感器/智能待机/常驻/组件禁用/`op_settings`/`priv_*` 不导入；测试后已清空名单并回滚开关（frp 白名单保留），详见 `regression-checklist.md`「数据备份/恢复」行。
- **设备隧道走 frp（按需）**：任何清理/自动配置/一键加速都会影响隧道 App，测试前先确认它在 `allow_pkgs` 白名单。
- **官方 `rules/db/rule.db` 情景规则可执行子集导入 `34a9aa7`/`c4fa8ae`/`2a1685a`/`b9c5c9f`**：`OfficialImport` 解析 `rules/db/rule.db` 的 `RuleRecord.rawJson` 与 `rules/global_rule_vars.xml`，映射到 `ProfileRules`/`SceneJson`；支持简单事实、前台切换、包名被杀、括号条件、`globalVarOf$*.contains`、toast/killer/launch/sh/su/ringer 子集和官方 Thanox 包名映射。单条失败不拖垮导入，摘要按原因计数。CI `51789605986` 产物 `thanox_2026.12.25(3672786).apk` 装红米实测：修复 shared_prefs 属主后导入样本摘要为「规则变量 11；规则 导入 8 / 跳过 16（9 if/循环方言未实现；7 未支持 API/高风险动作）」，`profile_rules_json`/`profile_rule_vars_json` 落盘，规则 UI 显示 8 条；样本中启用 8 条导入 5 条（id 1/2/3/16/26），19/22/25 属 if/循环或未支持 API 被跳过；16 条禁用样本中导入 id 9/23/24 禁用态，其余跳过。测试后已恢复基线，frp 白名单保留，详见 `docs/rule-import.md`。
- **一加下午耗电/云盘音乐划卡清理诊断（只读）**：Thanox 正常生效；疑似云盘音乐是 `com.ncmcloud.player`，划卡清理不生效是因为它同时在 `allow_pkgs` 与 `exempt_pkgs`。下午耗电主因是屏幕约 6h59m（2106mAh）和相机约 1h03m（632mAh），不是清理失效。`com.netease.cloudmusic` 已在 `restricted_pkgs` 与 `task_clean_pkgs`。
- **一加 `allow_pkgs` 收紧（用户指定，2026-12-25）**：已从 10 项收敛为 7 项，保留 `io.github.acedroidx.frp`、`app.revanced.android.gms`、`com.ncmcloud.player`、`com.iflytek.inputmethod`、`com.tencent.mm`、`org.autojs.autojs6`、`cn.ppps.forwarder`；移除 `com.mmbox.xbrowser`、`com.ctg.itrdc.clouddesk`、`com.yujian.ResideMenuDemo`。停应用后受控回写 `thanox_prefs.xml`，重启应用后 CleanupService 重建 `exempt_pkgs`，真机核对两者均为同一 7 项、守护进程运行。
- **一加后台运行/后台启动收紧（用户指定，2026-12-25）**：备份后 `bg_restrict`/`autostart_block` 从坏损巨名单收敛为 110 个非白名单第三方包；7 项 `allow_pkgs` 白名单均不在拦截名单。真机核对：两文件均 110 行、110 unique、无 `om.*` 坏行、`bg_restrict_off`/`autostart_block_off` 哨兵不存在；Thanox 进程存活，`exempt_pkgs` 为同 7 项，`start_log` 22:50 仍在 block 非白名单包。修改前备份在设备 `/sdcard/Download/thanox_bak_*_20261225_2300.txt` 与 PC `%TEMP%\codex\oneplus-bg-config\`。UI 未强跳验证：核验时前台是 `com.ctg.itrdc.clouddesk`，遵守一加在用红线。
- **一加配置快照已导 Notion（2026-12-26）**：只读快照经 `notion-mcp-setup` MCP `export_markdown` 导出，69 块写/读回一致，页面 [OnePlus Ace 3 Pro Thanox 配置快照 — 2026-12-26（含讯飞误杀排查）](https://app.notion.com/p/OnePlus-Ace-3-Pro-Thanox-2026-12-26-44204cb83503814a8d4dd6d66743a528)。基线：7 项 allow/exempt、`bg_restrict`/`autostart_block` 各 110、`task_clean_pkgs` 1051；`com.iflytek.inputmethod` 在 allow/exempt 且不在 task_clean。用户报告的讯飞误杀未复现，当前配置/代码不应杀输入法，待现场证据后再定位。本地导出稿在 `%TEMP%\codex\oneplus-thanox-notion-20261225\notion-export.md`。
- **一加后台保护追加 Clash Meta / Universal Copy（2026-12-26）**：`com.github.metacubex.clash.meta`、`com.camel.corp.universalcopy` 加入 `allow_pkgs`；重启 Thanox 后 `allow_pkgs`/`exempt_pkgs` 均为 8 项，目标进程存活。修改前备份在设备 `/data/local/tmp/thanox_prefs_before_add_clash_universalcopy.xml`，Notion 决策页已追加原因与证据。
- **首页状态卡 UX 对齐（2026-12-26）**：参考老版复刻实现 `423329c^:app/src/main/java/com/tomcat927/thanox/pro/ui/HomeScreen.kt` 与 `OxCard`（20dp 圆角、`cardBg`），`48b8a50` 恢复 CPU 单环 + Mem/Swap 双环，`1e45e3e` 将 `NavHeaderContent` 卡片容器改为老版/官方的 20dp 圆角与 `cardBgColor`。CI `51880510121` 成功，APK `2026.12.26(3673556)` 安装 Redmi `bd6e7d6b`；首启隐私弹窗确认后截图核对：状态卡白底圆角、CPU 1%、Mem 41%、Swap 44%，图例与双环无重叠。
- **一加 MicroG RE 后台运行调整（2026-12-26）**：`app.revanced.android.gms` 从 `allow_pkgs` 移除并 force-stop 常驻进程；保留在 `task_clean_pkgs`，不加入 `autostart_block`/`bg_restrict`，避免 YouTube/Morphe 关联启动失败。重启守护后 `exempt_pkgs` 为 6 项，两拦截名单无该包；配置备份在设备 `/data/local/tmp/thanox_prefs_before_remove_microg_allow_20261226.xml`，Notion 快照已追加调整记录。
- **一加重启后一键加速无响应修复（2026-12-26）**：重启后 UI 发送的隐式 `running_process.clear` 广播在 Android 16 排队（`terminalCount=0`），MicroG RE 配置本身仍正确（`allow/exempt` 6 项、无 MicroG RE）。先改显式广播（`077f586`）仍受 root/后台边界影响，随后改为 UI 直接 `startForegroundService(CLEANUP_NOW)`（`7f0f95d`），`CleanupService.doCleanup("手动")` 增加同款 Toast；CI `51887038829` 成功，APK 已装一加并触发一次手动清理，stats 落 `[手动] 已清理`。
- **一加重启后 MicroG RE 只读核对（2026-12-26 11:04）**：`app.revanced.android.gms` 无 pid、无服务、`stopped=true`；`allow_pkgs`/`exempt_pkgs` 均为指定 6 项且无 MicroG RE。UI「后台运行」列表显示的开关状态不是当前进程状态，且 MicroG RE 未加 `bg_restrict` 是为允许 YouTube/Morphe 关联启动。APK 为 `2026.12.26(3673617)`，`CleanupService` 前台运行；stats 曾记录 11:00:35 `[手动] 已清理 2 个`。若 UI 点击仍无 Toast，需抓取点击时刻 logcat/stats 进一步定位。
- **一加桌面入口丢失修复（2026-12-26）**：根因是 `build.yml` 仍构建旧根 `:app`（无 UI launcher 的引擎壳），push main 后误装 `2026.12.26(3673617)`；包/数据仍在，但 PM 无 LAUNCHER activity。已切 build.yml 到 port 合并包 `:app:assembleRowRelease`（JDK21/Gradle8.11.1/android_sdk，artifact 路径 `port/out/app/**/*.apk`）。首次构建又暴露 Java 调用 Kotlin companion 方法缺 `@JvmStatic`（快捷方式/QS 磁贴），`115b29a` 补上后 CI `51890320397` 绿；一加覆盖安装 `2026.12.26(3673648)`，`cmd package resolve-activity` 已解析 `com.tomcat927.thanox.pro/now.fortuitous.thanos.main.NavActivity` + LAUNCHER，进程存活。后续从 `thanox-release-apk` 安装入口产物。
- **一键加速遵守后台运行开关（2026-12-26）**：用户指出 MicroG RE 在「后台运行」显示打开但仍会被一键加速清理。根因是 `Rules.cleanBackground()` 只保留 `allow_pkgs`/`protect_pkgs`，未读 `bg_restrict`；而该页开关状态映射为“未进名单=打开”。修复 `1b58835` 后循环保留条件包含 `p !in bgRestricted`，与官方 tips（锁屏清理和一键加速均保留勾选项）一致。CI `51894138720` 绿；一加覆盖安装 `2026.12.26(3673684)`。只读核对：`bg_restrict` 无 `app.revanced.android.gms`，MicroG RE 当前 pid `28664`；是否被实际保留待用户点一键加速后核对 stats/logcat。
- **后台运行语义收敛（2026-12-26）**：官方 `feature_desc_bg_restrict` 只承诺锁屏清理/一键加速保留，未承诺拦截 service/broadcast/provider 启动；官方 profile `kill-bg-app.json` 对“后台运行禁止列表”的行为是前台切换离开 6 秒后强停。原 `ProcStartObserver` 把 `bg_restrict` 当作后台进程启动黑名单，会导致关闭 MicroG RE 后无法被 YouTube/Morphe 关联启动。`0ea9071` 移除该误用，`autostart_block` 继续负责启动拦截。CI `51896086497` 绿，一加已装 `2026.12.26(3673702)`。尝试 root 直写 `bg_restrict` 关闭 MicroG RE 被设备 SELinux/权限拒绝（`magisk:s0` 读/写 `system_data_file` 名单失败），改由用户在 Thanox UI 手动关闭后核对。
- **优先级 1–4 收尾（2026-12-26）**：应用稳定性维护假开关已移除；导入器补 `resident_pkgs` 与 `start_rules` DENY 子集；规则 DSL 支持顶层 if/else-if 安全分支。官方通知记录器接入 `NotifWakeHook` 的 NMS hook，记录文件为 `/data/system/thanox_x/notif_record_*`；开关、全部应用/每应用名单、分页/关键词/日期查询、统计和清空经 P1 bridge 映射；Toast/Clipboard 继续禁用并标注未实现。main HEAD `7b7ded5`，CI run `51923990354` success；Redmi 安装 `2026.12.26(3673969)` 后完整样本 UI 导入实测摘要为「规则变量 11；规则 导入 9 / 跳过 15（8 if/循环方言未实现；7 未支持 API/高风险动作）」，prefs 有 9 条规则和 11 个变量，规则 UI 显示启用 1/2/3/16/22/26、禁用 9/23/24。
- **首页功能磁贴返回前台同步 `f8c3ef6`（2026-12-26）**：设置→功能开关关闭「隐匿」后，设备上 `PREF_KEY_FEATURE_FLAG_6=false` 已持久化，但 `NavViewModel2.onResume()` 原本只更新 resume 标记；首页 `loadFeatures()` 只在首次组合执行，返回后磁贴沿用旧 state。修复为 `onResume()` 重读过滤后的功能列表，`NavScreen`/`AllNewNavScreen` 共用生效。CI `51929521854` 绿；APK `2026.12.26(3674021)` 已装 Redmi 和一加。Redmi UI 实测：关闭隐匿→返回首页，隐私磁贴由 6 个变 5 个且「隐匿」消失；再开启→返回后恢复显示，开关状态已还原。
- **乖巧模式/任务模糊 AIDL 桩接线 `c3baf1f`（2026-12-26）**：官方 UI 的 SmartStandby/RecentTaskBlur AIDL 16+4 个方法此前走 `IActivityManager.Default()` 空桩，导致开关读写不落盘。现映射为 `Prefs` 的 11 个 `smart_standby_*`/`recent_task_blur_*` 键，名单读写带 3s 缓存。CI `51939225134` 绿，APK `2026.12.26(3674111)` 已覆盖安装一加。设备 UI 切换验证因用户正在使用暂时未做；当前仅确认版本号 3674111 和首启隐私弹窗可确认。注意：本修复只接线 prefs，引擎侧还没有消费这些键的实际执行逻辑。
- **一加 AdAway 后台配置（2026-12-26 21:47）**：`org.adaway` 加入 `autostart_block`、`bg_restrict`、`task_clean_pkgs`；`allow_pkgs`/`exempt_pkgs` 无该包。根因是 AdAway 6.1.4 通过 root/hosts 生效，无需常驻后台。核对结果：两个 `/data/system/thanox_x` 名单均含 `org.adaway`，`thanox_prefs.xml` 的 `task_clean_pkgs` 含该包，`allow_pkgs`/`exempt_pkgs` 不含。输入法已还原为讯飞。
- **一加自定义白名单清理（2026-12-26 22:24）**：`one.yufz.hmspush`、`com.huawei.hwid` 设备上均未安装，属于旧配置残留，已从自定义白名单移除；剩余 `com.google.android.apps.photos`、`com.github.metacubex.clash.meta`、`com.camel.corp.universalcopy`。修改前备份在设备 `/data/local/tmp/thanox_prefs_before_remove_hmspush_hwid.xml`。
- **划卡即停改即时通道（2026-12-29，一加）**：`2e33dac` system_server 在 `onRecentTaskRemoved` 定向广播 `thanox.a.task.removed`（文件 `task_removed` 兜底保留）+ app `CleanupService` ~800ms 复核后强停记「划卡清理(即时)」；`560b6a2` handledAt 改 ConcurrentHashMap；`e0223df` 15s 防重窗口内轮询不再重复强停/日志。CI `52343533357` 绿，release `3677346`(2026.12.28) 已装一加。重启后 system_server(pid2918, 12-29 01:33 boot) 载新代码（`XposedServer installed`+`broadcast hooks=3`）。真机以 ATMS 移除 `com.zhisheng.weather` root task 触发同一 `onRecentTaskRemoved` 回调：logcat `Sending non-protected broadcast thanox.a.task.removed from system 2918`→`Force stopping com.zhisheng.weather`，stats 仅 1 条即时记录、无 5s 兜底重复，约 1.1s（含 800ms 复核）。一加 launcher 自动翻转、脚本合成上滑被判为回桌面，故未复制真实手指划卡；手指划卡走同一回调。

## 已知缺口 / 待定（勿造假开关）
- **「设置 → 通用 → 应用稳定性维护」开关已移除**：引擎仍无对应实现，`IActivityManager.isAppStabilityUpKeepEnabled` 保留兼容层但不再被设置页消费；UI/SettingsState 已删除该字段与开关，避免假开关。

## 下一步（按顺序）
1. ~~合并回 main~~ 已完成（`f1217b4`，CI success）。可选后续：①清理根 `:app` 旧壳（保留与否待定——它仍可编译，作为回滚参考成本低）；②`build.yml` 是否需要触发条件/产物调整（当前每次 push main 都构建根 :app）。
2. 每步：只 add 本任务路径 → `git diff --cached --check` → commit → push → CI → 真机证据 → 文档。
3. **规则导入后续**：已导入可执行子集；如需继续扩展循环、WiFi/蓝牙/data/io/thanos API 与自定义事实，先按 `docs/rule-import.md` 的样本与安全边界设计，不引入假成功。
4. 真机取证踩坑（2026-12-24）：`input` 无反应先 `screencap` 看是否全黑=屏幕已灭（约 30s 超时），`input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard` 后再操作；偶发横屏时 `input` 坐标按 `cur=2400x1080` 取（勿用竖屏 y 值，滑动起点越界会静默失效）；隧道 `device offline` 先 `adb disconnect/connect 127.0.0.1:15569` 重连，本机 visitor 进程死了要 `stcp-tunnel.ps1 start` 重启；讯飞输入法会吞 `input text`（字符进候选栏不 commit），需临时 `ime set com.android.inputmethod.latin/.LatinIME`，测完还原；`AioAppListActivity` 未 exported 不能 `am start` 直达；对话框「确定」按钮可能被键盘遮挡，先 BACK 收键盘再点；AppPicker 多选行点击后图标变红勾、确认 FAB 在右下角「完成」。

## 关键决策 / 约定
- 只做真功能；做不到的标「需 Xposed/不支持」并禁用，不做假开关；有损映射如实标注。
- 单 APK 相关只在 `feat/single-apk`；单包全量验证通过前不动 `main`/`port/p0`（main=`e465c7f`、port/p0=`7168d1a`）。
- 应用锁不迭代（用户决定 2026-12-22）；「卡片模糊」不复刻。
- 不本地构建；CI 触发 `port-base-build.yml` 需 `gh workflow run port-base-build.yml --ref feat/single-apk`；build.yml 监听 push。下载一律走 Clash 代理 `$env:HTTPS_PROXY='http://127.0.0.1:7897'`，禁止直连。
- 禁止 git add -A / git add .；多引号/中文远端命令一律写 sh 脚本 push 到 /data/local/tmp 再 `su -c 'sh ...'`。
- 设备红线：禁止 adb 改自动旋转/亮度等系统设置；导航只用 uiautomator dump + input。

## 坑速记（本会话新增）
- LSPosed `trace()` 只记前 60 条且 poll 心跳（每 50 tick≈5s 一条）很快耗尽；fileread 无 trace——文件副作用 + UI dump diff 取证更可靠。
- 改 modules_config.db 后 lspd 不重读（内存缓存）；system_server 软重启可重置 trace 但不刷新 scope 缓存 → 需整机重启。
- `com.android.providers.settings` 的 provider 跑在 system_server 内（scope 加它会随 system 域加载）；`com.android.phone` 是独立 uid 1001 进程，重启进程即可加载。
- 哨兵文件名实测为 `autostart_block_off`/`bg_restrict_off`（非 autostart_off）。
- 全局开关「后台启动」页顶部 [816,479][959,611] 区域；开关条语义与文件名的对应见 P1IThanosBridge.kt 449-533。

## 关键文件 / 链接
- 规则 AGENTS.md；设备 docs/devices.md；清单 docs/thanox-feature-parity.md；归档 docs/progress-log.md；回归 docs/regression-checklist.md；合并方案 docs/single-apk-merge-plan.md；Xposed 设计 docs/xposed-module.md。
- 4.4 关键代码：`port/app/.../p1/P1IThanosBridge.kt`（op 调用点 17 处/7 op）、`port/app/.../p1/XposedClient.kt`、`port/engine/.../xposed/XposedServer.kt`（dispatcher 425-463、trace 51-54）、`port/engine/.../xposed/HookEntry.kt`（scope 分派 93/95、SELF_PKG 豁免）。
- 引擎名单目录 `/data/system/thanox_x/`；LSPosed 日志 `/data/adb/lspd/log/modules_*.log`；模块 scope `/data/adb/lspd/config/modules_config.db`（mid=8011）。

## 如何验证（实操速查）
- CI：`gh workflow run port-base-build.yml --ref feat/single-apk -R tomcat927/thanox` → `gh run watch <id> --exit-status --interval 15`（Maven 429 用 `gh run rerun <id> --failed`）。
- 取包（先设代理）：`gh run download <id> -D <tmp>\apkNN` → `adb -s 127.0.0.1:15569 install -r` → `am start -n com.tomcat927.thanox.pro/now.fortuitous.thanos.main.NavActivity`。
- 隐私弹窗按 versionCode 弹（`PREF_PRIVACY_STATEMENT_ACCEPTED2_V_<versionCode>`），新 versionCode 首启点「确定」[798,1802][876,1857]。
- 真机导航：先 `input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard`；动画中 dump 会报 null root，等前台后重试；控件树中文用 python 解析（PowerShell 控制台乱码仅显示问题）。
- 收尾：清测试数据/临时脚本、git status 空、远端 SHA==HEAD、通知基线核对（POST_NOTIFICATIONS granted=false、appops ignore、importance NONE）。
