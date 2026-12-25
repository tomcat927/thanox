package com.tomcat927.thanox.pro.core

/**
 * `/data/system/thanox_x` 名单文件的纯 Xposed 读写封装（fileread/filewrite/fileappend/filedel）。
 * 供 UI 层替代 Shell.exec grep/echo/sed 等。
 */
object XposedFiles {
    private const val DIR = "/data/system/thanox_x/"

    fun path(name: String): String = DIR + name

    fun read(name: String): String =
        try { Xposed.request(Prefs.appCtx, "fileread", path(name)) ?: "" } catch (_: Throwable) { "" }

    fun lines(name: String): Set<String> =
        read(name).lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toSet()

    fun writeLines(name: String, lines: Collection<String>) {
        val body = lines.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("\n")
        try { Xposed.request(Prefs.appCtx, "filewrite", path(name) + "|" + body) } catch (_: Throwable) { }
    }

    fun contains(name: String, value: String): Boolean = lines(name).contains(value)

    fun add(name: String, value: String) {
        try { Xposed.request(Prefs.appCtx, "fileappend", path(name) + "|" + value) } catch (_: Throwable) { }
    }

    fun remove(name: String, value: String) {
        val s = lines(name)
        if (!s.contains(value)) return
        writeLines(name, s - value)
    }

    fun setMembership(name: String, value: String, on: Boolean) {
        if (on) add(name, value) else remove(name, value)
    }

    fun clear(name: String) {
        writeLines(name, emptyList())
    }

    fun delete(name: String) {
        try { Xposed.request(Prefs.appCtx, "filedel", path(name)) } catch (_: Throwable) { }
    }
}