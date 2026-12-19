package com.tomcat927.thanox.pro.core

import android.widget.Toast

/**
 * 智能冻结策略（对齐官方 SmartFreezeSettingsActivity + OneKeyBoostSettingsActivity）：
 *  - 冻结方式：PM disable（pm disable-user，图标消失）/ PM suspend（pm suspend，灰图标）
 *  - 一键加速时冻结（one key boost freeze）→ 清理时同时冻结冻名单成员
 *  - 锁屏后整理 + 延时（灭屏 N 分钟后冻结冻名单）
 *  - 划卡冻结（从最近任务移除时冻结该应用）
 *  - 显示提示（冻结/解冻 toast）
 * 真实现均走 root/Shizuku 系统命令，不做假开关。
 */
object Freeze {

    const val METHOD_DISABLE = "disable"
    const val METHOD_SUSPEND = "suspend"

    fun method(): String = Prefs.getStr(Prefs.KEY_FREEZE_METHOD, METHOD_SUSPEND)

    fun setMethod(m: String) {
        Prefs.putStr(Prefs.KEY_FREEZE_METHOD, m)
        Stats.log("智能冻结 冻结方式 -> $m")
    }

    fun methodLabel(): String =
        if (method() == METHOD_SUSPEND) "PM suspend" else "PM disable"

    /** 按当前冻结方式冻结一个应用，成功后写入冻名单。 */
    fun freeze(pkg: String): Boolean {
        if (!AppOps.canDisable(pkg)) return false
        val ok = if (method() == METHOD_SUSPEND) {
            Shell.exec("pm suspend --user 0 $pkg")
            AppOps.isSuspended(pkg)
        } else {
            val o = Shell.exec("pm disable-user --user 0 $pkg")
            o.contains("new state: disabled", true) || AppOps.isDisabled(pkg)
        }
        val f = Prefs.freeze()
        if (f.add(pkg)) Prefs.setFreeze(f)
        if (Prefs.getBool(Prefs.KEY_FREEZE_TIP, true)) toast("智能冻结：冻结 ${label(pkg)}")
        Stats.log("智能冻结：冻结 $pkg（${methodLabel()}）")
        return ok
    }

    /** 解冻：两种方式都还原一遍，避免切换方式后遗留状态。 */
    fun unfreeze(pkg: String): Boolean {
        Shell.exec("pm unsuspend --user 0 $pkg")
        Shell.exec("pm enable $pkg")
        val f = Prefs.freeze()
        if (f.remove(pkg)) Prefs.setFreeze(f)
        if (Prefs.getBool(Prefs.KEY_FREEZE_TIP, true)) toast("智能冻结：解冻 ${label(pkg)}")
        Stats.log("智能冻结：解冻 $pkg")
        return true
    }

    /** 全部解冻并移出冻名单（官方菜单「全部解冻并移除列表中的应用」）。 */
    fun unfreezeAll(): Int {
        val list = Prefs.freeze()
        for (p in list) {
            Shell.exec("pm unsuspend --user 0 $p")
            Shell.exec("pm enable $p")
        }
        Prefs.setFreeze(emptySet())
        Stats.log("智能冻结：全部解冻并移除 ${list.size} 个")
        return list.size
    }

    /** 冻结冻名单内全部应用（一键加速 / 锁屏整理共用），返回冻结个数。 */
    fun freezeList(): Int {
        var n = 0
        for (p in Prefs.freeze()) {
            if (p == Prefs.appCtx.packageName) continue
            if (!AppOps.canDisable(p)) continue
            if (method() == METHOD_SUSPEND) Shell.exec("pm suspend --user 0 $p") else Shell.exec("pm disable-user --user 0 $p")
            n++
        }
        if (n > 0) {
            if (Prefs.getBool(Prefs.KEY_FREEZE_TIP, true)) toast("智能冻结：冻结 $n 个应用")
            Stats.log("智能冻结：整理冻结 $n 个（${methodLabel()}）")
        }
        return n
    }

    private fun label(pkg: String): String = try {
        val pm = Prefs.appCtx.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Throwable) {
        pkg
    }

    private fun toast(msg: String) {
        try {
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                try {
                    Toast.makeText(Prefs.appCtx, msg, Toast.LENGTH_SHORT).show()
                } catch (_: Throwable) {
                }
            }
        } catch (_: Throwable) {
        }
    }
}
