# 单 APK 合并方案（引擎 + 官方 UI 壳 → 一个 App）

> 状态：**已实施并验证通过（Phase 4.1~4.4）**。实施分支 `feat/single-apk`（HEAD `a972e72`），方案定稿 2026-12-24。
> 目的：把当前「两个包」收敛成「一个包 = 官方 UI + 引擎后端」。D1=A（保留 `com.tomcat927.thanox.pro`）、D2=minSdk 26、D3=port 工具链、D4=scope 已补全并真机验证。
> 实施与证据详情见 `docs/progress-log.md` 2026-12-24 各条；当前状态指针见 `docs/NOW.md`。

---

## 0. 背景与目标

当前是两个 APK（方案 A「两 app 通道」）：

| | 引擎 | Port（官方 UI 壳） |
|---|---|---|
| applicationId | `com.tomcat927.thanox.pro` | `github.tornaco.android.thanos.pro`（row 味） |
| namespace | `com.tomcat927.thanox.pro` | `github.tornaco.android.thanos` |
| 角色 | **真** LSPosed 模块：`xposed_init`=真实 `HookEntry`、hook 跑 system_server、后台服务、prefs owner | fork 官方 `android/` 的整棵 UI（~70 Activity），经 `PrefsProvider` + `XposedServer` op **跨进程**访问引擎 |
| 签名 | 稳定 Release `[18fb828e]`（可覆盖升级） | CI 每次随机签名（测试须卸载重装→onboarding） |

目标：合并成**单个 APK**（同时是官方 UI + 真 LSPosed 模块），单签名、单包、去掉跨进程桥与「引擎自拦截」这类副作用。

用户决定（2026-12-24）：先出方案/风险清单评审，再开 `feat/single-apk` 分支实施（已按此执行完毕）。

---

## 0.5 实施结果（2026-12-24，feat/single-apk）

| Phase | 提交 | CI | 结果 |
|---|---|---|---|
| 4.1 工具链+空 `:engine` | `67f4e9c` | `51489128616` success | ✅ |
| 4.2 引擎 42 文件迁入 | 同上 | 同上 | ✅ |
| 4.3 manifest/资源/xposed 接入 | `7484df7` | `51491881273` success + 真机冒烟 | ✅ |
| 4.4 直连去 Provider + 身份迁移 | `959e1eb` | `51498517589` success + 真机验证 | ✅ |
| legacy 入口修复 | `406c865`+`c281527` | `51525541444` success | ✅ |
| `proc` op 修复 | `154795a` | `51532228122` success | ✅ |
| 隐匿页 NPE 修复 | `8aa63dc`+`a972e72` | `51538554424` success | ✅ |

- **覆盖升级验证通过**：合并包以 `com.tomcat927.thanox.pro` 覆盖现引擎（`install -r`，签名一致），LSPosed mid=8011 身份与 `/data/system/thanox_x` 名单零迁移。
- **LSPosed 1.9.2 走 legacy**（`assets/xposed_init` + 无 `META-INF/xposed/*`）：重启装载链完整（`Loading legacy module` → `hook loaded in android` → `XposedServer installed`）。
- **scope 四项全装载**（2026-12-24 整机重启后）：`system`/`com.android.providers.settings`（system_server 内）/`com.android.phone`/自身；telephony 隐私伪装实际拦截 GMS `getImeiForSlot`。
- **XposedClient 7 种 op 全部真机取证**：`proc/pkgmap/fileread/filewrite/fileappend/filedel/forcestop`（详见 progress-log「op 全量取证收口」条）。
- **待办**：按 `docs/regression-checklist.md` 跑单包全量回归；通过后评估 `release.yml` 切换到 port 合并包。

---

## 1. 关键事实（代码证据）

### 1.1 体量
- 引擎经 Phase 2 退休 UI 后**仅剩 42 个 kt**：`core/`(37) + `xposed/`(3) + `LockActivity.kt` + `ThanoxApplication.kt`；`res/` 仅 drawable / mipmap-anydpi-v26 / values / xml；`assets/` 仅 `xposed_init`。
- port `:app` 是**完整应用**：`app/src/main/AndroidManifest.xml` 声明 ~70 个官方 Activity、QS Tile、AppWidget、`libxposed` service provider、`FileProvider`、以及 `xposedmodule`/`xposedscope` meta；依赖极重（Hilt、Room、Retrofit、OkHttp、Glide、Lottie、Coil、Compose、libchecker 等），APK≈30MB。

