<!--
给 agent 的“当前任务状态指针”，由 handoff 技能维护。
规则：< 100 行 / < 8KB（按字节）；每次会话先读它，结束前更新它；细节放链接，不复制大文档。
真相优先级：运行中的代码/测试/Actions 结果 > git > docs > 本文件 > 更旧的交接。
-->

# NOW — Thanox 当前任务状态（会话先读这个，结束前更新它）

Last updated: 2026-12-20

## 目标与状态
逐项复刻官方 Thanox Pro（包名 `com.tomcat927.thanox.pro`，官方只读参考在 `C:\Users\admin\AppData\Local\Temp\opencode\thanox-op\ref\Thanox`）。用户口径：**「继续复刻任务，不要再询问下一步」**。
核心调试结论以 **OnePlus Ace 3 Pro（PJX110，`2ef961c6`，Android 16，APatch + Vector v2.2）** 为准；Redmi `bd6e7d6b` 仅作历史/副测试机。
当前状态：**进行中**；`40a236f` 已 push，工作区干净；无功能性阻塞。

## 已完成（本轮及近期，均有真机/CI 证据）
- **Shell 后端清零**：全项目 `Shell.exec/runSu/execPriv` 实际调用 0（仅注释）。app↔system_server 走 `XposedServer` 自定义 binder transaction（code `0x54484E58`）+ `core/Xposed.kt`。op：`proc/forcestop/appops/suspend/unsuspend/disable/enable/standby/dumpsys/ifw/pkgsmap/appopsget/standbyget/launch/globalget/globalset/propget/propset/reboot/sysstat/killpid/stopservice/removetask/file*`。
- **环境结论（勿再踩）**：本机 app 的 ActivityManager/PackageManager/AppOps/广播/startActivity/剪贴板调用不进入 system_server；各进程文件系统曾是隔离快照。实际可用通道是 Binder 自定义 transaction；名单目录已迁 `/data/system/thanox_x`（system_server 自建/可写，启动时从旧 `thanox` 复制）。
- **进程管理**：`ProcManage` 走 `proc` op；真机 `proc count=857`、页面正常；详情页 `proc`+`dumpsys services`。
- **动作/文件**：强停、AppOps、suspend/disable、standby（10↔45）、IFW 规则写/删、`thanox_x` 文件读写均真机验证（owner=system）。
- **Recent**：hook `ActivityTaskManagerService.getRecentTasks` 过滤排除名单（`recent filter 3->2/6->5`）；`RecentTasks$Callbacks` 精确任务移除写 `task_removed`，CleanupService 消费；AppConfig「排除最近任务」已加。
- **精细自启**：`StartRuleHook` 显式/隐式广播、服务、Provider 冷启动；规则 `start_block_actions`（target|action，`*` 通配）、`start_block_callers`（target|caller）；真机 action/caller/隐式/Provider action 均 `blocked` 并写 `start_log`。Provider caller 未取证（definingPackage 为空）。后台启动页「规则」→ `StartRulesScreen`。
- **场景**：`SceneFacts` 条件表达式；`SceneScript` 最小行式命令；`SceneJson` 官方 JSON 子集（name/condition/actions；ui/killer/activity），情景模式「脚本」「JSON」页；真机 JSON 默认规则输出 `run demo; toast JSON OK`。
- **OnePlus 日用手测（v0.12.0，2026-12-20）**：APatch+Vector 上模块 mid=931 enabled=1，scope=`system/com.android.phone/com.android.providers.settings`；`proc count=972`，进程页正常。锁屏延时清理开启（3 分钟）实测：息屏 ~200s 后 `com.camel.corp.universalcopy` 进程消失，Stats=`锁屏 3 分] 已清理 18 个后台应用（白名单保留）`；微信/revanced GMS 保留，`CleanupService` 存活，无 crash。明细见 `docs/devices.md`。
- **开关列表已开启优先排序（2026-12-21）**：`AppToggleScreen` 将已勾选应用置顶（同组按名称/包名），覆盖后台运行/后台启动/任务清理/智能冻结/隐匿等所有开关页；OnePlus 真机「后台运行」顶部为已开启的 MicroG RE、微信。修复官方对齐缺失点。
- **下载走 Clash 代理（2026-12-21 起强制）**：`gh run download`/GitHub 访问一律设 `HTTPS_PROXY=http://127.0.0.1:7897`（Clash Verge/verge-mihomo），禁止直连（直连 artifact 卡死）；见 `AGENTS.md` 第4条与 `docs/devices.md`「网络/下载」。
- **Debug-only**：`app/src/debug` 的 `XposedTestProvider`（exported，authority `${applicationId}.xposedtest`），仅 debug 包用于 Provider 冷启动取证。

