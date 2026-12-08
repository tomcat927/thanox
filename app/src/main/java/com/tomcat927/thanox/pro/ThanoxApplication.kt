package com.tomcat927.thanox.pro

import android.app.Application
import com.tomcat927.thanox.pro.core.Prefs

class ThanoxApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
    }
}
