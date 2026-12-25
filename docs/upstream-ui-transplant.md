# 移植官方 Thanox UI/壳（copy 官方 app）可行性评估与方案

> 状态：**P0 移植进行中（2026-12-23）**。⚠️ 下方「第 1 节结论」中「UI 零私有 import、可独立编译」已被实作证伪，见 **第 8 节「P0 实作进展与结论修正」**（官方 UI 依赖私有 `module_sub` 的 `support` 客户端框架层，需在工程内重建）。真正要写的是「support 客户端框架 + 适配层」。
> 依据：`C:\data\vscode\android\Thanox-upstream`（Tornaco/Thanox，tag v8.4，commit `51e9419`）。

## 1. 结论（修正早期判断）

- **能 copy**：LICENSE 为 **Apache-2.0**，允许复制/修改/再分发；保留版权与许可声明、标注修改文件、换名避开 Tornaco 商标即可。
- **UI 能编译**：官方 UI 所在的 `app` 模块**没有任何对私有模块（services/db/shizuku/patchx/module_sub/module_feature_launcher）的 import**；它依赖的 `module.compose.common.*` 是**公开的 `:modules:module_common`**；`base` 是**纯 JVM、自包含（零 project 依赖）客户端 SDK**；AIDL（49 个）、`buildSrc`、`android_sdk/*.jar` 全在公开仓。
- **缺的只有「服务端引擎」**：私有的是 `:android_framework:services`（及 db/patchx/shizuku 等），即真正在 system_server 里执行 kill/AppOps/冻结/hook 的实现。但官方预留了注入点，可用我们已有的 `XposedServer` 引擎替代。

> 早期「不可行」的误判点：把「缺私有 services」直接等同于「UI 搬不动」。实际上 UI 侧不直接引用私有包，私有模块只是通过 `implementation(project())` 参与**打包注入**；去掉这些行、换成本地 `IThanos` 实现即可编译 UI。

## 2. 关键证据

| 项 | 结论 | 证据 |
|---|---|---|
| 许可 | Apache-2.0 | `LICENSE` |
| 公开/私有分界 | 私有模块 remap 到 `internal/Thanox-Internal`（私有子模块，clone 不到） | `android/settings.gradle.kts` L69-103 |
| UI 是否直依私有 | **否**（`.services/.db/.shizuku/.module.sub` import 全 0 命中） | grep `app/src` |
| UI 依赖的 compose 组件 | 公开 `:modules:module_common` | `modules/module_common/.../compose/common/*.kt` |
| module_common 依赖 | 只依赖公开 `base/res` + 公开 third_party | `modules/module_common/build.gradle.kts` L85-91 |
| base 是否自包含 | 是（`kotlin.jvm` 纯 JVM，零 project 依赖，`compileOnly` android_sdk jar） | `android_framework/base/build.gradle.kts` |
| AIDL 是否公开 | 是（49 个，全在 `base/src/main/java/**/*.aidl`） | glob |
| buildSrc / android_sdk | 公开 | `android/buildSrc/**`、`android/android_sdk/*.jar` |
| **后端注入点** | **有**：`ThanosManagerNative.setLocalService(IThanos)` 可注入进程内实现，绕过系统服务 binder 发现 | `ThanosManagerNative.java` L26-44 |
| **未实现兜底** | 有：`ThanosManager` 自带 `IThanos.Default()`，未实现 manager 返回 no-op | `ThanosManager.java` L64+ |

**接口规模**：AIDL 49 文件 / 方法声明粗计 ~541；`IThanos` 35 个方法，返回约 24 个子管理器（pkg/activity/appops/privacy/profile/power/wakelock…）。→ 全量实现很大，但可用 `.Default()` 兜底，**按页面增量实现**。

## 3. 架构：官方 UI + 我们的引擎

```
进程内(我们的 App)                                      system_server
┌───────────────────────────────┐                    ┌──────────────────────┐
│ 官方 app UI (copy)             │   Xposed.request   │  我们的 XposedServer   │
│   ↓ ThanosManager.from(ctx)    │  ───────────────▶  │  (op: proc/forcestop/ │
│ base.ThanosManagerNative       │  (自定义 binder    │   appops/suspend/     │
│   .setLocalService(适配层) ────┼──  0x54484E58)     │   files/...)          │
│ 适配层 OurIThanos : IThanos.Stub│                    └──────────────────────┘
│   ├ IPkgManager   → 转发我们的 ops                    (已有，真机验证过)
│   ├ IActivityManager → ...
│   └ 未实现的 → IThanos.Default() no-op
└───────────────────────────────┘
```

