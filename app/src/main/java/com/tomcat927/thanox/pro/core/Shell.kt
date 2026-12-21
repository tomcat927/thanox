package com.tomcat927.thanox.pro.core

import java.io.BufferedReader
import java.io.InputStreamReader

/** 命令执行（Shizuku/shell → su）。注意：当前版本未接入实际执行路径，仅保留备用；实际后端为 system_server 的 Xposed 模块。 */
object Shell {

    fun runSu(cmd: String): String = try {
        val p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
        val out = BufferedReader(InputStreamReader(p.inputStream)).use { it.readText() }
        p.waitFor()
        out.trim().ifBlank { "(无输出)" }
    } catch (t: Throwable) {
        "错误(su): ${t.message}"
    }

    /** 通过反射调用 Shizuku.newProcess（该 API 在不同版本可见性不同）。 */
    private fun runShizuku(cmd: String): String {
        val cls = Class.forName("rikka.shizuku.Shizuku")
        val m = cls.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        )
        m.isAccessible = true
        val proc = m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
        val out = BufferedReader(InputStreamReader(proc.inputStream)).use { it.readText() }
        proc.waitFor()
        return out.trim().ifBlank { "(无输出)" }
    }

    fun exec(cmd: String): String {
        if (ShizukuManager.canExec()) {
            try {
                return runShizuku(cmd)
            } catch (_: Throwable) {
                // 回退 su
            }
        }
        return runSu(cmd)
    }

    fun hasRoot(): Boolean = runSu("id").contains("uid=0")

    /** 需要特权的命令（当前未接入执行路径）：优先 Shizuku(shell/root)，遇权限类错误回退 su。 */
    fun execPriv(cmd: String): String {
        val a = try { exec(cmd) } catch (_: Throwable) { "" }
        val denied = a.contains("not permitted", true) || a.contains("denied", true) ||
                a.contains("Operation not allowed", true) || a.contains("错误(su)")
        return if (denied) {
            try { runSu(cmd) } catch (_: Throwable) { a }
        } else a
    }
}
