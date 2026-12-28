# Thanox 个人版 · 全流程回归清单（单 APK 合并版 2026.12.24）

> **v0.12.0 旧清单（红米口径，根引擎 UI）见下方「附录：v0.12.0 历史清单」**——单 APK 合并后官方 UI 已是唯一界面，回归对象改为**合并包 `com.tomcat927.thanox.pro` versionCode `3671025` / versionName `2026.12.24`**（分支 `feat/single-apk` HEAD `a972e72`，CI `51538554424`）。

- 设备：红米 Note 12 Turbo（型号 `23049RAD8C`，序列号 `bd6e7d6b`，Android 13，LSPosed mid=8011，adb `127.0.0.1:15569`）
- 方法：冷启 App（`am start -n com.tomcat927.thanox.pro/now.fortuitous.thanos.main.NavActivity`）→ 逐页进入 → `uiautomator dump` 控件树核对 + 文件副作用（`/data/system/thanox_x/`、`thanox_prefs.xml`）+ LSPosed 日志取证。
- 图例：✅ 通过（附证据）；⏳ 待跑（全量回归未开始）；⚠️ 有损映射（如实标注）。

## 一、安装 / 身份 / 装载
| 项 | 期望 | 结果 |
|---|---|---|
| 覆盖升级 | `install -r` 合并包覆盖现引擎，数据/LSPosed 身份保留 | ✅（`959e1eb` 真机验证；prefs/名单零迁移） |
| 桌面入口 | `cmd package resolve-activity --brief -c android.intent.category.LAUNCHER -a android.intent.action.MAIN <pkg>` 解析到 `NavActivity` | ✅（2026-12-26 OnePlus `2ef961c6` / `115b29a` / CI `51890320397` / `2026.12.26(3673648)`：解析 `com.tomcat927.thanox.pro/now.fortuitous.thanos.main.NavActivity`；误装旧根 `:app` 引擎壳会只有 `LockActivity`） |
| LSPosed legacy 装载 | 重启后 `Loading legacy module com.tomcat927.thanox.pro` → `hook loaded in android` → `XposedServer installed (methods=5)` → `StartRuleHook installed` | ✅（`406c865`+`c281527` 后多次重启验证） |
| scope 四项 | `system` / `com.android.providers.settings` / `com.android.phone` / 自身 全部装载 | ✅（2026-12-24 整机重启：`hook loaded in com.android.providers.settings (pid=system_server)`、`hook loaded in com.android.phone (pid=3768)`、`device-id call getImeiForSlot` 拦截 GMS） |
| 隐私弹窗 | 新 versionCode 首启弹「隐私协议」，点「确定」进首页 | ✅（`a972e72` 验证） |

## 二、首页 / 加速入口
| 项 | 期望 | 结果 |
|---|---|---|
| 首页 dashboard | 状态头真实数据（运行数/内存/交换/CPU）+ 功能格 | ✅（`a972e72`：「68 个应用运行中 / 5.54GB/11.72GB / CPU 1%」） |
| 进程管理 | 「运行中 - N」真实进程/服务（`proc` op） | ✅（`154795a`：5 项真实应用 + trace count=74 svc=78） |
| 后台启动（逐行开关） | 开关写 `autostart_block`（fileappend/filewrite） | ✅（op 取证：开飞书→+lark 行、关→移除且无丢失） |
| 后台启动（全局开关） | 哨兵 `autostart_block_off`（filewrite/filedel） | ✅（关→生成内容 `1`、开→删除） |
| 后台运行（逐行/全局） | 同构 `bg_restrict`/`bg_restrict_off`；行开关打开=不在 `bg_restrict`；名单只影响锁屏/一键加速清理，不拦截后台启动 | ✅（2026-12-24 合并包真机：逐行点「核心破解」→`bg_restrict` 841→843 行、+`com.coderstory.toolkit`，再点回→841 行/toolkit 0；全局关→哨兵 `bg_restrict_off` 内容 `1`(1B)，开→哨兵删除。2026-12-26 `0ea9071` 对齐官方语义：`ProcStartObserver` 不再用 `bg_restrict` 拦启动） |
| 任务清理 / 智能冻结 | 勾选直写 `thanox_prefs.xml`（同进程 `Prefs`） | ✅（`959e1eb`：`task_clean_pkgs`/`freeze_pkgs` 直写核实） |
| 一键加速 | 清理后台 + Toast「已经清理部分后台任务」，保留 `allow/protect` 和后台运行开关打开的应用 | ✅（2026-12-24 真机：点「加速」→运行数 39→34、内存 4.86→4.80GB；白名单 `io.github.acedroidx.frp` 存活 pid 6176。注：首次点击只唤醒屏幕，需再点一次。2026-12-26 修复 `1b58835`：`Rules.cleanBackground()` 补读 `bg_restrict`，勾选“后台运行”的应用在一键加速时保留） |
| 权限管理 | 记录页 + `perm_log` | ✅（页面正常；perm_log 运行时追加 1 行已观察） |