- **不改官方 UI 源码**（除必要包名/入口配置），只在 `Application.onCreate` 调 `ThanosManagerNative.setLocalService(OurIThanos())`。
- `OurIThanos` 的每个子 manager 适配器把官方 AIDL 方法翻译到我们已有的 `Xposed.request(op, arg)` 或直接 ops。
- 未实现的页面方法返回 `.Default()` no-op，UI 照常渲染（多数页面 null-check / 响应式）。

## 4. 工程落地方式（两种，建议 A）

- **A（推荐，隔离）**：新建独立工程 = fork 公开仓 `android/`（多模块 + buildSrc + AIDL + android_sdk），`settings.gradle.kts` 去掉 `internalProjects` 的私有 include、`app/module_common` 去掉 `implementation(project(":私有"))`，新增 `thanox-adapter` 模块实现 `OurIThanos`。先只做官方 UI，后端接适配层。**好处**：官方构建体系、UI 完整搬入、不污染现有单模块 app；**代价**：需重建我们的签名/版本/CI 流水线（可照搬现有 Secrets 与 release.yml）。
- **B（并入现仓）**：在现有单模块 app 里新增 `:thanox-base`/`:thanox-common`/`:thanox-res` 子模块 + 适配层，UI 逐步替换。**好处**：复用现有 CI/签名/引擎；**代价**：把纯 JVM 的 base、buildSrc 体系塞进现工程，模块化改造工作量高、易打乱现有可用构建。

> 建议走 **A**：把「官方 UI」当作独立可编译工程做起来，稳定后再决定是否合并发布；这样主仓 `main`（当前可用、已发布）零风险。

## 5. 分阶段计划

- **P0 骨架可编译**：fork `android/`，剥离私有依赖，补齐 `base+res+module_common+公开third_party+android_sdk+buildSrc`，让 `:app` 能 `assembleRelease` 出一个「UI 能跑、但所有后端调用走 `.Default()` no-op」的壳。→ 里程碑：官方界面能启动、能翻页。
- **P1 单页打通（进程管理）**：实现适配层 `IPkgManager`/`IActivityManager` 的进程相关方法，转发到我们 `proc`/`forcestop` ops，让官方「进程管理」页显示真实进程并可强停（真机取证）。
- **P2 逐页接线**：按 `docs/thanox-feature-parity.md` 顺序，为每页实现对应 manager 方法，复用我们已验证的引擎 op。

## 6. 合规清单（必须做）

- 保留 `LICENSE` 与所有源文件头部版权声明；新仓根放 `NOTICE`。
- 每个修改过的文件标注「Modified by ... on date」。
- 发布包**换名/换图标**（不得用 Tornaco/Thanox 名称、图标、`github.tornaco.android.thanos` 作为对外应用名/applicationId 直觉误导）；建议 applicationId 用我们现有 `com.tomcat927.thanox.pro`。
- 私有 `Thanox-Internal` 内容（services/db/patchx/shizuku）**不拷**（全版权保留），只拷公开部分。

## 7. 风险 / 待确认

- `Configs.thanoxAppId` 等 buildSrc 生成的常量会被官方 UI 用作 `BuildProp.THANOS_APP_PKG_NAME`（自身过滤、快捷代理 stub 前缀判断）；改为我们的包名后需核对相关行为（如进程列表自身过滤、应用集判断）。
- base 依赖 lombok/guava/rxjava/gson/xlog + 自定义 AIDL task，需保证 AGP/Gradle/Kotlin 版本与官方一致（照搬官方 `gradle/libs.versions.toml`、wrapper）。
- `.Default()` 兜底是否覆盖 UI 对返回值非空/非空的强依赖，需 P1 逐页验证。

## 8. P0 实作进展与结论修正（2026-12-23，分支 `port/p0`）

### 8.1 结论修正（重要）
早期「官方 UI 对私有模块零 import、可独立编译」**不成立**：只查了 `services/db/shizuku/patchx/module_sub` 的直接 import，漏看了 UI 通过 `import github.tornaco.android.thanos.support.*` 依赖的**私有 `support` 客户端框架层**（位于私有 `:modules:module_sub`，公开仓不含）。`:app` build.gradle 正是 `implementation(project(":modules:module_sub"))`。

