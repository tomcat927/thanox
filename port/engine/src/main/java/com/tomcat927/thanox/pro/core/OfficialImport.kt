package com.tomcat927.thanox.pro.core

import android.content.Context
import android.net.Uri
import org.json.JSONObject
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
        val prot = try { AppOps.systemProtected(ctx) } catch (_: Throwable) { setOf(ctx.packageName) }
        fun file(name: String): List<String> = entries[name]?.let { setValues(it) } ?: emptyList()

        val bg = pkgs(file("bg_restrict_pkgs.xml")) - prot
        if (bg.isNotEmpty()) { Rules.setFileList("/data/system/thanox_x/bg_restrict", bg); sb.append("后台限制 ${bg.size}；") }

        val tclean = pkgs(file("clean_up_on_task_removed_pkgs.xml")) - prot
        if (tclean.isNotEmpty()) { Prefs.setTaskClean(tclean); sb.append("任务清理 ${tclean.size}；") }

        val start = pkgs(file("start_blocking_pkgs.xml")) - prot
        if (start.isNotEmpty()) { Rules.setBootBlocked(start); sb.append("自启拦截 ${start.size}；") }

        // 官方「blocked_wakelocks」条目形如 `pkg-tag`（含 tag）或 `pkg`；保留 tag 细粒度
        val wl = file("blocked_wakelocks.xml").mapNotNull {
            val p = it.substringBefore("-")
            if (!pkgRe.matches(p)) return@mapNotNull null
            if (it.contains("-")) "$p#${it.substringAfter("-")}" else p
        }.toSet() - prot
        if (wl.isNotEmpty()) {
            Rules.setFileList("/data/system/thanox_x/wakelock_block", wl)
            sb.append("唤醒锁 ${wl.size}；")
        }

        val perm = pkgs(file("op_reminding_pkgs.xml")) - prot
        if (perm.isNotEmpty()) { Rules.setFileList("/data/system/thanox_x/perm_notify", perm); sb.append("权限提醒 ${perm.size}；") }

        val nw = pkgs(file("screen_on_notification_pkgs.xml")) - prot
        if (nw.isNotEmpty()) { Rules.setFileList("/data/system/thanox_x/notif_wake_apps", nw); sb.append("通知亮屏 ${nw.size}；") }

        val fz = pkgs(file("smart_freeze_pkgs.xml")) - prot
        if (fz.isNotEmpty()) {
            for (p in fz) AppOps.suspendApp(p)
            val f = Prefs.freeze(); f.addAll(fz); Prefs.setFreeze(f); sb.append("冻结 ${fz.size}；")
        }

        val lock = pkgs(file("app_lock_pkgs.xml")) - prot
        if (lock.isNotEmpty()) {
            val l = Prefs.applockLocal(); l.addAll(lock); Prefs.setApplockLocal(l)
            Rules.setFileList("/data/system/thanox_x/applock_block", lock)
            sb.append("应用锁 ${lock.size}；")
        }

        // 总开关/策略(thanos.xml)：功能开关与后台运行策略
        val th = entries["thanos.xml"] ?: ""
        val kv = HashMap<String, String>()
        for (m in Regex("<setting [^>]*name=\"([^\"]+)\" value=\"([^\"]*)\"").findAll(th)) kv[m.groupValues[1]] = unescape(m.groupValues[2])
        if (kv.isNotEmpty()) {
            fun b(k: String, def: Boolean): Boolean = kv[k]?.equals("true", ignoreCase = true) ?: def
            if (kv.containsKey("PREF_CLEAN_UP_ON_TASK_REMOVED")) Prefs.putBool(Prefs.KEY_SWIPE_ENABLED, b("PREF_CLEAN_UP_ON_TASK_REMOVED", false))
            Prefs.putBool(Prefs.KEY_RUN_KEEP_FG, b("PREF_BG_TASK_CLEAN_UP_SKIP_FOREGROUND", true))
            Prefs.putBool(Prefs.KEY_RUN_KEEP_NOTIF, b("PREF_BG_TASK_CLEAN_UP_SKIP_NOTIFICATION", false))
            Prefs.putBool(Prefs.KEY_RUN_KEEP_RECENT, b("PREF_BG_TASK_CLEAN_UP_SKIP_WHEN_HAS_RECENT_TASK", false))
            Prefs.putBool(Prefs.KEY_RUN_KEEP_AUDIO, b("PREF_BG_TASK_CLEAN_UP_SKIP_AUDIO_FOCUSED", false))
            Prefs.putBool(Prefs.KEY_GLOBAL_WHITELIST, b("PREF_PROTECTED_WHITE_LIST_ENABLED", true))
            Prefs.putBool(Prefs.KEY_AUTO_CONFIG, b("PREF_AUTO_CONFIG_NEW_INSTALLED_APPS_ENABLED", false))
            Prefs.putBool(Prefs.KEY_RUN_SHOW_NOTIF, b("PREF_SHOW_BG_RESTRICT_APPS_NOTIFICATION_ENABLED", false))
            kv["PREF_BG_TASK_CLEAN_UP_DELAY_MILLS"]?.toLongOrNull()?.let { Prefs.putInt(Prefs.KEY_LOCK_DELAY, (it / 60000).toInt().coerceIn(1, 120)) }
            Features.setEnabled("后台启动", b("PREF_START_BLOCKER_ENABLED", true))
            Features.setEnabled("后台运行限制", b("PREF_BG_RESTRICT_ENABLED", true))
            Features.setEnabled("唤醒锁拦截", b("PREF_WAKELOCK_BLOCKER_ENABLED", true))
            WakeLocks.setEnabled(b("PREF_WAKELOCK_BLOCKER_ENABLED", true))
            sb.append("设置同步；")
        }

        // 应用集(pkg_sets_2.xml)：JSON 文本，跳过 isPrebuilt，导入自定义分组
        val setsXml = entries["pkg_sets_2.xml"]
        if (setsXml != null) {
            val existing = AppSets.load()
            var added = 0
            for (v in setValues(setsXml)) {
                try {
                    val o = JSONObject(v)
                    if (o.optBoolean("isPrebuilt", false)) continue
                    val label = o.optString("label", "")
                    if (label.isBlank() || existing.any { it.name == label }) continue
                    val pk = HashSet<String>()
                    val pl = o.optJSONArray("pkgList")
                    if (pl != null) for (i in 0 until pl.length()) {
                        val p = pl.optJSONObject(i)?.optString("pkgName") ?: continue
                        if (p.isNotBlank()) pk.add(p)
                    }
                    if (pk.isNotEmpty()) { existing.add(AppSet(label, pk)); added++ }
                } catch (_: Throwable) {
                }
            }
            if (added > 0) { AppSets.save(existing); sb.append("应用集 $added；") }
        }

        val msg = sb.toString().ifBlank { "未发现可导入名单（备份为空或不含对应文件）" }
        Stats.log("导入官方备份：$msg")
        return msg
    }
}