## 三、隐私 / 应用浏览
| 项 | 期望 | 结果 |
|---|---|---|
| 隐匿页 | 进入不崩溃、开关/筛选/列表渲染 | ✅（`a972e72` NPE 修复后验证） |
| 白名单 | 读取 `exempt_pkgs` 渲染 | ✅（fileread 取证；44B 文件渲染正常） |
| 受监视的应用 | 开关写 `watch_apps` | ✅（2026-12-24 真机两处入口均验证：隐私提醒页右上角按钮进列表点「极光清理」→`watch_apps` +`fancyclean.security.battery.phonemaster`(原 3 行保留)，再点→还原；应用详情页「受监视的应用」开关同样双向写、已还原） |
| 查看全部应用 / 应用集 | 真实应用列表（`pkgmap`） | ✅ 列表（`查看全部应用` 页渲染真实应用、行可点进详情）；✅ **应用集 CRUD（`cb3ff23` 修复后复测通过，2026-12-25）**：新建「rgtest」→确定直接进编辑页、`appsets_json` 落盘；FAB 添加成员（选择器选「极光清理」→完成→编辑页显示、`pkgs:["fancyclean..."]`）；列表页渲染自定义集（`rgtest 包含1个应用`）；长按→删除→`appsets_json` 清空为 `[]`。存储对接引擎 `AppSets`（与 v0.12.0 官方导入同一 `appsets_json`） |
| 应用详情 | ⚙/⋮/冻结段/受监视 | ✅（2026-12-24：`AppDetailsActivity` 打开「极光清理」；`更多选项` 菜单=应用模板配置/备份组件设置/导入组件设置；配置项 `后台启动` 开关实测 `autostart_block` 1060→1059 行(移除 fancyclean)→再点回 1061 行，sorted diff 与备份一致；`受监视的应用` 双向写 `watch_apps`；冻结走智能冻结/进程页，不在详情页） |

## 四、进程管理细节
| 项 | 期望 | 结果 |
|---|---|---|
| 筛选桶 | 三方/全部/系统/白名单/已冻结/快捷代理 | ✅（2026-12-24 合并包真机：进程管理页应用集下拉六桶逐桶点选——三方=运行中-5（讯飞2进程4服务/HMS…）、全部=26（含 Android 系统 518MB）、白名单=1（frp 1进程1服务）、已停用=空、快捷代理=空；系统桶随「全部」覆盖；数据与 v0.12.0 时代一致〔26 vs 28 为运行态波动〕） |
| 详情页 + 强停 | 进程/服务卡 + 「停止」按钮真实杀进程（forcestop op） | ✅（op 取证：停 Clash→进程消失 5→4） |