`support` 层缺失的具体 API（`app` 中 `import ...support.*` 共 21 个符号 + `tornaco.apps.thanox.*` 3 个）：
- `Context.withThanos { /* this: ThanoxAppContext */ }`（几乎所有 UI 文件使用；接收者 `ThanoxAppContext` 提供 `activityManager/pkgManager/audioManager/powerManager/activityStackSupervisor/backupAgent` 等）
- `ThanoxAppContext`（`ContextWrapper` 子类；Activity 用它 `override getApplicationContext()`）
- `hasFeature/fingerPrint/hasFrameworkInitializeError/patchingSource`（feature 相关）
- Compose 组件 `FeatureGrid` / `FeatureAccessDialog` / `Modifier.clickableWithRippleBorderless`
- `AppFeatureManager`（订阅）、`initThanos`、`support.main.*`（顶部统计模型）、`support.subscribe.*`（LVL 订阅）、`tornaco.apps.thanox.*`（MainGraph/ThanosShizuku）

### 8.2 处置（用户确认「重建 support 客户端框架」）
在工程内新建 `github.tornaco.android.thanos.support` 包，桥接到公开的 `ThanosManager`（`android_framework:base`，其 getter 返回 wrapper 类型 `ActivityManager/PackageManager/...`，方法名与 UI 调用点全部吻合）：
- `ThanoxAppContext(context: Context) : ContextWrapper(context.applicationContext)`：暴露 11 个 wrapper 管理器 getter + `hasFeature/fingerPrint/hasFrameworkInitializeError/patchingSource`，全部委托 `ThanosManager`。
- `ContextExt.kt`：**P0.5 修正后的最终契约**——`inline fun <T> Context.withThanos(block: ThanosManager.() -> T): T?`（接收者是 **ThanosManager**；`inline` 使块内可调用挂起函数 `withContext/delay/suspend fun`；仅 `isServiceInstalled` 时执行，否则 null）；另加 Java 友好顶层重载 `fun withThanos(context: Context, block: Consumer<ThanosManager>)`（Java `ContextExtKt.withThanos(ctx, thanos -> {...})`；参数类型 Function1 vs Consumer 不复用，JVM 签名不冲突）。**踩坑**：初版误将接收者写成 `ThanoxAppContext` 且非 inline，导致 8 处编译错误——`isChecked: ThanosManager.(Pkg)->X` 扩展函数参数、`trafficStats.update(uid, this)`（签名 `(Int, ThanosManager)`）、块内挂起调用均要求 receiver=ThanosManager 且 inline。接收者类型由全部调用点反推确定（`ThanoxAppContext` 仅用于 Activity 覆盖 `getApplicationContext()` 返回，非 withThanos 接收者）。
- `FeatureComponents.kt`：`FeatureGrid` = `LazyVerticalGrid` 封装（`content: LazyGridScope.() -> Unit`，配合调用点 `heightIn(max=1000.dp)` 规避嵌套滚动）；`FeatureAccessDialog` = 空实现（个人版全解锁）；`clickableWithRippleBorderless` = `Modifier.combinedClickable` + `LocalIndication`。
- `AppFeatureManager`：个人版 `withSubscriptionStatus(ctx){cb(true)}`；签名用 `(Boolean) -> Unit`（可接收 Kotlin 侧 `Boolean?`/`Boolean` lambda 与 Java 侧 `return null` lambda，经函数型参数逆变）。`initThanos(block) = block()`（`this` 仍指 `ThanosApp`，与 `ThanosApp.kt` 用法一致）。
- `support.main.NavHeaderModels`（`StatusHeaderInfo/CpuUsage/MemUsage/MemType/defaultStatusHeaderInfo/NavHeaderContent` 占位）、`support.subscribe.LVL`（`LVLStateHolder` 恒 `isSubscribed=true`、`LVLStateEffects/ThanosApp` no-op、`LVLCheckActivity/SubscribeActivity` stub）、`tornaco.apps.thanox.Shizuku`（`MainGraph` 空、`ThanosShizuku` no-op、`ThanosShizukuMainActivity`）为占位。

### 8.3 独立小问题
- `SuSupportService` 上游用 `com.topjohnwu.superuser.fallback.Shell`（来自其**私有 libsu fork**；公开 `libsu 6.0.0` 的 core 只有 `superuser/internal`，无 `fallback`）。已改为纯 libsu 6.0.0 `Shell.cmd()`，自定义 su 命令告警后回退。

