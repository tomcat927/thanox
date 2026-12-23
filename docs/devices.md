# 设备登记与测试基准（Thanox 个人版）

Last updated: 2026-12-23

## 红线（设备操作，持久有效）

- **禁止用 adb 修改设备显示相关系统设置**：不把**自动旋转改为开启**、不开启**屏幕自动亮度**；也不为调试方便去改旋转开关/亮度等系统设置项。
- 真机导航只用**只读 + 输入**（`uiautomator dump` 读 `bounds` + `input tap/swipe/text`），按当前方向操作；不改系统旋转开关。违反前须取得用户明确授权。

## 主测试机（核心结论以此为准）

- 名称：**OnePlus Ace 3 Pro**
- 型号/代号：`PJX110` / `OP5D06L1`（Android 16，SDK 36）
- 系统 ROM：**crDroid 16.0**（`ro.crdroid.version=16.0`，`ro.build.flavor=corvette-user`，指纹 `OnePlus/PJX110/OP5D06L1:16/UKQ1.231108.001/…`；**不是 ColorOS**，2026-12-22 实测）
- adb 序列号：`2ef961c6`
- 分辨率/密度：1264x2780（uiautomator 坐标即屏幕像素）
- Root：**APatch**（`su -v` → `11224:APatch`；`su -c id` → `uid=0 context=u:r:magisk:s0`）
- Xposed：**Vector v2.2（3080-88f8e1fa-JingMatrix-Vector）**，Zygisk 版；模块目录 `/data/adb/modules/zygisk_vector`，框架数据/日志 `/data/adb/lspd`
- Thanox 模块：`com.tomcat927.thanox.pro`，Vector DB `/data/adb/lspd/config/modules_config.db` 中 `mid=931`，`enabled=1`；scope=`system`、`com.android.phone`、`com.android.providers.settings`
- 安装包路径：`/data/app/~~0p6o2FDNq1Kt1HYsugv4Vg==/com.tomcat927.thanox.pro-My0jzj_JimKZLBqdZU8cGA==/base.apk`
- 当前版本：`0.12.0 (12)`，targetSdk 35；最后一次安装 2026-12-20 23:23
- 默认屏幕旋转：`user_rotation=0`、`accelerometer_rotation=0`（竖屏；不要按红米规则强制改 1）
- 锁屏图案与 adb 自动解锁步骤：存于私有仓 `ssh-mcp-setup/servers.adb.json` → `oneplus-ace3-pro-500814.unlock_pattern` / `unlock_pattern_coords` / `unlock_pattern_note`（**禁止写入本公开仓**）；2026-12-22 已实测可通过 `input motionevent` 连续解锁。

### 2026-12-20 日用手测（v0.12.0）

- 进程管理：`proc count=972`，页面「运行中 - 23」，显示微信/支付宝/SystemUI 等进程数、内存、CPU；来自 Xposed `proc` op。
- 精细自启/通知亮屏历史日志正常（VectorLegacyBridge）：`blocked autostart: ...`、`notif -> wake screen`。
- **锁屏延时清理（核心需求）已验证**：
  - 设置：后台守护服务开启、锁屏延时清理开启、延时 3 分钟、划卡即停开启（白名单模型）。
  - 测试：启动 `com.camel.corp.universalcopy`（pid 6021），回桌面并 `input keyevent 26` 息屏；等待 ~200s 后：
    - `ps -A | grep universalcopy` → **none**（后台进程被清理）
    - Stats：`锁屏 3 分] 已清理 18 个后台应用（白名单保留）`
    - 白名单保留：`com.tencent.mm`、`app.revanced.android.gms` 仍在运行
    - `dumpsys activity services com.tomcat927.thanox.pro` → `CleanupService` 仍 active
    - `logcat -b crash` 无 Thanox 崩溃
  - 结论：**可满足“息屏后自动清理无用后台应用省电”的日用需求**；需把要保活的应用加入「后台运行」白名单（默认白名单仅微信与 revanced GMS）。
