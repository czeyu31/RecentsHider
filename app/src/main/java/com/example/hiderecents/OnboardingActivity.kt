package com.example.hiderecents

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.hiderecents.rc.AdbBridge
import com.example.hiderecents.ui.screens.OnbActions
import com.example.hiderecents.ui.screens.OnbConnect
import com.example.hiderecents.ui.screens.OnbPerm
import com.example.hiderecents.ui.screens.OnboardingScreen
import com.example.hiderecents.ui.theme.AppTheme
import com.example.hiderecents.ui.theme.DshTheme
import com.example.hiderecents.ui.theme.applyDshSystemBars
import rikka.shizuku.Shizuku

/**
 * 首次启动引导页（Onboarding）。
 *
 * 4 步：0 连接方式 / 1 权限 / 2 外观 / 3 完成；其中「本软件无线调试」是第 0 步的子页。
 * 每步都可跳过；完成后写 onboarding_done=true 并进入首页。
 */
class OnboardingActivity : DshActivity() {

    private lateinit var prefs: SharedPreferences

    private var step by mutableStateOf(0)
    private var wirelessOpen by mutableStateOf(false)
    private var connectMode by mutableStateOf(OnbConnect.SHIZUKU)
    private var shizukuReady by mutableStateOf(false)
    private var wirelessConnected by mutableStateOf(false)
    private var pairTarget by mutableStateOf("")
    private var pairCode by mutableStateOf("")
    private var wirelessStatus by mutableStateOf("")
    private var perm by mutableStateOf(OnbPerm())
    private var themeChoice by mutableStateOf(AppTheme.SYSTEM)
    private var appTheme by mutableStateOf(AppTheme.SYSTEM)
    private var pendingWireless = false
    private var pendingAdvance = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        prefs = getSharedPreferences("hide_recents_prefs", Context.MODE_PRIVATE)
        appTheme = AppTheme.fromPref(prefs.getString("ui_theme", null))
        themeChoice = appTheme
        applyDshSystemBars(appTheme)
        pairTarget = prefs.getString("rc_adb_pair", "") ?: ""
        refreshAll()
        WirelessPairing.onChanged = {
            wirelessConnected = AdbBridge.connected || WirelessPairing.connected
            maybeAdvanceIfNeeded()
        }

