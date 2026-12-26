# 官方备份 `rules/db/rule.db` 情景规则 DSL 导入

> 状态：**可执行子集已实现并真机验证**。`OfficialImport.kt` 现在解析 `rules/db/rule.db` + `rules/global_rule_vars.xml`，映射到 `ProfileRules`/`SceneJson`；未支持的 if/循环方言、API、事实和高风险动作按原因跳过。历史取证与设计约束见下文。
> 样本：`C:\Users\Administrator\AppData\Local\Temp\codex\thanox-backup-import\Thanox-Backup.zip`（Redmi 官方 Thanox 备份，1.5 MB）；解出的 `rules/db/rule.db` 与完整展开 `ruledb_dump.txt`（24 条规则，UTF-8，323 行）在同目录。

## 1. 目标

把官方备份 ZIP 中 `rules/db/rule.db` 的 `RuleRecord.rawJson` 里的情景规则 DSL 解析出来，映射到现有引擎的场景/规则模型（优先复用 `SceneJson`/`SceneScript`/`SceneFacts`），并在导入摘要里如实报告「已导入 N / 跳过 M（原因）」。不能静默丢弃，也不能把无法执行的规则伪装成已导入。

## 2. 已取证：`rule.db` 结构与内容

- SQLite 文件，业务表只有 `RuleRecord`（24 行），另有 `android_metadata`、`room_master_table`、`sqlite_sequence`，属于 Room 生成。
- `RuleRecord` 列（无 `data` 列）：
  - `id INTEGER PRIMARY KEY AUTOINCREMENT`
  - `enabled INTEGER`（0/1）
  - `creationTime INTEGER`、`lastUpdateTime INTEGER`（毫秒）
  - `format INTEGER`（样本全部为 0）
  - `rawJson TEXT`（UTF-8，含中文）
  - `author TEXT`（样本全部为 `Thanox`）
  - `versionCode INTEGER DEFAULT 1`（样本全部为 1）
- 24 行 id 为 1–11、15–27（缺 12–14）；`enabled=1` 共 8 条：**1, 2, 3, 16, 19, 22, 25, 26**。
- `rawJson` 是一个 JSON 数组，每个规则库通常 1 个元素；元素字段：
  `{name, description, priority, condition, actions[], 可选 delay}`
  - `condition` 是 DSL 表达式字符串，不是 JSON 对象。
  - `actions` 是方法调用字符串数组；无动作时给 `[""]`。
  - 有的规则把动作直接写在 `condition` 里（如 id=4/6/7/15/18/19/21/22/25），`actions` 只有空串。
  - `delay` 单位毫秒（样本 id=16 为 `30000`，id=15 为 `0`）。
  - `priority` 有负数（如 -1、-2）。

### 已启用 8 条规则（必须优先处理）

| id | name | condition（摘要） | actions（摘要） | 备注 |
|---|---|---|---|---|
| 1 | Thanox保活 | `pkgKilled == true && (pkgName == "github.tornaco.android.thanos" \|\| pkgName == "github.tornaco.android.thanos.pro")` | `activity.launchProcessForPackage("github.tornaco.android.thanos")`、`...thanos.pro` | 引用官方包名；复刻包名 `com.tomcat927.thanox.pro` 需适配映射或标注跳过 |
| 2 | Doze:屏幕关闭进入doze | `screenOff==true` | `sh.exe("dumpsys deviceidle enable"); sh.exe("dumpsys deviceidle force-idle")` | 需要 `sh` 和 `dumpsys deviceidle` 权限（shell 可用；`force-idle` 可能需要 root/设备策略） |
| 3 | Doze:屏幕解锁退出doze | `userPresent==true` | `sh.exe("dumpsys deviceidle disable");` | 同上 |
| 16 | QQ进程优化双进程 | `frontPkgChanged == true && from == "com.tencent.mobileqq"` | `su.exe("ps -ef\|grep com.tencent.mobileqq:\|grep -v :MSF\|grep -v grep\|awk '{print $2}'\|xargs kill -9")`、`ui.showShortToast("清理QQ")` | `delay=30000`、`priority=-2`；需要 `su.exe` |
| 19 | 数据和wifi | `if( wifiStateChanged == true && wifiState.ssid == null && data.isDataEnabled() == false) { ui.showShortToast("打开数据流量") + data.setDataEnabled(true) } else if (...)` | `[""]`（动作在 condition 内） | 需要 `wifiStateChanged`/`wifiState.ssid`/`wifiState.enabled` 与 `data.isDataEnabled()/setDataEnabled()`；`setDataEnabled` 普通 App 需要 `MODIFY_PHONE_STATE`/root |
| 22 | auto gamemode | `if(frontPkgChanged == true && globalVarOf$games.contains(to)){audio.setRingerMode(int RINGER_MODE = 0);} else if(...){audio.setRingerMode(int RINGER_MODE = 2);}` | `[""]` | 含非法 Java 风格参数 `int RINGER_MODE = 0`；需要 `audio.setRingerMode` 与全局变量 `games` |
| 25 | 蓝牙延时关闭 | `if(btConnectionStateChanged){ if(btConnectionStateDisconnected){ n=300*1000; io.write('starlee/btClose', System.currentTimeMillis()+' '+n); thanos.profileManager.publishStringFact(1,'btClose',n,new String[]{String.valueOf(n)}); } else if(btConnectionStateConnected){ io.write('starlee/btClose',''); } } else if(shortcutValue=='btClose'){ ... }` | `[""]` | 依赖 `btConnectionStateChanged/Connected/Disconnected`、`io.write/read`、`thanos.profileManager.publishStringFact`、`shortcutValue`、`args[]`、`Long.parseLong/System.currentTimeMillis` |
| 26 | Enable V2rayNG | `frontPkgChanged == true && globalVarOf$auto_vpn.contains(to)` | `ui.showShortToast('尝试启动V2-VPN'); sh.exe("ifconfig \| grep tun; if [ $? -ne 0 ]; then am broadcast -a com.v2ray.ang.action.widget.click -n com.v2ray.ang/.receiver.WidgetProvider; fi")` | 依赖全局变量 `auto_vpn`；`sh.exe` 非 root |