### 8.4 里程碑状态
- P0.1 `:android_framework:base`（纯 JVM）✅ CI `51268470059` 绿
- P0.2 `:modules:module_common`（compose+hilt+kapt+databinding+aidl）✅ CI `51269290865` 绿
- P0.3 放开 `:app`，删除 7 行私有 project 依赖 → 暴露 support 缺失（CI `51271237221` 失败，定位根因）
- P0.4 重建 support 客户端框架（`96cb5cf`）
- **P0.5 修正 withThanos 契约（接收者 ThanosManager + inline，`341be21`）→ CI `51276747972` 全绿：`:app:assembleRowRelease` 首次完整编译通过，官方 UI 壳 APK 产出（workflow `port-base-build`，artifact `thanox-port-p0-apk`）。🎉 P0「可编译壳」达成。**
  - **真机验证（2026-12-23，CI `51279990672`）**：设备 SM-F900F（序列号 `9663c229-9e24-051d-a255-f2f1784c7f5c`，Android 13，adb `127.0.0.1:15561`，全新安装）。APK 29.9MB、applicationId `github.tornaco.android.thanos.pro`、versionCode 3418879。`install -r` 成功；`am start`→`NavActivity` 冷启动跳 `OnBoardingActivity`（+591ms，无 FATAL）→ 逐屏「保持更新」→「使用指导」→`ChooserActivity`「你想用哪种激活方式使用 Thanox？」。**壳可装、可起、可真实翻页**（超出仅编译验证）。
  - 说明：本阶段仅验证「官方 UI 在纯公开源码 + 重建 support 框架下可编译打包并可运行」；运行时后端仍未注入 `IThanos`（`ThanosManager.from` 走默认 fallback，`isServiceInstalled=false`），激活选择后无真实数据。P1 才把 `proc/forcestop` 等 ops 接到我们 `XposedServer` 并逐页真机取证。P1 适配层设计：`ThanosManagerNative.setLocalService(IThanos)` 须在首次 `ThanosManager.from` 前注入；各子管理器 `extend IActivityManager.Default()/IPkgManager.Default()…` 只覆写当前页所需方法（AIDL 已生成 `Default`），转发到 `XposedServer` op 协议，按页增量。

### 8.5 P1：注入本地 `IThanos` 适配层 → 官方「进程管理」页真机渲染真实数据（2026-12-23，分支 `port/p0`）

**目标**：让官方 UI 经 `ThanosManager.from()` 拿到一个真实后端，进程管理单页先出真数据；不迁移引擎、不改 `applicationId`、不重启。

**注入原理**：`ThanosManager.isServiceInstalled()` 的判据是「service != sDefaultFallbackService && service.asBinder()!=null && asBinder().isBinderAlive() && whoAreYou() 含 "Thanox"」。故本地适配层只需 `IThanos.Default` 子类 + `asBinder()` 返回一个**活** `Binder`、`whoAreYou()` 含 "Thanox"，即可被视作已安装服务；在 `ThanosApp.onCreate` 于首次 `ThanosManager.from()` 之前 `ThanosManagerNative.setLocalService(...)`。

**数据通道**：复用根模块 `XposedServer` 在 `AMS.onTransact` 上拦截的 `MAGIC_INT(0x54484E58)` binder 事务（`serve()` 解析 payload → `runOp` → reply 写 `"$seq\n"+body`）。该通道**不校验调用方包名**，故 port 壳可直接复用（`XposedClient.request(op,arg)`）。`proc` op 返回 `P|pid|uid|elapsedSec|oomAdj|pssKb|utime|stime|pkg|processName` 与 `S|uid|pid|pkg|process|class|foreground|started|elapsedSec`；`pkgmap(third/all)` 返回包名列表。

**落地文件（新增，仅本任务路径）**：
- `app/.../p1/XposedClient.kt`：MAGIC_INT transact 客户端。
- `app/.../p1/P1IThanosBridge.kt`：`IThanos.Default` 子类 + `OurActivityManager/OurPkgManager/OurAudioManager/OurNetworkManager`（均 `extends Xxx.Default`），覆写进程页所需方法；`proc` 快照 TTL≈800ms、`pkgmap` 缓存 TTL≈15s；`AppInfo` 由 app 端 PackageManager 补齐。
- `ThanosApp.kt`：`onCreate` 在 `initThanos{}` 前 `P1IThanosBridge.install(this)`。

**编译坑**：首轮 `P1IThanosBridge.kt` 4 处 `UserHandle.getUserId/myUserId` 在该 classpath 的 `UserHandle` 上 Unresolved → 改 `uid/100000` 与常量 `CURRENT_USER_ID=0`。`b9d117c` 后 CI `51288420550` 全绿。

