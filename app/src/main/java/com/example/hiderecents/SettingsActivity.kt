package com.example.hiderecents

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.hiderecents.rc.AdbBridge
import com.example.hiderecents.ui.screens.SettingsScreen
import com.example.hiderecents.ui.theme.AppTheme
import com.example.hiderecents.ui.theme.DshTheme
import com.example.hiderecents.ui.theme.applyDshSystemBars
import rikka.shizuku.Shizuku

/** 设置（独立整页）。从首页/工具箱的「设置」进入。 */
class SettingsActivity : DshActivity() {

    private lateinit var prefs: SharedPreferences

    private var appTheme by mutableStateOf(AppTheme.SYSTEM)
    private var keepAlive by mutableStateOf(false)
    private var statusNotification by mutableStateOf(false)
    private var excludeFromRecents by mutableStateOf(false)
    private var hiddenCount by mutableStateOf(0)
    private var hideGuard by mutableStateOf(true)
    private var connMethod by mutableStateOf("shizuku")
    private var shizukuReady by mutableStateOf(false)
    private var wirelessConnected by mutableStateOf(false)
    private var gameAnimationSpeed by mutableStateOf(false)
    private var gameAnimationSupported by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("hide_recents_prefs", Context.MODE_PRIVATE)
        appTheme = AppTheme.fromPref(prefs.getString("ui_theme", null))
        applyDshSystemBars(appTheme)
        readPrefs()
        refreshLive()

        setContent {
            DshTheme(theme = appTheme) {
                Box(Modifier.fillMaxSize()) {
                    SettingsScreen(
                        theme = appTheme,
                        keepAlive = keepAlive,
                        statusNotification = statusNotification,
                        excludeFromRecents = excludeFromRecents,
                        hiddenCount = hiddenCount,
                        hideGuard = hideGuard,
                        connMethod = connMethod,
                        shizukuReady = shizukuReady,
                        wirelessConnected = wirelessConnected,
                        gameAnimationSpeed = gameAnimationSpeed,
                        gameAnimationSupported = gameAnimationSupported,
                        onToggleGameAnimationSpeed = { applyGameAnimationSpeed(it) },
                        onBack = { close() },
                        onThemeChange = { setTheme(it) },
                        onToggleKeepAlive = { applyKeepAlive(it) },
                        onToggleNotification = { applyStatusNotification(it) },
                        onToggleExclude = { applyExcludeFromRecents(it) },
                        onHideGuardChange = { applyHideGuard(it) },
                        onConnMethodChange = {
                            connMethod = it
                            prefs.edit().putString("conn_method", it).apply()
                        },
                        onShizukuAction = { requestShizuku() },
                        onWirelessAction = { WirelessPairing.launch(this@SettingsActivity) },
                        onReplayOnboarding = {
                            prefs.edit().putBoolean("onboarding_done", false).apply()
                            startActivity(Intent(this@SettingsActivity, OnboardingActivity::class.java))
                        },
                    )
                }
            }
        }
    }

    private fun readPrefs() {
        keepAlive = prefs.getBoolean("keep_alive_enabled", false)
        statusNotification = prefs.getBoolean("show_status_notification", false)
        excludeFromRecents = prefs.getBoolean("hide_from_recents", false)
        hiddenCount = prefs.getStringSet("hidden_apps", emptySet())?.size ?: 0
        hideGuard = prefs.getBoolean("hide_guard_enabled", true)
        connMethod = prefs.getString("conn_method", "shizuku") ?: "shizuku"
    }

    private fun refreshLive() {
        shizukuReady = ShizukuShell.permissionGranted()
        wirelessConnected = AdbBridge.connected || WirelessPairing.connected
        gameAnimationSpeed = GameAnimationSpeed.isEnabled(this)
        gameAnimationSupported = GameAnimationSpeed.isSupported()
    }

    private fun applyGameAnimationSpeed(value: Boolean) {
        if (!gameAnimationSupported) {
            Toast.makeText(this, "仅支持小米/Redmi HyperOS 设备", Toast.LENGTH_SHORT).show()
            return
        }
        Thread {
            val result = GameAnimationSpeed.setEnabled(this, value)
            runOnUiThread {
                if (value && result.startsWith("已开启")) {
                    gameAnimationSpeed = true
                } else if (!value && result.startsWith("已关闭")) {
                    gameAnimationSpeed = false
                } else {
                    gameAnimationSpeed = GameAnimationSpeed.isEnabled(this)
                }
                Toast.makeText(this, result, Toast.LENGTH_SHORT).show()
            }
        }.start()
    }

    private fun setTheme(theme: AppTheme) {
        prefs.edit().putString("ui_theme", theme.prefValue).apply()
        appTheme = theme
        applyDshSystemBars(theme)
    }

    private fun applyKeepAlive(value: Boolean) {
        if (value && !KeepAliveGuard.allSatisfied(this)) {
            keepAlive = false
            prefs.edit().putBoolean("keep_alive_enabled", false).apply()
            Toast.makeText(this, "请先回首页完成电池优化与自启动设置", Toast.LENGTH_SHORT).show()
            return
        }
        prefs.edit().putBoolean("keep_alive_enabled", value).apply()
        keepAlive = value
        if (value) KeepAliveService.start(this) else KeepAliveService.stop(this)
        StatusCenter.refresh(this)
        Toast.makeText(this, if (value) "已开启后台保活" else "已关闭后台保活", Toast.LENGTH_SHORT).show()
    }

    private fun applyStatusNotification(value: Boolean) {
        prefs.edit().putBoolean("show_status_notification", value).apply()
        statusNotification = value
        StatusCenter.refresh(this)
        Toast.makeText(this, if (value) "已开启状态通知" else "已关闭状态通知", Toast.LENGTH_SHORT).show()
    }

    private fun applyExcludeFromRecents(value: Boolean) {
        prefs.edit().putBoolean("hide_from_recents", value).apply()
        excludeFromRecents = value
        try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            for (task in am.appTasks) {
                if (task.taskInfo.topActivity?.packageName == packageName) {
                    task.setExcludeFromRecents(value)
                }
            }
        } catch (_: Exception) {
        }
        Toast.makeText(this, if (value) "已从最近任务中移除" else "已恢复最近任务卡片", Toast.LENGTH_SHORT).show()
    }

    private fun applyHideGuard(value: Boolean) {
        prefs.edit().putBoolean("hide_guard_enabled", value).apply()
        hideGuard = value
        HiddenGuardService.sync(this)
        Toast.makeText(this, if (value) "已开启持续守护" else "仅一次生效", Toast.LENGTH_SHORT).show()
    }

    private fun requestShizuku() {
        if (ShizukuShell.permissionGranted()) {
            Toast.makeText(this, "Shizuku 已授权", Toast.LENGTH_SHORT).show()
            return
        }
        val ping = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!ping) {
            runCatching {
                packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")?.let { startActivity(it) }
            }
        } else {
            runCatching { Shizuku.requestPermission(2101) }
        }
    }

    override fun onResume() {
        super.onResume()
        val prefTheme = AppTheme.fromPref(prefs.getString("ui_theme", null))
        if (prefTheme != appTheme) {
            appTheme = prefTheme
            applyDshSystemBars(prefTheme)
        }
        readPrefs()
        refreshLive()
    }

    override fun onDshBackPressed() {
        close()
    }

    private fun close() {
        finish()
    }
}