### 未启用规则（16 条，作为解析器覆盖面的样本，导入时按 `enabled=0` 保留为禁用态）

id 4–11、15、17、18、20、21、23、24、27。涉及：
`globalVarOf$<name>.contains(...)`、`hw.enableLocation/disableLocation/enableNfc/disableNfc/enableBT/disableBT/isLocationEnabled/isNfcEnabled`、`pkg.enableApplication`、`killer.killPackage`、`task.removeTasksForPackage`、`activity.launchProcessForPackage`、`su.exe("echo ... > /sys/devices/system/cpu/.../online")`（写 sysfs，高风险，仅 root）、`if(activityResumed){for(app:...){...}}`、`thanos.activityManager.isPackageRunning/getTopVisibleActivities/getRunningAppProcessForPackage/killProcessByName`、`sh.exe('settings put secure location_mode 3')`、`Thread.sleep(5000)`、`audio.setRingerMode`、`ui.showShortToast`、`foreach(process : ...) { ... }`、匿名赋值 `n=300*1000`、前置 `!(ui.showShortToast(...))` 等非标准写法。

### DSL 语义面汇总

- 条件事件/变量：`pkgKilled`、`pkgName`、`frontPkgChanged`、`from`、`to`、`screenOn`、`screenOff`、`userPresent`、`btConnectionStateChanged`、`btConnectionStateConnected`、`btConnectionStateDisconnected`、`wifiStateChanged`、`wifiState.ssid`、`wifiState.enabled`、`activityResumed`、`frontActivityChanged`、`fromActivity`、`toActivity`、`componentNameAsString`、`shortcutValue`、`args[]`、`globalVarOf$<name>.*`。
- 动作对象：`activity`、`sh`、`su`、`ui`、`pkg`、`hw`、`killer`、`task`、`audio`、`data`、`io`、`log`、`thanos.activityManager`、`thanos.profileManager`。
- 语法混合了 Java 片段（`int RINGER_MODE = 0`、`new String[]{...}`、`for(...)`、`foreach(...)`）、三目、`+` 拼接、`;` 多语句、`{}` 块；解析器必须容错，不能假设标准 JSON/标准表达式。

## 3. 上游源码现状

`C:\data\vscode\android\Thanox-upstream`（Tornaco/Thanox tag v8.4，commit `51e9419`）中 grep `RuleRecord|rawJson|rule.db|rules/db` **零匹配**，因此 DSL 的定义不在 v8.4 源码里。可选路线：
1. 查线上/其他版本上游源码（GitHub tags/branches）补 DSL 定义（优先治本）；
2. 若找不到，按本文件的 24 条样本 + 运行时行为反推，并把 infer 出的语法写成测试用例。

## 4. 可复用的现有实现（评估后再决定是否扩展，不要另起一套）