## 进行中 / 阻塞
- 无代码半成品。
- **官方完整 JS 场景 DSL** 未对齐：目前仅最小子集（SceneFacts + 少量变量/对象）。
- **Provider caller 规则** 未取证（provider HostingRecord definingPackage 为空）；Provider action 已取证。
- **removeTask** 有 op（`removetask|id`），官方 Recent 页无独立按钮，未加 UI 入口。
- 多数迁移动作只做过 smoke/单点验证，未逐项回归。

## 下一步（按顺序）
1. **OnePlus 日用回归（当前优先）**：让锁屏延时清理跑 1~2 天，核对 Stats 清理数量、白名单是否被误杀、CleanupService 是否被 ColorOS/Android16 杀死、待机耗电；发现误杀/失效即修。
2. 用 exported provider 的 caller 场景补齐 Provider caller 取证；若 HostingRecord 无 definingPackage，记录限制。
3. 扩展官方 JSON DSL（JS 表达式/对象：killer/ui/activity/power/globalVarOf$ 等），对照 `ref/Thanox/.../assets/prebuilt_profile/*.json`，逐项真机取证。
4. parity 剩余 🟡/未验证项（`docs/thanox-feature-parity.md`）逐个实现/取证，更新 parity + NOW。
5. 每项：只 `git add` 本任务路径 → `git diff --cached --check` → commit → push → CI → 真机日志/截图 → 文档。

## 关键决策 / 约定
- 只做真功能；做不到的 UI 明确「需 Xposed/不支持」并禁用，不做假开关。
- 不本地构建：push `main` → GitHub Actions `build.yml` → artifact `thanox-debug-apk`。
- 新能力优先红米测试机；一加 Ace 3 Pro（`2ef961c6`）不擅自操作。
- 禁止 `git add -A`/`git add .`；文档不写自定义 SHA。
- 多命令 shell 写脚本 push 到 `/data/local/tmp/x.sh` 再 `su -c "sh x.sh"`，避免 `su -c "a; b"` 拆分。

## 开放问题
- 需要用户选择：`removeTask` 是否要加非官方 UI 入口，还是保持无入口仅保留 op？（官方 Recent 页只有强停。）
- 官方 JS DSL 范围很大，优先支持哪些对象/变量由 parity 剩余项决定。

## 关键文件 / 链接
- 规则 `AGENTS.md`；设备登记/基准 `docs/devices.md`；清单/证据 `docs/thanox-feature-parity.md`；归档 `docs/progress-log.md`；回归 `docs/regression-checklist.md`；Xposed `docs/xposed-module.md`。
- 核心：`core/Xposed.kt`、`core/XposedFiles.kt`、`core/ProcManage.kt`、`core/SceneScript.kt`、`core/SceneJson.kt`；hook：`xposed/HookEntry.kt`、`xposed/XposedServer.kt`、`xposed/StartRuleHook.kt`。

## 如何验证（实操速查）
- CI：`git push origin main` → `gh run list --branch main --limit 1 --json databaseId,headSha` → `gh run watch <id> --exit-status --interval 15` → 期望 `success` + 对应 headSha。
- 取包安装：`gh run download <id> -n thanox-debug-apk -D C:\Users\admin\AppData\Local\Temp\opencode\thanox-apkNN`；**主测试机** `adb -s 2ef961c6 install -r <dir>\app-debug.apk`；`am start -n com.tomcat927.thanox.pro/.MainActivity`。
- 主测试机：**OnePlus Ace 3 Pro（PJX110，`2ef961c6`，Android 16，APatch + Vector）**，默认 `user_rotation=0`/`accelerometer_rotation=0`；模块 mid=931，scope=`system/com.android.phone/com.android.providers.settings`；日志 `/data/adb/lspd/log/modules_*.log`（`VectorLegacyBridge`）。
- 副测试机：Redmi Note 12 Turbo（marble，23049RAD8C，`bd6e7d6b`，Android 13，Magisk+LSPosed，模块 id 7445；默认 `user_rotation=1`，竖屏取证 0/0，结束恢复 1/0）。
- 名单/状态文件：`/data/system/thanox_x/`（owner system）；规则 `start_block_actions`/`start_block_callers`，Recent `recent_exclude`/`task_removed`，日志 `start_log`。
- 收尾：规则/日志测试数据清空、`git status --short` 空、`git ls-remote origin refs/heads/main` == HEAD、按设备恢复旋转（OnePlus 0/0，红米 1/0）。