        setContent {
            DshTheme(theme = appTheme) {
                Box(Modifier.fillMaxSize()) {
                    OnboardingScreen(
                        step = step,
                        wirelessOpen = wirelessOpen,
                        connectMode = connectMode,
                        shizukuReady = shizukuReady,
                        wirelessConnected = wirelessConnected,
                        pairTarget = pairTarget,
                        pairCode = pairCode,
                        wirelessStatus = wirelessStatus,
                        perm = perm,
                        themeChoice = themeChoice,
                        doneConnectLabel = connectLabel(connectMode),
                        doneThemeLabel = themeLabel(themeChoice),
                        donePermCount = perm.enabledCount(),
                        actions = buildActions(),
                    )
                }
            }
        }
    }

    private fun buildActions() = OnbActions(
        next = {
            if (step == 0) {
                // 连接方式页：不立刻前进，要对应授权成功才进下一步
                when (connectMode) {
                    OnbConnect.NONE -> step = 1
                    OnbConnect.SHIZUKU -> {
                        if (shizukuReady) {
                            step = 1
                        } else {
                            pendingAdvance = true
                            requestShizuku()
                        }
                    }
                    OnbConnect.WIRELESS -> {
                        if (wirelessConnected) {
                            step = 1
                        } else {
                            pendingAdvance = true
                            startWirelessFlow()
                        }
                    }
                }
            } else if (step < 3) {
                step += 1
            }
            refreshAll()
        },
        back = { if (step > 0) step -= 1 },
        skip = { finishToHome() },
        ghost = { finishToHome() },
        selectConnect = { mode ->
            connectMode = mode
            pendingAdvance = false
        },
        shizukuAuth = { requestShizuku() },
        startPair = {
            connectMode = OnbConnect.WIRELESS
            startWirelessFlow()
        },
        pairTargetChange = { pairTarget = it },
        codeChange = { pairCode = it },
        pairConnect = { doPairConnect() },
        wirelessBack = { wirelessOpen = false },
        openNotif = {
            runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        },
        openA11y = {
            runCatching { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        },
        openBattery = { openBatterySettings() },
        requestBt = { requestBluetoothLocation() },
        openInstall = {
            runCatching {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")),
                )
            }
        },
        pickTheme = { picked ->
            appTheme = picked
            themeChoice = picked
            prefs.edit().putString("ui_theme", picked.prefValue).apply()
            applyDshSystemBars(picked)
        },
        enter = { finishToHome() },
    )

    private fun connectLabel(mode: OnbConnect): String = when (mode) {
        OnbConnect.SHIZUKU -> "Shizuku 授权"
        OnbConnect.WIRELESS -> "无线调试"
        OnbConnect.NONE -> "暂时不连接"
    }

    private fun themeLabel(t: AppTheme): String = when (t) {
        AppTheme.PAPER -> "纸本"
        AppTheme.GRAPHITE -> "石墨"
        AppTheme.SYSTEM -> "跟随系统"
    }

    private fun refreshAll() {
        shizukuReady = ShizukuShell.permissionGranted()
        wirelessConnected = AdbBridge.connected || WirelessPairing.connected
        perm = readPerms()
    }

    private fun readPerms(): OnbPerm {
        val notif = NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
        val enabledA11y = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: ""
        val a11y = enabledA11y.split(':').any { it.contains(packageName) }
        val power = getSystemService(Context.POWER_SERVICE) as PowerManager
        val battery = power.isIgnoringBatteryOptimizations(packageName)
        val hasBt = packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)
        val btLoc = if (!hasBt) {
            false
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
        val install = packageManager.canRequestPackageInstalls()
        return OnbPerm(notif, a11y, battery, btLoc, hasBt, install)
    }

    private fun requestShizuku() {
        if (ShizukuShell.permissionGranted()) {
            Toast.makeText(this, "Shizuku 已授权", Toast.LENGTH_SHORT).show()
            return
        }
        val ping = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!ping) {
            val i = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
            if (i != null) {
                runCatching { startActivity(i) }
            } else {
                Toast.makeText(this, "请先安装 Shizuku", Toast.LENGTH_SHORT).show()
            }
            return
        }
        runCatching { Shizuku.requestPermission(2001) }
            .onFailure { Toast.makeText(this, "请求 Shizuku 授权失败", Toast.LENGTH_SHORT).show() }
    }

    private fun doPairConnect() {
        val pt = pairTarget.trim()
        val cd = pairCode.trim()
        if (pt.isEmpty() || cd.isEmpty()) {
            wirelessStatus = "先填配对地址和六位码"
            return
        }
        wirelessStatus = "配对中…"
        Thread {
            val host = pt.substringBefore(':')
            val port = pt.substringAfter(':', "0").toIntOrNull() ?: 0
            val pr = runCatching {
                kotlinx.coroutines.runBlocking { AdbBridge.pair(this@OnboardingActivity, host, port, cd) }
            }
            var text = if (pr.isSuccess) "配对成功" else "配对失败：" + (pr.exceptionOrNull()?.message ?: "")
            var ok = false
            if (pr.isSuccess) {
                val cr = runCatching {
                    kotlinx.coroutines.runBlocking {
                        AdbBridge.connect(this@OnboardingActivity, host, port)
                        AdbBridge.verify(this@OnboardingActivity)
                    }
                }
                val v = cr.getOrNull()
                ok = cr.isSuccess && v?.first == true
                text += if (ok) " · 已连接（" + (v?.second ?: "") + "）"
                else " · 已配对，连接未成功：请到「无线调试」页填连接端口再连"
            }
            val fok = ok
            runOnUiThread {
                wirelessStatus = text
                wirelessConnected = AdbBridge.connected
                if (fok) {
                    connectMode = OnbConnect.WIRELESS
                    prefs.edit().putString("rc_adb_pair", pt).apply()
                }
            }
        }.start()
    }

    private fun openBatterySettings() {
        val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
        val ok = runCatching { startActivity(direct) }.isSuccess
        if (!ok) {
            runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        }
    }

    private fun requestBluetoothLocation() {
        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                android.Manifest.permission.BLUETOOTH_SCAN,
                android.Manifest.permission.BLUETOOTH_CONNECT,
                android.Manifest.permission.ACCESS_FINE_LOCATION,
            )
        } else {
            arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION)
        }
        ActivityCompat.requestPermissions(this, perms, 3001)
    }

    private fun startWirelessFlow() {
        // 配对码要靠通知输入，所以必须先拿到通知权限，再跳开发者选项 + 发通知
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingWireless = true
            ActivityCompat.requestPermissions(this, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 3002)
            return
        }
        doStartWirelessFlow()
    }

    private fun doStartWirelessFlow() {
        // 先启动前台配对服务（搜索 mDNS 并发“输入配对码”通知），再跳到开发者选项
        runCatching { ContextCompat.startForegroundService(this, WirelessPairingService.startIntent(this)) }
        runCatching { startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
        Toast.makeText(
            this,
            "在「无线调试」里点「使用配对码配对设备」，再从通知输入 6 位码",
            Toast.LENGTH_LONG,
        ).show()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 3002) {
            val granted = grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
            if (granted) {
                if (pendingWireless) {
                    pendingWireless = false
                    doStartWirelessFlow()
                }
            } else {
                pendingWireless = false
                Toast.makeText(
                    this,
                    "需要通知权限才能弹配对码输入框，请到系统设置里为本应用开启通知",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    private fun finishToHome() {
        prefs.edit().putBoolean("onboarding_done", true).apply()
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    override fun onDshBackPressed() {
        // 引导页是首个页面：返回=上一步；第一步时不退出到桌面（走“跳过/稍后设置”才能离开）
        if (step > 0) step -= 1
    }

    override fun onResume() {
        super.onResume()
        refreshAll()
        maybeAdvanceIfNeeded()
    }

    /** 连接方式页点了「继续」后，等对应授权成功再自动进入下一步。 */
    private fun maybeAdvanceIfNeeded() {
        if (!pendingAdvance || step != 0) return
        val ok = when (connectMode) {
            OnbConnect.SHIZUKU -> shizukuReady
            OnbConnect.WIRELESS -> wirelessConnected
            OnbConnect.NONE -> true
        }
        if (ok) {
            pendingAdvance = false
            step = 1
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        WirelessPairing.onChanged = null
    }
}
