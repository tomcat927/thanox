package com.tomcat927.thanox.pro.core

import android.content.Context
import android.net.Uri
import java.util.zip.ZipInputStream

/**
 * 从官方 Thanox 备份 ZIP（明文 SharedPreferences XML 名单）导入到本 App。
 * 官方「设置→数据→备份」导出的 zip 内含 *_pkgs.xml 等，可直接解析为包名集合。
 * 映射：bg_restrict→后台运行限制；clean_up_on_task_removed→任务清理；start_blocking→后台启动/自启拦截；
 *       blocked_wakelocks→唤醒锁（取 pkg 前缀）；op_reminding→权限提醒；screen_on_notification→通知亮屏；
 *       smart_freeze→智能冻结；app_lock→应用锁。
 * 不导入：情景规则(rules DB/DSL)、应用集(pkg_sets，格式另处理)、跨应用启动控制明细。
 */
object OfficialImport {
    private val pkgRe = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")

    private fun unescape(s: String): String = s
        .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&apos;", "'")

    private fun setValues(xml: String): List<String> {
        val out = ArrayList<String>()
        val re = Regex("<string>(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
        for (m in re.findAll(xml)) out.add(unescape(m.groupValues[1]).trim())
        return out
    }

    private fun pkgs(values: List<String>): Set<String> =
        values.filter { pkgRe.matches(it) && !it.startsWith("thanox.") && !it.contains(":") }.toSet()

    fun import(ctx: Context, uri: Uri): String {
        val entries = HashMap<String, String>()
        try {
            ctx.contentResolver.openInputStream(uri)?.use { ins ->
                ZipInputStream(ins).use { zis ->
                    var e = zis.nextEntry
                    while (e != null) {
                        val name = e.name.substringAfterLast('/')
                        if (name.endsWith(".xml")) entries[name] = String(zis.readBytes(), Charsets.UTF_8)
                        e = zis.nextEntry
                    }
                }
            }
        } catch (t: Throwable) {
            return "解析失败：${t.message}"
        }

        val sb = StringBuilder()
        fun file(name: String): List<String> = entries[name]?.let { setValues(it) } ?: emptyList()

        val bg = pkgs(file("bg_restrict_pkgs.xml"))
        if (bg.isNotEmpty()) { Rules.setFileList("/data/system/thanox/bg_restrict", bg); sb.append("后台限制 ${bg.size}；") }

        val tclean = pkgs(file("clean_up_on_task_removed_pkgs.xml"))
        if (tclean.isNotEmpty()) { Prefs.setTaskClean(tclean); sb.append("任务清理 ${tclean.size}；") }

        val start = pkgs(file("start_blocking_pkgs.xml"))
        if (start.isNotEmpty()) { Rules.setBootBlocked(start); sb.append("自启拦截 ${start.size}；") }

        val wl = file("blocked_wakelocks.xml").mapNotNull {
            val p = it.substringBefore("-")
            if (pkgRe.matches(p)) p else null
        }.toSet()
        if (wl.isNotEmpty()) { Rules.setFileList("/data/system/thanox/wakelock_block", wl); sb.append("唤醒锁 ${wl.size}；") }

        val perm = pkgs(file("op_reminding_pkgs.xml"))
        if (perm.isNotEmpty()) { Rules.setFileList("/data/system/thanox/perm_notify", perm); sb.append("权限提醒 ${perm.size}；") }

        val nw = pkgs(file("screen_on_notification_pkgs.xml"))
        if (nw.isNotEmpty()) { Rules.setFileList("/data/system/thanox/notif_wake_apps", nw); sb.append("通知亮屏 ${nw.size}；") }

        val fz = pkgs(file("smart_freeze_pkgs.xml"))
        if (fz.isNotEmpty()) {
            for (p in fz) AppOps.suspendApp(p)
            val f = Prefs.freeze(); f.addAll(fz); Prefs.setFreeze(f); sb.append("冻结 ${fz.size}；")
        }

        val lock = pkgs(file("app_lock_pkgs.xml"))
        if (lock.isNotEmpty()) {
            val l = Prefs.applockLocal(); l.addAll(lock); Prefs.setApplockLocal(l)
            Rules.setFileList("/data/system/thanox/applock_block", lock)
            sb.append("应用锁 ${lock.size}；")
        }

        val msg = sb.toString().ifBlank { "未发现可导入名单（备份为空或不含对应文件）" }
        Stats.log("导入官方备份：$msg")
        return msg
    }
}