/*
 * (C) Copyright 2022 Thanox
 * Licensed under the Apache License, Version 2.0.
 *
 * P0 移植修改：上游该项使用 com.topjohnwu.superuser.fallback.Shell（来自其私有
 * libsu fork），公开的 libsu 6.0.0 core 不含 fallback 包。这里改为统一走 libsu
 * 默认 Shell.cmd()；若配置了 customSuCommand，仅打印告警后回退默认实现。
 */
package now.fortuitous.thanos.service

import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.annotation.Keep
import com.elvishew.xlog.XLog
import com.topjohnwu.superuser.Shell
import github.tornaco.android.thanos.core.app.ThanosManagerNative
import github.tornaco.android.thanos.core.su.ISu
import github.tornaco.android.thanos.core.su.SuRes


@Keep
class SuSupportService : Service() {
    companion object {
        init {
            XLog.w("Init shell")
            Shell.enableVerboseLogging = true
            Shell.setDefaultBuilder(
                Shell.Builder.create()
                    .setFlags(Shell.FLAG_REDIRECT_STDERR or Shell.FLAG_MOUNT_MASTER)
                    .setTimeout(10)
            )
        }
    }

    override fun onBind(intent: Intent?): IBinder {
        return object : ISu.Stub() {
            override fun exe(command: Array<out String>): SuRes {
                val customCommand: String? = ThanosManagerNative
                    .getDefault()
                    .profileManager
                    .customSuCommand
                if (!customCommand.isNullOrEmpty()) {
                    // 公开 libsu 6.0.0 不支持自定义 su 命令的 Shell 实例，回退默认实现。
                    XLog.w(
                        "Custom su command configured but unsupported in this port, fallback to default: %s",
                        customCommand
                    )
                }
                XLog.w("Execute shell with default command")
                return Shell.cmd(*command)
                    .exec().apply {
                        XLog.w("Shell res: out: ${this.out} err: ${this.err}")
                    }.toSuRes()
            }
        }
    }
}

fun Shell.Result.toSuRes() = SuRes(this.out, this.err, this.code)