### 1.2 两边 `xposed_init`
- 引擎：`app/src/main/assets/xposed_init` = `com.tomcat927.thanox.pro.xposed.HookEntry`（**真实存在、真正装载 hook**）。
- port：`port/app/src/main/assets/xposed_init` = `github.tornaco.android.thanos.services.xposed.XposedHookEntry`（**该类在私有 `services` 模块、本项目未包含 → 不存在的类，属官方遗留、当前并未接 hook**）。

→ 结论：port 目前**不是**可工作的模块，只是「UI + 官方 manifest 遗留声明」；真正的模块是引擎。合并后 `:app` 需把 `xposed_init` 指到引擎真实 `HookEntry`。

### 1.3 工具链/配置差异（**决定只能收敛到一套**）

| 项 | 引擎 | Port |
|---|---|---|
| Gradle | 仓库根无 wrapper（CI 用 setup-gradle） | `gradle-8.11.1` |
| AGP | 8.6.1 | 8.10.0 |
| Kotlin | 2.0.21 | 2.1.20 |
| Compose BOM | 2024.09.03 | 2025.05.01 |
| Java source/target | 17 | 21 |
| compileSdk / minSdk / targetSdk | 35 / 26 / 35 | 35 / 24 / 35 |
| 签名 | env 注入固定 keystore（`THANOX_KEYSTORE*`） | `buildSrc` 里的 `environment/keys/android.jks`（CI 随机） |
| versionCode | epoch 分钟自动 | git MNPBB + `legacyCodeBase` |
| xposed scope | `xposed_scope` = 仅自身 `com.tomcat927.thanox.pro` | `@array/scope` = `android`（system_server） |

### 1.4 资源/组件潜在冲突（合并时会撞名的已知点）
- `res/xml/file_provider_paths.xml`：两边同名（引擎 FileProvider=`${applicationId}.fileprovider`，port=`${applicationId}.provider`）。
- `mipmap/ic_launcher`（+port 的 `ic_launcher_round`）、`@string/app_name*`、`@style/...`、`xposed_scope`(引擎) 与 `scope`(port) 两个数组。
- 两个 `<application android:name>`（引擎 `ThanoxApplication` vs port `now.fortuitous.thanos.ThanosApp`）——只能留一个。

---

## 2. 推荐拓扑

**以 `port/` Gradle 工程为唯一构建根**（较新工具链、成熟多模块、完整官方 manifest），把引擎作为 Android 库模块 `:engine` 并入，`:app` 依赖它：

```
port/
  settings.gradle.kts        + include(":engine")
  app/                       ← 最终唯一 APK：官方 UI + (依赖 :engine)
    build.gradle.kts         + implementation(project(":engine"))
    src/main/AndroidManifest.xml  ← 合并引擎组件；xposed_init 指向引擎 HookEntry
  engine/                    ← 新增（Android library），装引擎 42 kt + 资源
    build.gradle.kts         (namespace 保留 com.tomcat927.thanox.pro)
    src/main/java/com/tomcat927/thanox/pro/{core,xposed}/... + LockActivity + ThanoxApplication(改 EngineInit)
    src/main/assets/xposed_init? (否：由 :app 提供最终 xposed_init)
```

- 最终只有 `:app` 出 APK；引擎独立 `app/`（仓库根）退出发布（保留为参考或删除，Phase 4 再定）。
- **为什么不用「以引擎为根、并入 port 模块」的反向拓扑**：port 的 `buildSrc`(Configs/Sdk/...)、`libs.versions.toml`、AGP 8.10/Kotlin 2.1、Java21、十几万行 UI 与几十个 third_party 模块，无法塞进引擎当前的单模块、AGP 8.6、Java17 工程；搬迁与调版本的成本远大于「把 42 个引擎文件作为库并入 port」。故反向拓扑**不推荐**。

---

## 3. 改造步骤（建议拆成 Phase 4.1 ~ 4.4，每步独立 CI）