- `port/engine/src/main/java/com/tomcat927/thanox/pro/core/SceneJson.kt`：最小官方 JSON 场景 DSL 子集，`parse()` 只遍历 `JSONArray`，取 `name`、`condition`、`actions`；未解析 `description`、`priority`、`delay`、`enabled`。当前动作只支持 `ui.showShortToast`、`killer.killPackage`、`activity.launchProcessForPackage`；条件支持 `fact` 与 `frontPkgChanged`、`to`、`from`、`pkgKilled`、`pkgName` 比较。
- `SceneScript.kt`：行式命令 `allow/restrict/kill/freeze/unfreeze/hide/unhide/wakeblock/wakeallow/cleanall`，复用 `AppOps`、`Freeze`、`XposedFiles`、`Rules`。
- `SceneFacts.kt`：fact 来源（`charging/charged/ac`、`screenOn/screen/interactive` 等）。
- `CleanupService.kt` 第 372 行附近：调用 `SceneJson`、`SceneScript`、`SceneFacts` 的运行入口。
- `OfficialImport.kt`：导入入口 `import`、`importFile`、`importStream`；文件头注释列明未支持项（含 `rules DB/DSL`）。新实现应接在这里，导入摘要追加「规则：导入 N / 跳过 M」。
- 设备侧存储：`/data/system/thanox_x/`（名单文件）与 `thanox_prefs.xml`（引擎偏好）；场景/规则的落盘位置以 `Rules.kt`/`Profiles.kt`/`SceneJson.kt` 现有存储为准，新增前先读代码。

## 5. 实施约束与待确认点

1. **先评估再动手**：先确认 `SceneJson` 是否可作为统一场景模型；能复用就扩展（`description`、`priority`、`delay`、`enabled`、条件 DSL、动作集），不要新增第二套规则引擎。
2. **沙箱/权限边界**：`sh.exe` 可走 `Runtime.exec`（shell 权限），`su.exe` 仅在有 root 时可用，无 root 时动作应跳过并记入摘要；写 `/sys/devices/system/cpu/...` 属于高风险，**未经用户确认不得执行**，先按跳过处理。
3. **官方包名适配**：id=1 `Thanox保活` 引用 `github.tornaco.android.thanos(.pro)`，复刻包名是 `com.tomcat927.thanox.pro`。应映射到当前包名或如实标注「原包名不匹配，已跳过」，不得伪造成功。
4. **Doze 规则**（id=2/3）使用 `sh.exe("dumpsys deviceidle ...")`：先在 Redmi 上确认无 root shell 是否可执行、是否有副作用；不确定就默认跳过并在摘要中说明。
5. **全局变量**：具有 `globalVarOf$<name>` 的规则（id=4/6/7/8/9/15/18/21/22/25/26 等）依赖官方全局变量存储；导入时若找不到变量定义，应保留规则为禁用态并标注「缺全局变量」，不要崩溃。
6. **非法/方言语法**：`int RINGER_MODE = 0`、`!(...)` 前置、`foreach(... : ...)`、condition 内嵌 `if`/`for` 等必须由解析器容错并跳过不支持的具体规则；**不能因为一条解析失败导致整个导入失败**。
7. **验证环境**：Redmi Note 12 Turbo（`23049RAD8C`，`bd6e7d6b`，Android 13，Magisk root），adb `127.0.0.1:15569`（frp 隧道，掉线先 `adb disconnect/connect 127.0.0.1:15569`；隧道 App `io.github.acedroidx.frp` 必须在 `allow_pkgs` 白名单）。一加主力机（OnePlus Ace 3 Pro，PJX110，`2ef961c6`，Android 16，adb `15566`）用户正在使用，**不要测试/不要碰**。
8. **设备操作红线**：只读 + `input`；禁止 adb 改自动旋转、亮度等系统设置。
9. **验收**：commit → push → CI（不本地构建）→ 装 release 包 → 导入样本 `Thanox-Backup.zip` → 核对摘要（规则导入/跳过数）+ logcat + 设备存储；测试后清空/回滚（保留 frp 白名单），`git status` 干净并更新 `docs/NOW.md` 与本文件。

## 6. 交接素材路径

- 样本备份：`C:\Users\Administrator\AppData\Local\Temp\codex\thanox-backup-import\Thanox-Backup.zip`
- 解出的库：`C:\Users\Administrator\AppData\Local\Temp\codex\thanox-backup-import\ruledb\rule.db`
- 24 条完整展开：`C:\Users\Administrator\AppData\Local\Temp\codex\thanox-backup-import\ruledb_dump.txt`
- 上游参考副本：`C:\data\vscode\android\Thanox-upstream`
- 最近 release 包：`C:\Users\Administrator\AppData\Local\Temp\codex\rel8\app-release.apk`（`v2026.12.25-3672611`，sha256 `a5ca46dd3a27a6b0af0f1f85173df8493d4d05bc4f678d07a9f5633fd15c4466`）

