# 传感器拦截：native sensorservice 可行性评估

> 目标：复刻官方 Thanox 的系统级「传感器拦截」——让被列入名单的应用无法注册/查询传感器，且无需对每个目标应用单独配置 Xposed 作用域。

## 结论（TL;DR）
- **native `sensorservice` 中央拦截：在当前「纯 Java Xposed(LSPosed) 模块」架构下不可行**。需要 native inline hook（Zygisk 模块），属独立 native 工程，风险高、需按设备 ABI/ROM 适配，超出本模块能力，本版**不实现**。
- **可行且已实现的替代路径**：在**目标应用进程** hook Java 层 `android.hardware.SystemSensorManager` / `android.hardware.SensorManager`（`SensorBlockHook`）。需把目标应用加入 LSPosed 作用域 + 加入拦截名单。这是当前架构内可行、已验证的路径。

## 经验证据（红米 Note 12 Turbo / Android 13 / arm64）
```
$ adb shell ls -l /system/bin/sensorservice
-rwxr-xr-x 1 root shell 11112 /system/bin/sensorservice
$ adb shell file /system/bin/sensorservice
/system/bin/sensorservice: ELF shared object, 64-bit LSB arm64, dynamic (/system/bin/linker64),
  for Android 33, BuildID=..., stripped
$ head -c 4 /system/bin/sensorservice | od -An -tx1
 7f 45 4c 46      # \x7fELF —— 原生 ELF 进程
```
- `sensorservice` 是由 `init` 启动的**原生(C++) 进程**；应用注册传感器的路径是：app 进程 `SystemSensorManager`(Java) → binder → **native `SensorService`(C++)**。
- 本模块基于 LSPosed 的 **Java Xposed API**（`XC_MethodHook` / `XposedBridge.hookAllMethods`），只能拦截 **Java 方法**，无法进入 `sensorservice` 这个 C++ 进程。

## 若要 native 中央拦截，需要（超出本版范围）
1. 实现 **Zygisk/native 模块**，在 `sensorservice` 进程（或其 client 库 `libandroid.so`）对 `ASensorManager_*` / `SensorService::createSensorEventConnection` 等符号做 inline hook；
2. 处理 arm64 指令重定位、符号版本、各 ROM 差异与 SELinux/seccomp 限制；
3. 与名单读取（跨进程/文件）打通。
—— 这是独立的 native 工程（数百行 C++ + 构建/注入链），风险与维护成本高，且需真机逐 ROM 适配；不属于当前「Java 模块 + app 侧功能」的技术栈。

## 已实现（可行路径）`SensorBlockHook`
文件：`app/src/main/java/com/tomcat927/thanox/pro/xposed/HookEntry.kt`
- 在**目标应用进程** hook：`android.hardware.SystemSensorManager` 与基类 `android.hardware.SensorManager` 的
  `registerListenerImpl` / `registerListener` / `requestTriggerSensor` / `createSensorEventQueue` / `createDirectChannel` / `getDefaultSensor` / `getSensorList` / `getFullSensorList`；
- 名单来源：`Settings.Global[thanox_sensor_block]`（逗号分隔包名）或系统属性 `thanox.sensor_block`；
- 命中名单时：`register*`/`requestTriggerSensor` 返回 false，`getDefaultSensor`/`create*` 返回 null，`getSensorList`/`getFullSensorList` 返回空表；
- UI：应用详情·隐私「关闭传感器」写该名单（`thanox_sensor_block`）。
- **前提**：目标应用须在 LSPosed 作用域内（模块注入其进程后才生效），并重启该应用。

已实现的历史证据（本仓库前序）：AutoJs6 在作用域内被加入名单后，LSPosed 日志出现
`[Thanox] blocked sensor: org.autojs.autojs6 method=getFullSensorList`。

## 设备状态备注（重要）
重装本 App 后，LSPosed `modules` 表出现新条目 `mid=7445, module=com.tomcat927.thanox.pro, enabled=0`，`scope` 为空。
> 含义：**hook 类功能（system_server 各 hook、传感器 hook 等）当前默认未激活**；需在 LSPosed 管理器中「启用本模块」并勾选作用域（`system_server` + 目标应用）后重启对应进程/设备才生效。
> App 侧非 hook 功能（进程管理 UI、IFW 组件禁用、通知记录、AppOps 隐私、动态取色、网络统计等）不依赖此模块，不受影响。

## 后续可选（若投入 native）
- 评估 Zygisk 方案（参考 Vector/Shamiko 等）在红米/一加上的可行性；
- 优先做「hook `libandroid.so` 的 `ASensorManager_getDefaultSensor*` / `ASensorManager_createEventQueue`」这一较小面，而非全 `SensorService`；
- 先在测试机小步验证，避免 bootloop（native 注入失败可能导致 system_server/sensorservice 崩溃）。
