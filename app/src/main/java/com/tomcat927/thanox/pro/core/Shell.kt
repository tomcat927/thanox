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

    fun exec(cmd: String): String {
        if (ShizukuManager.canExec()) {
            try {
                val p = rikka.shizuku.Shizuku.newProcess(arrayOf("sh", "-c", cmd), null, null)
                val out = BufferedReader(InputStreamReader(p.inputStream)).use { it.readText() }
                p.waitFor()
                return out.trim().ifBlank { "(无输出)" }
            } catch (_: Throwable) {
                // 回退 su
            }
        }
        return runSu(cmd)
    }

    fun hasRoot(): Boolean = runSu("id").contains("uid=0")
}