## 五、设置 / 其它
| 项 | 期望 | 结果 |
|---|---|---|
| 设置页全部子页 | 功能开关/恢复工具/导入导出/关于 | ✅（2026-12-24 真机全子页走查：①「功能开关」24 项渲染+闸门闭环（关「一键加速」→flag 落盘+重启后首页格消失、重开→恢复；开关变化需重启 App 生效，属官方语义）；②设置页开关：全局白名单/尽力省电/启用自动配置/自动配置模板通知已接线（映射引擎 `Prefs` 的 `KEY_GLOBAL_WHITELIST`/`KEY_ECO_SAVER`/`KEY_AUTO_CONFIG`/`KEY_TEMPLATE_NOTIFY`，`bc019f0`+`607918c`；四开关均在 `v2026.12.25-3672250` 一加真机验证：UI 显示=pref 且逐个 tap 双向落盘）；**应用稳定性维护已移除（引擎无实现，不做假开关）**；③恢复工具子页 RecoveryUtilsActivity（恢复应用组件设置+手动说明）✅；④策略（启用自动配置/显示通知/模板设置/配置模板）；⑤数据（备份/恢复）；⑥外观（显示版本信息/显示包名/Dynamic color/Dark mode FOLLOW_SYSTEM）；⑦开发者（显示当前活动/流量详情/新版权限管理/Test New home screen/导出日志）——Test New home screen 开关实测落盘生效；⑧关于（应用信息 `2026.12.24, 3671025, thanox@tornaco:58e5`/群组/开放源代码许可/已订阅/Since 2016）。反馈弹窗（含导出日志按钮）正常 |
| 首页功能磁贴返回同步 | 从功能开关页返回后，磁贴按最新开关过滤；不需要重启 App 或强杀重进 | ✅（2026-12-26 `f8c3ef6` / CI `51929521854` / Redmi `bd6e7d6b` / `2026.12.26(3674021)`：关闭「隐匿」返回首页，隐私磁贴 6→5、「隐匿」消失；再开启返回后恢复；一加已装同版本） |
| 运行记录 / 场景 | 列表 + 建场景 | ✅（**`cb3ff23` 修复后复测通过，2026-12-25**：①「通知中心→记录器」不再崩溃——页面正常打开、空列表干净渲染、无 FATAL（此前 `NotificationRecordPagingSource.kt:71` NPE 复现 2 次）；②「情景模式」列表不再永远转圈——空列表干净渲染；③规则保存诚实失败——新建→JSON→保存弹「语法错误：此版本未实现情景规则引擎（profile rule engine），无法保存规则」（`addRule` 回调 `onRuleAddFail`，不再静默）；④总开关双向持久化 `scenes_master_enabled` false↔true（映射引擎 CleanupService 场景执行总开关）；⑤情景模式编辑器/选择文件格式/更多选项菜单/退出确认均正常（2026-12-24 已验）。**2026-12-26 更新**：官方通知记录器已接入 NMS hook 与文件后端；Toast/Clipboard 仍禁用并标注未实现。**Test New home screen 开关 ✅**：设置→开发者→开启→`NEW_HOME=true` 落盘→重启生效 `applyNewHome: true`（AllNewNavScreen 启用） |
| 通知基线 | 无守护通知残留（POST_NOTIFICATIONS granted=false、appops ignore、importance NONE） | ✅（`a972e72` 后复查与基线一致） |

## 结论（滚动更新）
- **单包全量回归收口（2026-12-25）**：全部条目 ✅；此前发现的 4 个 P1 桥缺口已修复（`d9897a4`+`cb3ff23`，CI `51623473814` success，APK `2026.12.24(3671542)`）并在真机复测通过：①应用集 CRUD 全链路（新建/添加成员/列表渲染/删除，落 `appsets_json`）；②记录器不再崩溃（空列表）；③情景模式列表不再转圈（空列表）；④规则保存诚实失败（弹「未实现规则引擎」）+ 总开关持久化 `scenes_master_enabled`。
- **release 线（minify 合并包）一加验证（2026-12-25）**：`v2026.12.25-3672250` 在 OnePlus Ace 3 Pro（PJX110 / `2ef961c6` / A16）覆盖安装成功、数据保留、整机重启后装载链全绿（`Loading class ...HookEntry` → `hook loaded in android` → 9 hook → `XposedServer installed`）；设置页四开关（全局白名单/尽力省电/启用自动配置/模板通知）UI 显示=pref 且逐个 tap 双向落盘，已还原。`v2026.12.25-3672190` 首验暴露 minify 装载崩溃（`ClassNotFoundException: ...HookEntry`），proguard keep 修复 `db7e3d1`。
- 如实标注的能力边界：官方规则编辑保存仍诚实失败（导入侧只覆盖可执行子集）；通知记录器只支持一般通知，Toast/Clipboard 禁用；不做假数据。设置页「应用稳定性维护」因引擎无实现已从 UI 移除，不保留可点击假开关。
- 历史缺口（v0.12.0 口径）见附录；根引擎 UI 已被官方 UI 替代，旧清单仅作参考。
- 历史缺口（v0.12.0 口径）见附录；根引擎 UI 已被官方 UI 替代，旧清单仅作参考。

---

# 附录：v0.12.0 历史清单（根引擎 UI，2026-12-12/13，Redmi 口径）

- 设备：红米 Note 12 Turbo（型号 `23049RAD8C`，adb 序列号 `bd6e7d6b`，Android 13，`ro.product.marketname`=红米 Note 12 Turbo）
- APK：versionName `0.12.0` / versionCode `12`，构建 run `48616749240`（GitHub Actions 全绿）
- 方法：每页先冷启 App（`am force-stop` + `am start`）→ 逐页进入 → 用 **无障碍控件树** 核对关键控件是否存在，辅以截图；页面返回统一用左上 `←`。
- 图例：✅ 通过；⚠️ 通过但有说明；❌ 未通过/缺失。

