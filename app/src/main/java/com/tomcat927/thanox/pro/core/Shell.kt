package com.tomcat927.thanox.pro.core

import java.io.BufferedReader
import java.io.InputStreamReader

/** 命令执行：优先 Shizuku(shell)，回退 su(root)。 */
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
}