**真机证据（Redmi Note 12 Turbo / `bd6e7d6b` / Android13 / adb `127.0.0.1:15569`，LSPosed 活跃、双包在位）**：
- `install -r -d` 覆盖旧 `8.4-row`；`ProcessManageActivityV2` 到前台，无 FATAL。
- 截图：`▽三方`、「运行中 - 7」，7 个真实第三方应用（Thanox 294MB/1进程、HMS Core 5进程/205MB、全局复制、讯飞输入法 2进程、Clash Meta 2进程、frp、AutoJs6），各带内存/CPU%/运行时长。
- 数据为真：`com.tomcat927.thanox.pro` meminfo PSS 288MB≈页面该行 294MB；`elapsed` 走 `uptimeMillis`（排除深睡，设备 `/proc/uptime` 21h46m 含约 8h 深睡 → 进程运行 ~13h20m 正确）；`ps` 计数一致。
- **来源铁证**：模块日志显示 `XposedServer.proc()`/`runOp(op=proc)` 由 `installBinder$cb$1.beforeHookedMethod`（我们的 MAGIC_INT 钩子）调用并返回 `P|` 行；`runningServices` 的 `NoSuchMethodError` 被内部 catch（`proc` 仍成功、服务计数 0，无需修引擎）。跨 uid PSS（HMS 205MB）port 应用无 root/A13 读不到 `smaps_rollup`，只能经根模块取得。

**边界**：`forcestop` 已按同 op 通道接线（`OurActivityManager.forceStopPackage`→`XposedClient.request("forcestop",name)`），本轮未做破坏性强停实测，逐页验证时再取。**P1 进程渲染目标达成**，下一步按页增量接 P2。

### 8.6 P2-a/b/c：首页 dashboard 状态头接真实数据 + 修复启动崩溃与自动连开进程页（2026-12-23，分支 `port/p0`）

**P2-a（`dd40bf1`，CI `51292940251` 绿）**：页面 `NavViewModel2.getStatusHeaderInfo()` 需要 `getRunningAppsCount/getMemoryInfo/getSwapInfo/getTotalCpuPercent`，在 `OurActivityManager` 补齐——内存/交换读 app 侧 `/proc/meminfo`、CPU 用 `/proc/stat` 120ms 采样算占比、运行应用数用 `ActivityManager`；`appInfoOf` 的 `flags` 修正为 Thanox 语义 `FLAGS_USER/FLAGS_SYSTEM`；新增 `P1IThanosBridge.context()`。

**P2-b（`c2a86bb`，CI `51295832483` 绿）**：真机启动即崩，根因 `SettingsViewModel` 因 `powerManager` 返回 null 触发 NPE → `OurIThanos` 补齐全部 17 个子管理器 getter（service/pref/activityStackSupervisor/privacy/appOps/push/notification/profile/backup/window/power/input/pluginLogger/infiniteZ/usageStats/pushDelegate/ops），统一返回缓存的 `Default()` 实例；装 `c2a86bb` 后 `logcat -b crash` 为空。

**P2-c（`ce7c31a`，CI `51299397734` 绿）**：**根因**——P0 占位 `github.tornaco.android.thanos.support.main.NavHeaderContent` 在**组合期直接**调用 `content()`，而 `content` 即 `onHeaderClick()`→`PrebuiltFeatureLauncher.launch(ID_PROCESS_MANAGER)`→`ProcessManageActivityV2`，故首页每次重组都拉起一次进程页（一次冷启动 200ms 内连发 4 次 `START .../ProcessManageActivityV2 from uid 10596`，栈底 NavActivity 上堆 4 个进程页）。**修复**：重写为 Material3 真实状态头卡片（运行应用数/内存 used+进度条/交换/CPU），参数由 `content:@Composable()->Unit` 改为 `onClick:()->Unit`，仅 `Modifier.clickable` 点击触发；两处调用点 `AllNewNavScreen`/`NavScreen` 均为尾随 lambda 无需改。

**真机证据（Redmi `bd6e7d6b` / A13 / `127.0.0.1:15569`，装 `ce7c31a`）**：
- 冷启动 `NavActivity` 后 `topResumedActivity` 直接是 NavActivity，本包栈**仅 NavActivity、无进程页**。
- 走完 onboarding（保留数据/隐私协议/风险提示）后首页 dashboard 渲染真实数据：`39 个应用运行中` / 内存 `4.17~4.19 GB / 11.72 GB` / 交换 `0.96 GB / 4.29 GB` / `CPU 1%`，功能网格齐全、标题「Thanox Pro」，`logcat -b crash` 空。
- 交叉核对：`/proc/*/cmdline` distinct 包名≈48，与 ActivityManager 口径 39 个一致（差异为系统壳进程），数据为真非占位。
- 点击 header 卡片 → 正确打开 `ProcessManageActivityV2`（`运行中 - 6` 真实进程），证明 `onClick` 接线生效且不再自动触发。