## 一、首页 / 仪表盘
| 项 | 期望控件 | 结果 |
|---|---|---|
| 顶栏 | ☰（进设置）、电源图标（点开「立即重启 / 你确定吗？请谨慎操作！ / 取消·确定」，确定才 `su -c reboot`） | ✅（2026-12-12 复刻官方；原自造 `◐ 系统状态` 已移除） |
| 标题 | `Thanox Pro` | ✅ |
| 状态卡 | `CPU`、`Mem`、`Swap`、可用内存；点击进入「进程/运行」页（对齐官方进程管理） | ✅（2026-12-26 `1e45e3e` / CI `51880510121` / `3673556` 真机截图：CPU 单环 + Mem/Swap 双环、20dp 圆角白底卡片，无重叠） |
| 正在运行卡 | `正在运行 N` + 应用图标墙（可点开） | ✅ |
| 加速格 | 一键加速/后台启动/后台运行/任务清理/智能冻结/最近打开/查看全部应用 | ✅ |
| 隐私格 | 隐匿/权限管理/应用锁/隐私提醒/关闭传感器（可用/说明页）；**卡片模糊=无需复刻（用户确认，不在范围）** | ✅（2026-12-12：应用锁页顶栏「⚙ 设置」可改 PIN(默认1234)；移除解锁统计卡，控件树验证 hasStatCard=false）；2026-12-13 对照官方设置齿轮已实现：验证方式(图案/PIN)/设置图案/隐藏图案轨迹(说明)/锁屏后·任务移除·应用切换 三种重新验证(真开关+接 CleanupService)/组件白名单(禁用标注)；真机验证：设 ImgInk 应用锁→解锁写入 `applock_unlock_com.imgink.uploader`→锁屏(POWER)→全部 `applock_unlock_*` 清除(0 键)，已复原(移出 ImgInk、无 unlock 键)；另 2026-12-13 验证方式支持「跟随系统」(KeyguardManager 系统锁屏验证，无系统锁屏自动 PIN 兜底)：设置选「跟随系统」→`applock_verify_mode=system` 持久化、LockActivity 显示「使用系统锁屏验证」+「或输入 PIN 兜底」(本机未设系统锁屏,走 PIN 兜底)，已复原 verify_mode=pin |
| 拓展格 | 移花接木/乖巧模式/唤醒锁拦截/经典双开/打开其他应用（彩色+提示）；情景模式、后台保护→打开独立页 | ✅（2026-12-12：打开其他应用页含搜索 + 三方/所有筛选 chips；2026-12-13：搜索改**顶栏内式**(🔍→顶栏搜索框,自动聚焦+取消,搜索时隐藏 hint)，真机 Redmi Note 12 Turbo/23049RAD8C/`bd6e7d6b`/Android13 验证：输入「微信」过滤为微信；后台保护=独立 protect 名单(无使用卡、清理时保留)，勾选写 protect_pkgs 已还原；筛选默认 全部(对齐官方)、逐行对照官方后台保护(全部/默认+行名称/开关)一致；打开其他应用官方行含 询问/允许(需Xposed)，本版启动器降级(页内明示)；经典双开页补官方实验性警告文案(控件树验证 hasWarn=true)） |
| 通知中心 | 通知亮屏(按应用)/记录器 可用；微信代收=**无需复刻（用户确认，不在范围）** | ✅（2026-12-13 逐屏对照官方并修复结构：首页磁贴由「快捷弹窗」改为**进入应用列表页**(标题+使用卡+▽三方/≡默认+搜索+列表，去非官方 hint)；列表主开关同步写 `/data/system/thanox/notif_wake`(NotifWakeHook.enabled)，按应用名单写 `notif_wake_apps`；真机验证：磁贴进列表页、主开关 OFF→notif_wake=0/ON→1、勾选123云盘→名单含 com.mfcloudcalculate.networkdisk、取消→清空；记录器改为**按应用列表页**(对齐官方:使用卡+筛选+应用开关)，开启应用→`logger_pkgs`、前台切换写运行记录「记录器：com.imgink.uploader 前台」，已复原 logger 空） |

