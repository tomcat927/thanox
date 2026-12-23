/*
 * (C) Copyright 2022 Thanox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */

package now.fortuitous.thanos.p1

/**
 * P1：与 system_server 中已激活的 Thanox Xposed 引擎（XposedServer）通信的极简客户端。
 *
 * 复用根 app（com.tomcat927.thanox.pro）的 binder 魔数通道：对 ServiceManager 的 "activity"
 * binder 发送 `MAGIC_INT` transact，payload = "$seq|$op|$arg"，reply.readString() 返回
 * "$seq\n<body>"（首行 seq 用于匹配，余下为 body）。该通道不校验调用方包名，因此官方 UI 壳
 * 可直接复用已激活模块提供的通道，无需把引擎搬进本工程。
 *
 * 依赖：进程需已调用 HiddenApiBypass.addHiddenApiExemptions("") 以便反射访问隐藏的
 * ServiceManager.getService（ThanosApp.onCreate 已处理）。
 *
 * Modified by CoSpace on 2026-12-23.
 */
object XposedClient {
    // 与 XposedServer.MAGIC_INT 保持一致（0x54484E58）。
    private const val MAGIC_INT = 0x54484E58
    private var next = 0L

    /** 发送一个 op，返回 body 字符串；通道不可用/失败返回 null。 */
    fun request(op: String, arg: String = ""): String? {
        val n = synchronized(this) { next++; next }
        val now = try {
            System.currentTimeMillis()
        } catch (_: Throwable) {
            0L
        }
        val seq = now * 64L + (n and 63L)
        val seqStr = seq.toString()
        val payload = "$seqStr|$op|$arg"
        val r = binderRequest(payload) ?: return null
        return if (r.startsWith("$seqStr\n")) r.substring(seqStr.length + 1) else r
    }

    private fun binderRequest(payload: String): String? {
        return try {
            val sm = Class.forName("android.os.ServiceManager")
            val getService = sm.getMethod("getService", String::class.java)
            val ib = getService.invoke(null, "activity") as? android.os.IBinder ?: return null
            val data = android.os.Parcel.obtain()
            val reply = android.os.Parcel.obtain()
            try {
                data.writeString(payload)
                if (!ib.transact(MAGIC_INT, data, reply, 0)) return null
                reply.readString()
            } finally {
                try {
                    reply.recycle()
                } catch (_: Throwable) {
                }
                try {
                    data.recycle()
                } catch (_: Throwable) {
                }
            }
        } catch (_: Throwable) {
            null
        }
    }
}