**P2-d（后续已完成，`5e4de9c`/CI `51307655390`）— AioAppList 真实列表接线**：`AioAppListActivity`（查看全部应用/后台运行/后台启动/任务清理/智能冻结/应用集等共用）此前列表仅 `Dummy`/`All Features` 占位，根因是其 loader 调 `pkgManager.getInstalledPkgsByPackageSetId` 与 `am.getLastRecentUsedPackages/isPackageRunning/isPackageIdle`，而桥接层未覆写→走 `Default` 空列表→回退 `AppInfo.dummy()`。修复：`OurPkgManager` 增 `getInstalledPkgsByPackageSetId`（复用 `getPackageSetById` 桶逻辑映射 `AppInfo`），`OurActivityManager` 增 `isPackageRunning`（proc 快照 `pkgList` 判定）、`isPackageIdle=false`、`getLastRecentUsedPackages`（引擎无 recent 读取 op，用运行进程按 `elapsed` 升序近似）。**真机证据**：「查看全部应用/后台运行/后台启动」均渲染真实三方应用列表 + 真实图标 + 开关（`pm list packages -3`=217 与列表口径一致），无 crash。**边界**：仅列表**读取**验证；各行开关**写回真实状态**（`setApplicationEnableState`/白名单写入）待逐项验证。附带结论：一批「点击无反应」实为屏幕 Asleep 令 `input tap` 失效，`KEYCODE_WAKEUP` 后全部正常，与代码无关。

**P2-e（`e42e42a`/CI `51311570671`）— 后台运行/后台启动 per-app 开关真实写回**：架构发现引擎 `HookEntry.readPkgs` 仅从 `/data/system/thanox_x/{bg_restrict,autostart_block,applock_block,exempt_pkgs}` 文件强制，而任务清理/冻结/白名单/保护名单在核心 app 的 SharedPreferences、由其自身服务执行（port 无法直接写）。故实现可真正生效的文件型写回：`OurActivityManager.setPkgBgRestrictEnabled/isPkgBgRestricted`（`bg_restrict`）、`setPkgStartBlockEnabled/isPkgStartBlocking`（`autostart_block`），经 `XposedClient` `fileappend/filewrite/fileread`，读侧 3s 缓存。真机证据：切「核心破解」→ `bg_restrict` 842→843 增 `com.coderstory.toolkit`（`pm` 确认有效包），切回 → `coderstory`=0、`com.tencent.mm`=1、条目恢复 842，无数据丢失。**边界**：全局主开关与清理/冻结/白名单/保护等服务型名单未接（需引擎全局 op / 跨进程写）。

**P2-f（无代码改动）— `forcestop` 破坏性强停真实实测（收口 P1 遗留）**：走完整官方 UI 链路——进程管理页「三方」→ 无害目标 **全局复制（`com.camel.corp.universalcopy`）**→ `RunningAppStateDetailsActivity` 详情页「停止 全局复制」按钮（`RunningAppDetailViewModel.forceStop`→`OurActivityManager.forceStopPackage`→`XposedClient.request("forcestop",pkg)`→引擎 system_server）。证据：强停前 `pidof`=7753 → 点按钮 → 强停后 `pidof` 空；`logcat`：`ActivityManager: Force stopping com.camel.corp.universalcopy ... from pid 1830`（system_server 引擎）+ `Killing 7753:com.camel.corp.universalcopy` + `Thanox-Core: onPkgKilledInternal`；详情页自动关闭回列表。**`forcestop` 真实生效、非假动作**。

**P2-g（`81e3275`/CI `51318743038`）— 白名单接引擎真实文件 `exempt_pkgs`（读取/展示）**：引擎 `HookEntry.exemptSet` 从 `/data/system/thanox_x/exempt_pkgs` 读取（名单内免后台限制/清理/强停），核心 app `CleanupService` 从 `Prefs.allow()` 落盘。port 此前 `getWhiteListPkgs/isPkgInWhiteList` 未实现、白名单集为空 `simpleSet`。实现：`OurPkgManager` 经 `XposedClient("fileread","…/exempt_pkgs")` 读同一文件（2s 缓存）实现两方法，并用 `whitelistSet` 真实构建白名单应用集。真机证据：应用集页「白名单 包含1个应用」（=设备 `exempt_pkgs` 的 `com.activitymanager`），编辑页成员「Activity Manager」；全部792/三方217/系统575 等桶不变。**边界**：AIDL 仅暴露读取，白名单写入仍在核心 app `Prefs.allow()`，需核心 app/引擎 op。

