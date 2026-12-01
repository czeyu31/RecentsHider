package com.example.hiderecents

import android.content.Context
import android.os.Build
import android.util.Log

/** HyperOS game animation speed property, changed only through an authorized shell channel. */
object GameAnimationSpeed {
    private const val TAG = "GameAnimationSpeed"
    private const val PROPERTY = "debug.game.video.speed"
    private const val PREF_ENABLED = "game_animation_speed_enabled"
    private const val PREF_ORIGINAL = "game_animation_speed_original_value"
    private const val PREF_HAS_ORIGINAL = "game_animation_speed_has_original"

    @Volatile private var operationRunning = false

    fun isSupported(): Boolean {
        val brand = Build.BRAND.orEmpty()
        val manufacturer = Build.MANUFACTURER.orEmpty()
        return brand.contains("xiaomi", ignoreCase = true) ||
            brand.contains("redmi", ignoreCase = true) ||
            manufacturer.contains("xiaomi", ignoreCase = true)
    }

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(PREF_ENABLED, false)

    /** Runs on a worker thread. Returns a user-facing result. */
    fun setEnabled(context: Context, enabled: Boolean): String {
        if (!isSupported()) return "仅支持小米/Redmi HyperOS 设备"
        if (!ShizukuShell.permissionGranted()) return "需要先获得 Shizuku shell 授权"
        synchronized(this) {
            if (operationRunning) return "正在应用，请稍候"
            operationRunning = true
        }
        return try {
            if (enabled) enable(context) else disable(context)
        } finally {
            synchronized(this) { operationRunning = false }
        }
    }

    /** Re-applies the requested state after Shizuku becomes available, including after reboot. */
    fun ensureApplied(context: Context) {
        if (!isEnabled(context) || !isSupported() || !ShizukuShell.permissionGranted()) return
        Thread {
            val current = readProperty()
            if (current != "true") {
                val result = setProperty("true")
                if (result) Log.i(TAG, "Re-applied game animation speed after startup")
                else Log.w(TAG, "Unable to re-apply game animation speed")
            }
        }.start()
    }

    private fun enable(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(PREF_HAS_ORIGINAL, false)) {
            val (ok, original) = ShizukuShell.exec("getprop $PROPERTY")
            if (!ok) return "读取系统动画属性失败，请检查 Shizuku 授权"
            prefs.edit()
                .putString(PREF_ORIGINAL, original.trim())
                .putBoolean(PREF_HAS_ORIGINAL, true)
                .apply()
        }
        if (!setProperty("true")) return "设置失败：当前 shell 通道可能不允许修改该属性"
        val actual = readProperty()
        if (actual != "true") return "系统未接受该设置，当前设备可能不支持"
        prefs.edit().putBoolean(PREF_ENABLED, true).apply()
        return "已开启游戏动画三倍速（系统属性）"
    }

    private fun disable(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val restore = if (prefs.getBoolean(PREF_HAS_ORIGINAL, false)) {
            prefs.getString(PREF_ORIGINAL, "false") ?: "false"
        } else {
            "false"
        }
        if (!setProperty(restore)) return "恢复失败：当前 shell 通道可能不允许修改该属性"
        val actual = readProperty()
        if (actual != restore) return "系统未确认恢复原值，请重新获取 Shizuku 授权后再试"
        prefs.edit()
            .putBoolean(PREF_ENABLED, false)
            .remove(PREF_ORIGINAL)
            .putBoolean(PREF_HAS_ORIGINAL, false)
            .apply()
        return "已关闭并恢复开启前的动画属性"
    }

    private fun readProperty(): String? {
        val (ok, out) = ShizukuShell.exec("getprop $PROPERTY")
        return if (ok) out.trim() else null
    }

    private fun setProperty(value: String): Boolean {
        // The value comes from the property read by getprop or the fixed true/false values.
        val safe = value.replace("'", "'\\''")
        return ShizukuShell.exec("setprop $PROPERTY '$safe' && test \"$(getprop $PROPERTY)\" = '$safe'").first
    }

    private const val PREFS = "hide_recents_prefs"
}