- **开关列表「已开启优先排序」验证（2026-12-21，v0.12.0+）**：对齐官方——已勾选应用置顶。「后台运行」列表顶部为已开启的 MicroG RE、微信（均 checked），未开启项按名称排在后面。修复了此前开启项散落、误以为微信不在白名单的问题。改动在 `AppToggleScreen.kt`。
- 尚未逐项回归：一键加速手动流程、系统 Recents 排除、场景脚本/JSON、IFW/组件管理、应用锁等。

## 副测试机（历史证据）

- Redmi Note 12 Turbo（marble，`23049RAD8C`），adb `bd6e7d6b`，Android 13，Magisk+LSPosed（模块 id 7445）。
  - 2026-12-20 前的 Xposed binder、进程管理、Recent、精细自启、Provider/场景等真机证据均来自此机；结论需在 OnePlus 上复测后才作为当前结论。
- Redmi Note 12 Turbo（marble，`23049RAD8C`），adb `f182a69b`，Android 14（备用，未纳入本轮）。

## 网络 / 下载（重要）

- 本机 Clash Verge（进程 `verge-mihomo`）在 **`127.0.0.1:7897`** 提供 HTTP/SOCKS 混合代理。
- **所有 GitHub 下载一律走代理，禁止直连**：`gh run download`、`gh api`、`curl` 直连 GitHub artifact（`objects.githubusercontent.com`）会卡死或极慢（实测 `api.github.com` 直连 2.1s vs 代理 0.1s；直连 artifact 十几分钟拉不完）。每个 PowerShell 会话先设：
  ```powershell
  $env:HTTPS_PROXY='http://127.0.0.1:7897'; $env:HTTP_PROXY='http://127.0.0.1:7897'
  $env:NO_PROXY='localhost,127.0.0.1,::1'
  ```
- 若 7897 不通，先确认端口：`Get-NetTCPConnection -State Listen | ? LocalPort -in 7897` 并核对 `verge-mihomo` 进程。
- **frp 隧道应用必须加入「后台运行白名单(allow)」**：`io.github.acedroidx.frp`（本机 `127.0.0.1:15566` 的 STCP 服务端）若只在「任务清理」名单、不在 allow/protect，**锁屏 3 分钟清理**和**划卡即停**都会把它 force-stop，隧道随之中断、`adb connect 127.0.0.1:15566` 变 `offline`。2026-12-21 已把它加入 `allow_pkgs`（现 7 项，`exempt_pkgs` 同步含它）。手工改 SharedPreferences 的稳妥做法：先 `am force-stop com.tomcat927.thanox.pro`，用 `su cp` 拉原始文件按字节编辑后回写，恢复属主 `10491:10491`/权限 `660`/SELinux 上下文 `u:object_r:app_data_file:s0:c235,c257,c512,c768`，再 `am start` 应用。

## 常用命令

```powershell
adb devices -l
adb -s 2ef961c6 shell "getprop ro.product.model; getprop ro.serialno; ro.build.version.release"
adb -s 2ef961c6 shell "su -c id"
adb -s 2ef961c6 install -r <app-release.apk>
adb -s 2ef961c6 shell "am start -n com.tomcat927.thanox.pro/.MainActivity"
adb -s 2ef961c6 shell "su -c 'grep -E \"Thanox|tomcat927\" /data/adb/lspd/log/modules_*.log | tail -20'"

# CI 完成后取包（务必走代理）
$env:HTTPS_PROXY='http://127.0.0.1:7897'; $env:HTTP_PROXY='http://127.0.0.1:7897'
gh run download <run-id> -n thanox-release-apk -D C:\Users\admin\AppData\Local\Temp\opencode\thanox-apk
```

## 已知限制/注意

- Vector 的模块 scope 不含 `com.tomcat927.thanox.pro` 自身时，app 进程仍会加载 HookEntry（Vector 行为），但若要按应用 hook（如关闭传感器），需把目标应用加入 scope 并重启。
- 重装 APK 后仍需核对 Vector DB 的 `enabled/scope` 与实际 hook 日志。
- 收尾：清空测试规则/日志文件、`git status --short` 空、远端 SHA 与 HEAD 一致。