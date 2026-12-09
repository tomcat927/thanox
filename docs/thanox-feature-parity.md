# Thanox 功能对齐清单（诚实版）

对照对象：红米 Note 12 Turbo 上官方 **Thanox Pro v8.4-row**（仅通过 `screencap` + 无障碍控件树观察界面，未以用户身份使用）。

图例：✅ 真实实现（Shizuku/root 系统命令） / 🟡 部分 / ⚠️ 仅界面复刻（开关不生效） / ❌ 需 Xposed/hook（本 App 架构做不到同等） / ⬜ 未做

## 首页
| 入口 | 状态 | 说明 |
|---|---|---|
| CPU / Mem 环 | ✅ | Mem 走 `ActivityManager`，CPU 读 `/proc/stat`（需 root 更准） |
| 正在运行 N（可点开） | ✅ | `ps` ∩ `pm list packages -3`，点开运行中列表可强停 |
| 一键加速 | 🟡 | 仅 `force-stop` 压名单，非 Thanox 的“真加速” |
| 后台启动 | ⚠️ | 设备未暴露自启 op，开关仅记录不拦截 |
| 后台运行 | ✅ | `RUN_IN_BACKGROUND/RUN_ANY ignore` |
| 任务清理 | ✅ | `force-stop` 压名单 |
| 智能冻结 | ✅ | `pm suspend/unsuspend` |
| 最近打开 | 🟡 | 跳应用页 |
| 查看全部应用 | ✅ | 应用列表（第三方枚举） |
| 隐匿 | ❌/⬜ | 需 hook 伪装 |
| 权限管理 | ⚠️ | 界面复刻，无 hook 不真实拦截 |
| 应用锁 | ❌/⬜ | 需 hook |
| 卡片模糊 | ❌ | 需 hook/系统 API |

## 应用详情 / 规则
| 项 | 状态 | 说明 |
|---|---|---|
| 逐项 AppOps（后台/任意/唤醒锁/待机桶） | ✅ | `cmd appops` + `am set-standby-bucket` |
| 强停 / 停用应用 / 解冻冻结 | ✅ | `am force-stop` / `pm disable-user` / `pm suspend` |
| 组件级禁用（IFW） | ❌ | 需 Xposed/IFW |
| 按触发源的精细自启拦截 | ❌ | 需 hook |
| 唤醒锁/JobScheduler/Service 名级拦截 | ❌ | 需 hook |
| 按 App 权限拦截（剪贴板/传感器/包查询/亮度） | ❌ | 需 hook |

## 自动化 / 场景
| 项 | 状态 | 说明 |
|---|---|---|
| 锁屏延时清理 | ✅ | 息屏延时强停压名单 |
| 划卡即停 | 🟡 | 仅压名单范围；Thanox 更全局/按触发源 |
| 开机自动重放 | ✅ | BOOT/MY_PACKAGE_REPLACED 恢复规则 |
| 场景（灭屏/充电/前台App） | 🟡 | 简版触发；Thanox 情景更丰富 |
| 导入 / 导出 | ✅ | 压名单+设置+场景 JSON |
| 运行日志 | ✅ | 环形缓冲 |

## 其他
| 项 | 状态 | 说明 |
|---|---|---|
| 热更新（检查→系统下载→SHA→安装） | ✅ | gh-proxy + GitHub API 回退，系统 DownloadManager |
| 设置页（通用/功能开关/策略 分组） | 🟡 | 仍是我们的功能卡，未换 Thanox 分组 |
| 推送代收 / 隐私伪装 / 深度 hook 能力 | ❌ | 需 Xposed |

## 结论
- **功能对齐 ≈ 40–50%**；**主页面视觉相似 ≈ 70–80%**；**总体“复刻”≈ 50–60%**。
- 大量 Thanox 核心能力依赖 **Xposed 框架 hook**，本 App（Shizuku/root 命令）**架构上无法同等实现**。
- 后续原则：只把“可实现”的做成真功能；做不到的在 UI 明确标注“需 Xposed/不支持并禁用”，不再用空开关冒充。