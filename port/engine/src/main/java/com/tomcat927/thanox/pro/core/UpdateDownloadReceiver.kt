package com.tomcat927.thanox.pro.core

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** 系统下载完成广播（下载器完成时触发校验落盘；与前台轮询兜底互补）。 */
class UpdateDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
        val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1)
        val app = context.applicationContext
        if (!UpdateDownloadManager.isTracked(app, id)) return
        Thread { UpdateDownloadManager.processCompleted(app, id) }.start()
    }
}