### 4.1 工具链与空模块接入
1. 新增 `port/engine/build.gradle.kts`（`com.android.library`，用 port 的 `libs`/AGP/Kotlin）；`settings.gradle.kts` `include(":engine")`；`:app` 加 `implementation(project(":engine"))`。
2. 依赖对齐：`libsu`、`xposed-api-82.jar`（放到 port 期望路径或改为 `compileOnly(files(...))`）、coroutines、shizuku（引擎 `LockActivity`/`AppOps` 可能需要）、Compose（并入 port 的 compose）。**先只放空壳 `:engine` 跑通 CI**。

### 4.2 引擎代码迁入
1. 把 `com.tomcat927.thanox.pro.{core,xposed}`、`LockActivity.kt`、`ThanoxApplication.kt` 迁到 `port/engine/`，**保持原包名**（applicationId≠包名，可共存）。
2. `ThanoxApplication` 不能让两个 Application 并存 → 改造成 `object EngineInit { fun init(ctx){ Prefs.init(ctx); ... } }`，由 `ThanosApp.onCreate` 调用。
3. `:engine` 单独编译通过（CI）——此阶段最容易暴露 Kotlin2.1/Java21/xposed-api 兼容问题。

### 4.3 manifest / 资源 / xposed 接入
1. 引擎组件并入 `:app` manifest（或放 `:engine` 让其 manifest merge）：`CleanupService`、`CurrentActivityOverlayService`、`WeChatCollectorService`、`BootReceiver`、`LockActivity`、`FileProvider(.fileprovider)`、`xposed` meta（并入 port 已有的 xposed meta）。
2. `:app/src/main/assets/xposed_init` → `com.tomcat927.thanox.pro.xposed.HookEntry`（替换 port 里那条指向不存在类的）。
3. **xposed scope** 改成真正 hook 目标：`android`（system_server），并按需 `com.android.phone` / `com.android.settings`（引擎部分 hook 在这些进程）；弃用「仅自身」的旧 scope。
4. 资源冲突处理：`file_provider_paths.xml` 改名/复用其一；`ic_launcher`/`app_name`/`label` 择一（`tools:replace`）；`xposed_scope` 与 `scope` 合并为一个。
5. 出「可安装、能起 UI、能进 onboarding」的包（CI + 真机冒烟）。

### 4.4 进程内改造 + 身份迁移
1. **去掉跨进程桥**：`PrefsProvider` 不再需要（删或留空壳）；port `p1/EnginePrefs` 改为**直接调用引擎 `Prefs`**；`P1IThanosBridge` 里 prefs 读写/`ServiceControl.start|stop` 直接同进程调用。
2. **保留 `XposedClient`**：app↔system_server 的 Binder（`thanox_xposed`）仍必需，hook 操作照旧。
3. `SELF_PKG` 自豁免可保留（无害；跨进程桥消失后意义变小）。
4. 身份/迁移决策（见 §4）落地：applicationId、签名、versionCode/Name、更新检查统一。
5. 全量真机回归（见 §6）。

---

## 4. 关键决策点（需用户拍板）

**D1 — applicationId（最关键）**
- **方案 A `com.tomcat927.thanox.pro`（推荐·低风险）**：现网数据（`/data/data/com.tomcat927.thanox.pro` 的 prefs）、LSPosed 模块身份、`/data/system/thanox_x`（包名无关）全部保留；合并包就是**现引擎的 `install -r` 覆盖升级**，`SELF_PKG` 不变。代价：包名不是「官方」；个别官方代码若假定 `BuildConfig.APPLICATION_ID==github.tornaco.android.thanos.pro`（或按包名自检）需审计修正。
- **方案 B `github.tornaco.android.thanos.pro`（更"官方"）**：需**迁移 prefs**（否则丢名单/设置）、LSPosed 重新对新包启用、`SELF_PKG` 改、写迁移脚本；数据迁移有风险，回滚复杂。

**D2 — minSdk**：引擎需要 26（用了较新 API），port 是 24 → 统一 **26**（推荐，避免引擎 API 缺失）。

**D3 — 工具链**：统一收敛到 port 的 **AGP 8.10 / Kotlin 2.1.20 / Compose BOM 2025.05 / Java21**（推荐）；引擎 42 文件需适配 Kotlin 2.1/Java21 编译（预计少量改动）。

**D4 — xposed scope**：`android`(+`com.android.phone`/`com.android.settings`) 以真正 hook system_server（否则 hook 不生效）。

---