**P2-h（`9d87c9c`/CI `51323919858`）— 关联启动（打开其他应用）页接引擎真实文件（`openapp_enabled` + `openapp_modes`）**：此前 `activityStackSupervisor = IActivityStackSupervisor.Default()`，该页全局开关与逐应用模式均为空操作。引擎 `HookEntry.OpenAppAskHook` 从 `/data/system/thanox_x/{openapp_enabled, openapp_modes}` 强制（`openapp_enabled` 存在才拦截；`openapp_modes` 每行 `caller|mode`，ALLOW=0/ASK=1/IGNORE=-1/ALLOW_LISTED=2 与 `LaunchOtherAppPkgSetting` 常量一致）。实现：新增 `OurActivityStackSupervisor` 并替换默认实例，`isLaunchOtherAppBlockerEnabled/set...` 映射 `openapp_enabled`（`filewrite "1"`/`filedel`），`get/setLaunchOtherAppSetting` 映射 `openapp_modes`（先读后写替换本应用行、保留其它，2s 缓存）。真机证据：主开关 on→`openapp_enabled`=1；「极光清理」允许→拒绝→`openapp_modes` 写 `fancyclean.security.battery.phonemaster|-1`；重进页往返一致，测试残留已清理。**边界**：端到端 app→app 拦截未在本轮证明（`am start` 走 `startActivityAndWait`，非被 hook 的 `startActivity`）；应用锁/组件替换/自定义规则/允许清单等其余方法仍走 `Default`。

**P2-i（`21a9ea1`/CI `51328799038`）— 受监视的应用（opRemind）逐应用开关接引擎真实文件 `watch_apps`**：「隐私提醒」页（`RemindOpsActivity`）右上「受监视的应用」→`AioAppListActivity(feature.id=11)`，逐应用开关走 `IAppOpsService.isPkgOpRemindEnable/setPkgOpRemindEnable`（此前 `appOpsService=Default()` 恒 false→无法监视）。引擎 `HookEntry.PermNotifyHook` 从 `/data/system/thanox_x/watch_apps`（每行包名）读取「受监视/提醒」名单（`perm_notify` 是记录集合、本适配不动）。实现：新增 `OurAppOpsService : IAppOpsService.Default()`，`setPkgOpRemindEnable` 读改写 `watch_apps`（enable 追加/disable 删除，去重+保留其它行）、`isPkgOpRemindEnable` 读文件判定（3s 缓存），经 `XposedClient` 跨包名操作（与引擎 `AppConfigScreen` 的 `setMembership("watch_apps",…)` 一致）。真机证据（走完整 UI：首页下滚→隐私提醒→受监视的应用）：基线 0 行、全 unchecked；点「极光清理」→ `watch_apps`=`fancyclean.security.battery.phonemaster`、该行 checked=true；再点取消→ 文件 0 行、checked=false。**边界**：重进页状态一致性未补测（测试机被用户占用），但双向写已证接线；`perm_notify` 及其它 AppOps 方法仍 `Default`。

**P2-j（=①）— 后台运行限制 / 后台启动「全局主开关」接引擎真实门控（`app` 引擎 `712c0cb`/CI `51344413719`、`port` `5e163cb`+`ed86db1`/CI `51345994804`，两条均绿；代码+CI 完成，未部署/未真机端到端验证）**：「后台运行/后台启动」AioAppList 页顶部全局开关走 `IActivityManager.isBgRestrictEnabled/set.../isStartBlockEnabled/set...`，此前 `OurActivityManager` 未覆写=假开关；引擎 `HookEntry.ProcStartObserver` 仅按名单文件强制、无全局门控。引擎侧：`ProcStartObserver` 加 `bgEnabled/autoEnabled`，`refresh()` 每 3s 由哨兵 `bg_restrict_off`/`autostart_block_off`（存在且内容 `1`=停用）计算，`install()` 两处强判加 `bgEnabled &&` / `autoEnabled &&`；**无哨兵=启用→向后兼容**。port 侧：`OurActivityManager` 覆写 4 方法，`set*(false)` 写哨兵 `1`、`set*(true)` 删哨兵，`is*=!globalOff(...)`（`fileread().orEmpty().trim()=="1"`）。首跑 port CI `51344334441` 因对可空 `String?` 直接 `.trim()` 编译失败，改 `.orEmpty()` 后 `ed86db1` 重跑 `51345994804` 绿，artifact `thanox-port-p0-apk`≈30MB；引擎 artifact `thanox-release-apk`=11.4MB。**边界**：未装新 port（CI 每次随机签名→须卸载重装），故 port 侧「全局开关 UI→set→写哨兵」端到端未补验；但**引擎门控已真机端到端验证**：装新引擎（`install -r`）+reboot（system_server pid 1774）后，用 `am start-foreground-service -n com.google.android.apps.photos/.backup.apiservice.PhotosBackupApiService`（photos 在 bg_restrict 内）三步对比——无哨兵→`blocked bg-restrict ... type=service setResult=true`＋进程 bad；`echo 1 > bg_restrict_off` 后→**无拦截**、`Start proc ...:photos ... for service` 进程真起；`rm` 后→恢复 blocked。哨兵门控真实、可逆、默认启用。引擎改动仅在 `port/p0`（dispatch 构建），未并入 `main`。

