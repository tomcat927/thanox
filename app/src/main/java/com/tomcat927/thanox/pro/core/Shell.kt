package com.tomcat927.thanox.pro.core

import java.io.BufferedReader
import java.io.InputStreamReader

/** 以 root 执行 shell 命令（su -c）。 */
object Shell {
    fun runSu(cmd: String): String {
        return try {
            val p = ProcessBuilder("su", "-c", cmd)
                .redirectErrorStream(true)
                .start()
            val out = BufferedReader(InputStreamReader(p.inputStream)).use { it.readText() }
            p.waitFor()
            out.trim().ifBlank { "(无输出)" }
        } catch (t: Throwable) {
            "错误: ${t.message}"
        }
    }

    /** 是否有 root。 */
    fun hasRoot(): Boolean = runSu("id").contains("uid=0")
}
