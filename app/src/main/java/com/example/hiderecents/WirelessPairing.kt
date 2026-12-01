package com.example.hiderecents

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * 无线调试配对的共享状态（供 UI 读取）。真正的配对/通知逻辑在 [WirelessPairingService]。
 */
object WirelessPairing {

    @Volatile var connected = false
        private set
    @Volatile var endpoint = ""
        private set
    @Volatile var status = ""
        private set

    /** UI 回调（主线程）。 */
    var onChanged: (() -> Unit)? = null

    private val main = Handler(Looper.getMainLooper())

    fun setConnected(value: Boolean) {
        connected = value
        if (!value) endpoint = ""
        notifyChanged()
    }

    fun setEndpoint(value: String) {
        endpoint = value
        notifyChanged()
    }

    fun setStatus(value: String) {
        status = value
        notifyChanged()
    }

    fun reset() {
        connected = false
        endpoint = ""
        status = ""
        notifyChanged()
    }

    private fun notifyChanged() {
        main.post { onChanged?.invoke() }
    }

    /** 启动一次无线调试配对流程：起前台配对服务（搜索+通知）并跳到开发者选项。 */
    fun launch(context: Context) {
        runCatching {
            ContextCompat.startForegroundService(context, WirelessPairingService.startIntent(context))
        }
        runCatching {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
        }
    }
}