## 二、加速入口
| 入口 | 期望 | 结果 |
|---|---|---|
| 一键加速 | 清理后台 + Toast「已经清理部分后台任务」，保留 `allow/protect` 和后台运行开关打开的应用 | ✅（2026-12-25 Redmi Note12 Turbo `bd6e7d6b` / `v2026.12.25-3672451` 真机 UI 实测）：官方 UI 只发隐式广播 `thanox.a.running_process.clear`，合并包原缺接收端；`23437aa`+`9a07ff3`（接收器移到引擎 core 包防 R8 改名）、`cf337e5`（隐式广播被 Android 8+ `Background execution not allowed` 拦 → `ThanosApp.onCreate` 动态注册 `ContextCompat.registerReceiver` + 接收器 1s 去重）。真实点击首页「一键加速」→ logcat `Force stopping`=5（com.huawei.hwid/org.autojs.autojs6/com.camel.corp.universalcopy/com.github.metacubex.clash.meta/zn.qhrzxfrz.hbdf.o），链路打通。白名单：`thanox_prefs.xml` 的 `allow_pkgs` 含 `io.github.acedroidx.frp`（此前会被一键加速误杀导致 adb 隧道断）；清理后 frp pid 14840 存活、`Force stopping io.github.acedroidx.frp`=0。注：`am broadcast` 从 shell(uid 2000) 发会被 `not exported` 拒绝，测试走 UI。2026-12-26 `1b58835` 补齐 `bg_restrict` 保留语义；一加已装 `2026.12.26(3673684)` |
| 后台启动 | 页面：**官方大标题布局**——第一行 返回(arrow_back)+图标动作「启动记录/规则/搜索」，第二行 32sp「后台启动」；**无独立 hint 行**；「使用“后台启动”」开关条 ⓘ→弹窗「后台启动/允许选中的应用自启动、关联启动/确定」；使用卡+▽三方/≡默认+开关列表；列表行仅应用名(无副标题，行点击进详细记录)；🔍→**顶栏内搜索框**(自动聚焦+✕仅清空关键词；Back 退搜索) | ✅（**2026-12-22 对齐官方 8.4-row 顶部/文案（`20110bd`/`3e4b13a`/`520a875`/`08474fb`，CI `51075554199` 全绿）**：真机 Redmi Note 12 Turbo/23049RAD8C/`bd6e7d6b`/Android13 控件树核对——顶栏 `desc=Back/启动记录/规则/搜索`、32sp「后台启动」大标题、无 hint 行、开关条 `Info`；ⓘ 弹窗 texts=`后台启动/允许选中的应用自启动、关联启动/确定` 与官方一致；已移除列表行非官方副标题「查看该应用启动记录」。**2026-12-13 记录**：搜索框移入顶栏自动聚焦、Back 退搜索、开关默认允许、关闭某应用=禁止自启→写 `/data/system/thanox/autostart_block`(Xposed ProcessList 拦截)，真机验证通过） |
| 后台运行 | 页面：**官方大标题两行**（Back arrow_back + 设置齿轮 + 搜索；第二行 32sp「后台运行」）；**无独立 hint 行**；「使用"后台运行"」开关条 ⓘ→弹窗「后台运行」+`feature_desc_bg_restrict` 长文案+「确定」；筛选 ▽三方/≡默认；开关列表(行仅应用名，回显已存状态) | ✅（**2026-12-22 对齐官方 8.4-row（`30e438d`，CI `51083008350` 全绿）**：真机 Redmi `bd6e7d6b` 控件树——顶栏 `desc=Back/设置/搜索`、32sp「后台运行」大标题、无 hint 行、开关条 `Info`；ⓘ 弹窗文案与官方逐字一致。**语义**：沿用本项目白名单模型（勾选=允许后台/免清理，默认未勾选=会被清理），与官方默认全允许不同属既定设计。**2026-12-12 记录**：主开关=真开关接 Features 持久化、关闭→首页入口闸停；齿轮→自动化页(清理策略)对齐官方 BgRestrictSettings） |
| 任务清理 | 页面：标题+「任务清理名单」hint+使用卡+筛选+开关列表 | ✅（2026-12-12：使用卡 ⓘ 可点弹功能说明，对齐官方 Info；主开关接 Features 真启停；顶栏移除不可点假 ⚙，仅 ← 与 🔍，对齐官方任务清理页；行内仅应用名、去包名副标题，对齐官方 AioAppList 行） |
| 智能冻结 | 首次进入弹「智能冻结」警告（`确定`/`取消`，仅一次）；确认后持久记忆，之后直接进按应用冻结列表（无强制倒计时） | ✅（2026-12-12 改：去除非官方 10s 等待，改为首次提示一次） |
| 最近打开 | 独立页：标题「最近打开的应用」+`▽三方`/`≡默认` 筛选 + 列表(强停) + `查看全部应用` | ✅ |

