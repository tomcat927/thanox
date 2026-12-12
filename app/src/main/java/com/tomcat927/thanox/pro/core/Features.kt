package com.tomcat927.thanox.pro.core

/**
 * 功能开关（复刻官方设置 ·「功能开关」子页）：每个首页功能可单独启用/禁用。
 * 默认全部启用；被禁用的功能名存于 Prefs，首页入口据此真正闸停（非假开关）。
 */
object Features {
    private const val KEY = "disabled_features"

    private fun disabled(): MutableSet<String> =
        Prefs.getStr(KEY, "").split("\n").filter { it.isNotBlank() }.toMutableSet()

    fun isEnabled(name: String): Boolean = name !in disabled()

    fun setEnabled(name: String, enabled: Boolean) {
        val d = disabled()
        if (enabled) d.remove(name) else d.add(name)
        Prefs.putStr(KEY, d.joinToString("\n"))
    }
}