## 7. 已实现范围与真机验证（2026-12-25）

- **提交链**：`34a9aa7` 导入 `rule.db`/全局变量、`c4fa8ae` 显式传递前台切换的上一包名、`2a1685a` 修复 bridge 编译、`b9c5c9f` 支持括号条件并避免官方 Thanox 包名被误判成 `thanos.*` API；2026-12-26 追加 `bc1263d`（resident/start rules 子集）、`7b1e0c7`（顶层 if/else-if 安全分支）、`f7618e5`/`7b7ded5`（解析器防挂起/限界）、`3c245c7`/`7255e49`（直连选择器与临时 rule.db 检查点）。CI run `51923990354` success，安装产物为 `2026.12.26(3673969)`。
- **映射**：`RuleRecord.rawJson` 的 JSON 数组只取第一个对象；`enabled`/`description`/`priority`/`format`/`versionCode`/`author`/`lastUpdateTime` 都写入 `profile_rules_json`；`delay` 由 `SceneJson.run` 处理；全局变量写入 `profile_rule_vars_json`。
- **可执行条件**：简单 fact、`frontPkgChanged`/`pkgKilled`、`from`/`to`/`pkgName` 比较、括号条件、`globalVarOf$<name>.contains(...)`。可执行动作：`ui.showShortToast`、`killer.killPackage`、`activity.launchProcessForPackage`、`sh.exe`、`su.exe`（root 才执行）、`audio.setRingerMode`。官方包名 `github.tornaco.android.thanos(.pro)` 映射为当前 `ctx.packageName`。
- **导入器仍按原因跳过**：缺全局变量；`for`/`foreach` 方言与不满足 if/else-if 安全子集的分支；条件内 `return`；`hw.*`、`pkg.*`、`task.*`、`data.*`、`io.*`、`thanos.*`、`System/Long/Thread` 等未支持或高风险 API；`new String[]`、写 `/sys/devices/system/cpu/...`、`settings put secure`、`shortcutValue`、`args[]`；单条解析失败不拖垮导入。
  - 2026-12-26 扩展：新增顶层 `if(cond){...} else if(cond){...}` 的安全分支模型。分支动作必须匹配既定白名单（`ui.showShortToast`、`audio.setRingerMode`、`sh.exe`、`su.exe`、`killer.killPackage`、`activity.launchProcessForPackage`），不支持嵌套 if、裸 `else`、赋值和 `+` 拼接；样本 id 22 应从跳过转为启用态导入。

### 样本导入结果

- 2026-12-26 最新真机摘要：`规则变量 11；规则 导入 9 / 跳过 15（8 if/循环方言未实现；7 未支持 API/高风险动作）`。
- 样本已启用 8 条逐条映射：id 1（Thanox保活）、2/3（Doze 进/出）、16（QQ进程优化）、22（auto gamemode 顶层 if/else-if）、26（Enable V2rayNG）导入并保持启用；id 19/25 因 `data.*`、`thanos.profileManager.*`、快捷指令事实/循环方言未支持被跳过。
- 样本禁用 16 条中，id 9/23/24 只使用已支持条件/动作，按 `enabled=false` 导入；其余 id 4/5/6/7/8/10/11/15/17/18/19/20/21/25/27 使用缺全局变量、if/循环、未支持 API、高风险 sysfs/settings 写入或自定义事实，按原因跳过。
- 2026-12-25 基线曾为 `规则 导入 8 / 跳过 16（9 if/循环方言未实现；7 未支持 API/高风险动作）`；if/else-if 扩展后 id 22 合并到导入集，最新样本结果为 `规则 导入 9 / 跳过 15`。
- 落盘核对：Redmi `thanox_prefs.xml` 有 `profile_rules_json`（9 条）和 `profile_rule_vars_json`（11 个变量）；`RuleListActivity` UI 显示 9 张卡，启用卡为 1/2/3/16/22/26，禁用卡为 9/23/24。导入期间无崩溃；导入完成时 Snackbar 处于 indefinitely 状态并被控件树抓取。
- 导入前踩坑：`shared_prefs/` 与 `thanox_prefs.xml` 为 root 属主导致 `Couldn't rename ... to .bak`、重复导入不持久；`chown -R u0_a551:u0_a551 /data/data/com.tomcat927.thanox.pro/shared_prefs` 后恢复。
- 测试收尾：已强停 app 后恢复 `thanox_prefs.xml` 基线，删除导入产生的 `perm_notify`/`notif_wake_apps`/`wakelock_block` 并还原名单文件；`exempt_pkgs` 仍含 `io.github.acedroidx.frp`。