## 三、应用浏览 / 详情
| 页面 | 期望 | 结果 |
|---|---|---|
| 查看全部应用 | 标题 + `▽三方`/`≡默认` 真下拉 + 图标列表 + 右下**单个「应用集」FAB**；顶栏 🔍→顶栏内搜索框(自动聚焦+✕清空关键词+Back退搜索) | ✅（2026-12-13 逐屏对照官方：**移除**非官方的「共N个」计数与「❄冻结」FAB(官方仅 1 个「应用集」FAB),真机核对 official；搜索改顶栏内(自动聚焦/✕清空/Back退搜索)，真机验证） |
| 应用详情 | `应用信息`(图标+名称+包名+版本+**UID+目标SDK+安装来源+安装/更新时间**) → `配置项`(后台启动/后台运行/任务清理/隐匿/受监视的应用/通知亮屏) → `高级 AppOps` → `操作`(下方需滚动) | ⚠️ 全部控件存在；`操作`区需滚动；信息已增强(真 PackageManager 数据, 已截图核对)；2026-12-12 顶栏移除假⚙(hasGear=false)、加官方样式「⋮」overflow=复制包名/打开应用/强制停止，控件树验证菜单弹出；隐匿行摘要「未设置/已隐藏」控件树验证显示「未设置」；受监视说明对齐官方「应用使用某些权限时发出提醒」；加「冻结」段·智能冻结成员开关(写 Prefs.freeze，控件树+freeze_pkgs 写入/还原验证)；含「活检解冻(DOL)」「乖巧模式」禁用行(均显示 需Xposed，控件树验证)；通知亮屏行仅标题+开关(去 summary，对齐官方，控件树验证)） |
| 不支持项样式 | 隐匿/受监视/通知亮屏 = **真开关**（写 `/data/system/thanox/{hide_apps,watch_apps,notif_wake_apps}`，由本项目 Xposed 模块消费；说明文字内联标「Xposed」） | ✅（2026-12-12 复核：三项均为可用开关且接 Xposed hook，不再是无开关说明行） |
| 应用集 | 内置预设集(全部/三方/系统/白名单/已冻结,含N个应用+预设标签) + 自定义分组(新建/加减 app/整组一键 允许后台·任务清理·清理·冻结·删除)，持久化 | ✅（2026-12-13 逐屏对齐官方补内置预设集并真机核对：预设全部791/三方217/系统574/白名单2/已冻结0，均带「预设」标签+「包含N个应用」；自定义组 TG1 允许后台/任务清理双写、冻结 suspended 已核） |

## 四、权限 / 运行
| 页面 | 期望 | 结果 |
|---|---|---|
| 权限管理 | 标题 + 「记录权限使用」开关卡 + 近期敏感权限使用记录（接 Xposed PermNotifyHook 的 perm_log 日志；非静态权限项列表） | ✅（功能版：开关 + 日志页） |
| 进程管理（原运行中应用） | 标题「进程管理」+ 返回/搜索/刷新 + 官方应用集下拉(全部/三方/系统/白名单/已冻结/快捷代理,默认三方) + 分段「运行中 - N / 缓存中 - N / 未在运行 - N」+ 每行「N个进程·已运行 X / XXX MB / CPU X%」+ 右下 Boost(一键清理) | ✅（2026-12-12 复刻官方 ProcessManage 并真机验证；全部 filter 显示系统应用「运行中 - 50」；Boost 写日志「进程管理 Boost 清理后台」；行点击→应用运行状态详情页(进程 -N: 每进程 名/id/内存/运行中 + 服务 -M: 服务名列表 + 停止确认，实测 HMS Core 进程-5/服务-5，对齐官方 RunningAppStateDetails)；顶部搜索为放大镜图标→点开为**顶栏内搜索框(自动聚焦+✕清空关键词+Back退搜索)**，2026-12-13 真机 Redmi Note 12 Turbo/23049RAD8C/`bd6e7d6b`/Android13 验证：点图标顶栏聚焦弹键盘、输入过滤、✕清空、Back退搜索；行文案「N个进程和M个服务」(服务数按 dumpsys activity services 统计，实测 5个进程和5个服务)；**2026-12-23 筛选改官方应用集下拉+补齐 系统/白名单/已冻结/快捷代理 桶（`c300c98`/`c8ecc7b`，CI `51230210637`/`51234470483`，Redmi `bd6e7d6b` 真机逐桶：三方7/缓存2、全部28、系统21、白名单1=frp、已冻结0/0/0、快捷代理说明+0/0/0）**） |