## 5. 风险清单（含缓解）

| # | 风险 | 缓解 |
|---|---|---|
| R1 | 工具链升级（Kotlin2.1/AGP8.10/Java21）导致引擎编译失败/xposed-api 兼容问题 | 先空 `:engine` 再迁代码，分步 CI；问题逐个修 |
| R2 | manifest/资源冲突（`file_provider_paths`、`ic_launcher`、`app_name`、两个 Application、QS/provider 重名） | `tools:replace`/改名/去重；逐项过 manifest merge 报告 |
| R3 | 依赖冲突（libsu/okhttp/guava/compose 双份、重复类、版本不一致） | 用 port catalog 统一版本，`exclude` 冲突；`./gradlew :app:dependencies` 核对 |
| R4 | 初始化顺序（`Prefs.init` 必须先于任何 Prefs 使用；`XposedClient` 需 system_server 服务就绪） | 保留 `ThanosApp` 既有初始化链，前置 `EngineInit.init` |
| R5 | 身份/数据迁移（若选 D1=B） | 备份 prefs + 迁移脚本 + 可回滚分支 |
| R6 | 首次合并体量大，P0~P2 + Phase1 + 引擎 hook 全回归面广 | 按 §6 清单逐项真机回归 |
| R7 | 合并包为真模块，签名/包名若变，需重装+reboot 才装载 hook | 部署流程固化（install -r / 首次可能卸载重装） |
| R8 | 字符串混淆(stringfog)/proguard 与 Xposed 反射冲突 | release 关闭 minify 或补 keep 规则（引擎现 `isMinifyEnabled=false`） |
| R9 | port CI 随机签名 → 合并后**必须**切稳定 keystore，否则仍覆盖装不上 | 统一走固定 release keystore（env 注入） |

---

## 6. 验证清单（真机，逐项）

1. 作为现引擎的**覆盖升级**（若 D1=A）数据保留；冷启动进 onboarding→首页。
2. **LSPosed**：模块启用、system_server 装载 `HookEntry`（日志 `ProcStartObserver(block+observe) installed` 等）。
3. **官方 UI 全流程**：首页 dashboard → 进程管理（各桶/详情/强停）→ 后台运行/后台启动（逐行开关写回文件）→ 任务清理 → 智能冻结 → 白名单 → 隐私提醒/受监视 → 关联启动 → 场景/自动化 …（P0~P2 全回归）。
4. **引擎 hook**：`bg_restrict`/`autostart` 拦截、前台/白名单豁免、`SELF_PKG` 自豁免、`forcestop`、文件读写。
5. **服务型名单**：port 勾选 → 引擎 `Prefs`（**不再经 Provider**）→ `CleanupService` 消费；重启读回。
6. `CleanupService`/`WeChatCollectorService` 运行、守护通知点击打开 UI。
7. 版本显示/自更新（统一后的 versionCode 体系）。
8. 卸载重装干净可起。

---

## 7. 里程碑拆分建议

- **4.1** 工具链接入 + 空 `:engine` 编译通过（CI 绿）。
- **4.2** 引擎 42 文件迁入 `:engine` 编译通过（CI 绿）。
- **4.3** manifest/资源/xposed_init 合并，出「可安装/可起 UI」包（真机冒烟 onboarding）。
- **4.4** 进程内改造（去 Provider/直连）+ 身份迁移（若 D1=B）+ 全量回归。

每步独立 CI + 真机；每步仅 add 本步路径、commit、push、出证据。

## 8. 回滚

- 单包工作在**独立分支 `feat/single-apk`** 进行，不动 `port/p0` / `main` 直到单包验证通过。
- 保留当前两包产物与设备现状；单包不过可整体回退到 `port/p0`。
- 若选 D1=B，迁移前备份 `thanox_prefs.xml` 与相关 `/data/system/thanox_x/*`。

---

## 9. 一句话结论

合并**已按本方案完成**：以 `port/` 为唯一构建根，引擎作为 `:engine` 库并入 `:app`；applicationId 保留 `com.tomcat927.thanox.pro`（D1=A，数据与模块身份零迁移）；工具链收敛到 port 的 AGP8.10/Kotlin2.1/Java21；4.1~4.4 全部 CI 绿 + 真机验证通过。剩余：单包全量回归 → 评估 `release.yml` 切换。
