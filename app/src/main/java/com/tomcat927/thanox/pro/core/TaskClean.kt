package com.tomcat927.thanox.pro.core

/**
 * 任务清理设置（对齐官方 CleanTaskRemovalSettingsActivity）：
 * 划卡强停时按策略跳过特定应用：
 *  - 跳过有通知的应用（有未读通知）
 *  - 跳过正在播放音频的应用（isMusicActive + media_session）
 *  - 跳过提供 VPN 服务的应用（dumpsys connectivity 中 VPN NetworkAgentInfo 的 OwnerUid → 包名）
 */
object TaskClean {

    const val KEY_SKIP_NOTIF = "clean_skip_notif"
    const val KEY_SKIP_AUDIO = "clean_skip_audio"
    const val KEY_SKIP_VPN = "clean_skip_vpn"

    fun skipNotif(): Boolean = Prefs.getBool(KEY_SKIP_NOTIF, false)
    fun skipAudio(): Boolean = Prefs.getBool(KEY_SKIP_AUDIO, false)
    fun skipVpn(): Boolean = Prefs.getBool(KEY_SKIP_VPN, false)

    /** 有通知的应用（dumpsys notification 中 pkg=）。 */
    fun notifApps(): Set<String> = try {
        Regex("pkg=([A-Za-z0-9_.]+)")
            .findAll((Xposed.dumpsys("notification", "--noredact") ?: Shell.exec("dumpsys notification --noredact")))
            .map { it.groupValues[1] }.toSet()
    } catch (_: Throwable) { emptySet() }

    /** 正在播放音频的应用（需 isMusicActive 为真，再取 media_session 的 packages=）。 */
    fun audioApps(): Set<String> = try {
        val music = Prefs.appCtx.getSystemService(android.media.AudioManager::class.java)?.isMusicActive == true
        if (!music) emptySet() else
            Regex("packages=([A-Za-z0-9_.]+)")
                .findAll((Xposed.dumpsys("media_session") ?: Shell.exec("dumpsys media_session")))
                .map { it.groupValues[1] }.toSet()
    } catch (_: Throwable) { emptySet() }

    /** 正在提供 VPN 服务的应用：dumpsys connectivity 里 VPN 网络行的 OwnerUid / AdminUids。 */
    fun vpnApps(): Set<String> = try {
        val out = (Xposed.dumpsys("connectivity") ?: Shell.exec("dumpsys connectivity"))
        val uids = HashSet<Int>()
        for (line in out.lineSequence()) {
            if (!line.contains("ni{VPN") && !line.contains("Transports: VPN")) continue
            Regex("OwnerUid: (\\d+)").findAll(line).forEach { uids.add(it.groupValues[1].toInt()) }
            Regex("AdminUids: \\[([0-9, ]+)\\]").find(line)?.groupValues?.get(1)
                ?.split(",")?.mapNotNull { it.trim().toIntOrNull() }?.forEach { uids.add(it) }
        }
        // uid → 包名 通过 pm list packages -U
        val map = HashMap<Int, String>()
        val mapRaw = (Xposed.packages("uid") ?: Shell.exec("pm list packages -U"))
        for (ln in mapRaw.lineSequence()) {
            val t = ln.trim().split(Regex("\\s+"))
            if (t.size >= 2) t[1].toIntOrNull()?.let { map.putIfAbsent(it, t[0]) }
        }
        uids.mapNotNull { map[it] }.toSet()
    } catch (_: Throwable) { emptySet() }

    /** 划卡强停时：根据三个开关计算应跳过的集合。 */
    fun skipped(): Set<String> {
        val s = HashSet<String>()
        if (skipNotif()) s.addAll(notifApps())
        if (skipAudio()) s.addAll(audioApps())
        if (skipVpn()) s.addAll(vpnApps())
        return s
    }
}