## 五、设置与子入口（汉堡 = 设置）
| 项 | 期望 | 结果 |
|---|---|---|
| 汉堡 ☰ | 直接打开「设置」页 | ✅ |
| 功能入口 | 全部应用 / 自动化 / 运行记录（点击跳转） | ✅（三者跳转均验证通过） |
| 使用指导 | 弹窗：标题「使用指导」+ 引导文案 + `知道了` | ✅ |
| 通用 | 执行后端/功能开关/尽力省电(真开关)/应用稳定性维护/全局白名单/恢复工具/反馈 | ✅（2026-12-12：功能开关子页逐功能开关(2026-12-13 逐屏对照官方补「克隆双开」→24 项；官方另有「功能开关」自指项按不做假开关省略，其余顺序一致：…经典双开|克隆双开|打开其他应用…)，关闭后首页入口 toast「已在功能开关关闭」且不执行=真闸门，已验证；disabled_features 持久化，测试后已还原；恢复工具子页=官方样式「恢复应用组件设置」动作+手动恢复说明，点动作确认后「恢复」→页面显示「已恢复 N 项」(实测 2)；全局白名单=真开关(官方危险说明文案，控制对系统/电话/媒体等核心应用的停用/冻结保护，默认开；已验证 off→false / on→true 持久化，已还原默认；应用稳定性维护说明对齐官方措辞(仍禁用标注需 Xposed)） |
| 策略 | 启用自动配置(真开关)/显示通知(真开关)/模板设置(选默认模板)/配置模板(查看切换)；位于页面下方需滚动 | ✅（2026-12-13：模板系统最小可用——5 预设(无限制/后台白名单/后台限制/强力限制/冻结)，选后台白名单+启用自动配置后装 dev.izumi.appopsnext→allow_pkgs 含该包+RUN_IN_BACKGROUND=allow+日志「自动配置模板：…←允许后台」，测后卸包+复原 auto_config=false/template 空；PACKAGE_ADDED 经常驻服务运行时接收，manifest 隐式广播在 O+ 收不到） |
| 更新/数据/关于 | 自动更新/导入导出(JSON 含 白名单+任务清理+后台启动+设置+场景+应用集)/版本信息 | ✅（2026-12-12：补「关于」分节=应用信息(版本/包名/构建)+开放源代码许可(弹窗:Apache-2.0 等)+GitHub 仓库，官方样式；2026-12-13 逐屏对照官方补「群组」行(应用信息/群组/许可 顺序对齐，跳 GitHub Discussions)，控件树核对「群组」出现；2026-12-13 新增「从官方备份导入(ZIP)」：选官方「数据→备份」导出的 zip(明文XML)→解析并导入 后台限制842/任务清理1065/自启拦截1061/唤醒锁4/权限提醒644 生效(UI「导入结果」可见)；另同步 thanos.xml 策略/开关(auto_config=true/keep_fg/全局白名单/划卡/锁屏延时3分/唤醒锁总开关=false→禁用) 与 pkg_sets_2 应用集(TG1|自定义白名单|11)，已核 prefs；另补「开发者」分节=导出日志(SAF)/显示当前活动(弹窗实取 topResumedActivity)/流量详情(跳系统数据使用)/新版权限管理·Test New home screen(诚实禁用)，控件树验证） |
| 数据备份/恢复（官方 ZIP） | 导出官方格式备份；恢复官方/本工程备份；恢复默认 | ✅（2026-12-25 `1ffeadd` / `v2026.12.25-3672611`，Redmi `bd6e7d6b` 真机 UI）：此前走 `IBackupAgent.Default()` 空桩（弹成功但不落盘）→ 现「备份」调 `Backup.exportOfficialZip()`（8 名单 XML + `thanos.xml` 12 项开关，实测导出 9157B）；「恢复」ZIP 走 `OfficialImport.importFile`（兼容旧 JSON），选该机官方备份 `Thanox-Backup-20261217191542.zip`(1.5MB) → Snackbar「恢复成功…后台限制 823；任务清理 1041；自启拦截 1055；唤醒锁 4；权限提醒 642；通知亮屏 0；冻结 0；应用锁 0；设置同步」，`/data/system/thanox_x` 文件写入生效；「恢复默认」接 `Recovery.restoreAll()`。`rules/db/rule.db` 情景规则可执行子集已接入（最新 HEAD `7b7ded5`，CI `51923990354`，APK `2026.12.26(3673969)`）：完整样本摘要「规则变量 11；规则 导入 9 / 跳过 15（8 if/循环方言未实现；7 未支持 API/高风险动作）」；另有常驻/后台保护 17、启动规则 DENY 2 / 跳过 6（ALLOW 语义未实现）、跨应用启动 0 / 跳过 374（默认 ALLOW）。prefs 与规则 UI 均核对；未支持方言/API 按原因跳过。剩余兼容边界：config_templates/launch_other_app/sensor_off/smart_stand_by/enable_on_launch/block_uninstall|clear_data/disabled_components/op_settings/priv_* 不导入。测试后已恢复规则/名单基线，保住 frp 白名单 |

## 六、其它页面
| 页面 | 期望 | 结果 |
|---|---|---|
| 自动化 | 后台守护服务/锁屏延时清理(白名单文案)/划卡即停(范围:仅任务清理名单/全部应用,白名单豁免)/立即清理后台 | ✅（2026-12-13：划卡即停加「范围」选择=仅任务清理名单(默认)/全部应用(后台运行白名单+后台保护豁免)，全局模式连续 2 轮缺席才强停防误杀；**真机回归 2026-12-13（Redmi Note 12 Turbo/23049RAD8C/`bd6e7d6b`/Android13）通过**：全局划掉 `com.imgink.uploader`→日志「划卡清理(全局)：com.imgink.uploader」、白名单 `com.tomcat927.lightcopy` 划掉→无日志(豁免)、名单模式划掉 `com.mfcloudcalculate.networkdisk`→「划卡清理：com.mfcloudcalculate.networkdisk」、后台保护名单内 `com.imgink.uploader` 划掉→无新增清理日志(保护豁免)，测后已复原；2026-12-12：新增「后台运行策略」卡——不清理前台/有通知/最近任务，开关持久化且真实作用于 `Rules.cleanBackground`；「显示通知」已实现=清理 N>0 时发系统通知，`dumpsys notification` 验证 id=9901「已清理 5 个后台应用」；「不清理音频」已实现=isMusicActive + `dumpsys media_session` packages 取在播应用并保留，开关持久化验证）；**划卡即时通道 2026-12-29（一加 PJX110/Android16）**：system_server 在 `onRecentTaskRemoved` 定向广播 `thanox.a.task.removed`→app ~800ms 复核后强停并记「划卡清理(即时)」；真机以 ATMS 移除 `com.zhisheng.weather` root task（同一回调）logcat `Sending non-protected broadcast thanox.a.task.removed from system`+`Force stopping com.zhisheng.weather`，stats 单条无 5s 兜底重复，约 1.1s。 |
| 运行记录 | 标题 + `刷新`/`清空` + 日志条目 | ✅（2026-12-12：顶栏加「导出」→SAF 系统文件选择器写运行日志，对齐官方「开发者→导出日志」；控件树验证打开 documentsui PickActivity） |
| 情景模式 | 总开关卡 + 场景卡(名称/👤Thanox/#v1/描述/开关/移除) + ＋新建；新建后入 profiles_json | ✅（建「场景1」灭屏→清理后台，已核持久化；2026-12-12 顶栏新建改为官方样式「＋ 新建」，控件树+截图验证；另加「更多 ⋮」菜单=全部启用/全部停用，控件树验证；新建支持「前台App」触发(前台包名输入框+写入 foregroundPkg，已验证：profiles_json trigger=foreground,foregroundPkg=com.tencent.mm，测试场景已删)；卡片版本号显示 `v1`(对齐官方，控件树验证)；2026-12-13 触发丰富化：新增 亮屏/断电/耳机插入/耳机拔出/解锁 触发(连同灭屏/充电/蓝牙连断/前台App)，接 SCREEN_ON/POWER_DISCONNECTED/HEADSET_PLUG/USER_PRESENT 广播；真机验证「亮屏→清理后台」：灭屏再亮屏→运行记录「场景[场景1] 清理后台 8 个」生效，测试场景已删 profiles_json=[]；2026-12-13 新增**最小条件求值**：新建可选附加条件(充电中/未充电/亮屏/灭屏，Profile.condition+conditionMet 用 Battery/Power 判定)，满足才执行；真机验证：灭屏时「条件=充电中」场景执行、「条件=未充电」跳过(设备充电中)，已删；注：官方情景为脚本化规则(JSON condition DSL)，本版为固定事件枚举+简单条件） |

## 旧结论（v0.12.0）
- 本轮全流程回归：**全部页面可正常进入，关键控件齐全**；仅 2 处为「需滚动可见」的说明性提示，非缺失。
- 2026-12-12 真机复跑（`bd6e7d6b`，versionName `0.12.0`/versionCode `12`）：全部 6 板块通过；一键加速→运行日志「清理后台 7 个」、情景模式新建「场景1」→`profiles_json` 持久化后再删回 `[]`，均有取证。
- 回归中修复的缺口：`最近打开` 页原缺 `▽三方/≡默认` 筛选，已补齐（commit `67edf46`）。
- 依赖 Xposed 的能力中，**隐匿/受监视/通知亮屏为真开关**（写 `/data/system/thanox` 名单，本项目 Xposed 模块消费）；应用锁/卡片模糊/应用稳定性维护/模板等无法等价实现的，仍以禁用态 / 「本版不支持」说明页 + 明确标注呈现，不做假开关。
- 卡片模糊 =「本版不支持」说明页；微信代收 =「微信代收（降级）」通知监听页（均符合“无需复刻/不做假开关”约定，属额外入口）。
