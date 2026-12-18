package com.tomcat927.thanox.pro.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tomcat927.thanox.pro.core.Prefs

/** 深色模式全局状态：跟随系统 / 浅色 / 深色。MainActivity 据此切换 MaterialTheme 配色。 */
object ThemeMode {
    const val KEY = "dark_theme_mode"
    var mode by mutableStateOf("system")

    fun load() {
        mode = Prefs.getStr(KEY, "system")
    }

    fun set(m: String) {
        mode = m
        Prefs.putStr(KEY, m)
    }

    fun label(m: String = mode): String = when (m) {
        "light" -> "浅色"
        "dark" -> "深色"
        else -> "跟随系统"
    }
}