### 8.7 P2-k / Phase 1：服务型名单跨进程 prefs 桥（`PrefsProvider`）端到端 + 修复「引擎自拦截」（2026-12-23，分支 `port/p0`，`35a6529`→`51e7297`；引擎 CI `51360663149`/`51371620073` success、port CI `51360658554` 全绿；真机 Redmi Note 12 Turbo `23049RAD8C`/`bd6e7d6b`/A13，adb `127.0.0.1:15569`）

**背景**：任务清理/后台保护/智能冻结等**服务型名单**存在引擎 App 的 `SharedPreferences`（由 `CleanupService` 消费），port（不同包名）无法直接写。方案=引擎新增最小 `core/PrefsProvider`（exported，跑引擎进程，按调用方包名 `github.tornaco.android.thanos*` 校验），暴露 `getlist/setlist/addlist/dellist` + `get/set bool/str/int`；port `p1/EnginePrefs` 经 `contentResolver.call` 读写。`CleanupService` 一行未动（仍读 `Prefs`）。

**名单映射**：`resident ↔ protect`；`cleanUpOnTaskRemoval 总开关 ↔ swipe_kill_enabled`；`pkg cleanUpOnTaskRemoval ↔ taskClean（task_clean_pkgs）`；`freeze ↔ freeze`。

**真机端到端（三份名单全通过）**：port UI 勾选→`EnginePrefs.setMembership`→`PrefsProvider`→引擎 `Prefs`→`su cat thanox_prefs.xml` 核实，且重启 port 后读回一致——
- **任务清理**：全局开关开→`swipe_kill_enabled=true`；勾 123云盘→`task_clean_pkgs={com.mfcloudcalculate.networkdisk}`；取消→移除；force-stop+重启 port 重进页读回（读路径✓）。
- **后台保护（resident）**：勾 123云盘→`protect_pkgs={com.mfcloudcalculate.networkdisk}`，UI 行 checked✓。
- **智能冻结（freeze）**：`SFActivity`「+」→`AppPickerActivity` 选 123云盘→完成→`freeze_pkgs={com.mfcloudcalculate.networkdisk}`，返回 `SFActivity` 回显 123云盘（读回✓）。

**根因与修复：「引擎自拦截」**——port 调 Provider 冷启引擎进程时，引擎 `bg-restrict` hook 把 `com.tomcat927.thanox.pro` 判为「后台 content provider 启动」拦截（`blocked bg-restrict: com.tomcat927.thanox.pro type=content provider`、`Unable to launch app ... provider ... process is bad`），跨进程 prefs 桥整体失效。根因是 `/data/system/thanox_x/{bg_restrict,autostart_block}` 两测试遗留文件都含引擎自包。**数据层**：备份 `/data/local/tmp/*.bak` 后原地移除引擎自包（保 inode/label），Provider 立即可达。**代码层持久修复（`51e7297`）**：`HookEntry.kt` `ProcStartObserver` 加 `SELF_PKG="com.tomcat927.thanox.pro"`，`beforeHookedMethod` 内 `dataOf` 后 `if(pkg==SELF_PKG) return` 自豁免。**此改动为 app 侧 hook，需重装引擎 + reboot 才生效**（本轮端到端靠数据层移除自包已跑通，不阻验证）。

**测试清理**：测试写入的 123云盘三名单与 `swipe_kill_enabled` 已全部回滚（`freeze_pkgs/task_clean_pkgs/protect_pkgs` 全空、`swipe_kill_enabled=false`、`allow_pkgs` 原值保留），未污染日常机真实行为。

**边界**：引擎改动（`PrefsProvider` + 自豁免）仅 `port/p0`，**main 未含**；自豁免需重装+reboot 生效。
