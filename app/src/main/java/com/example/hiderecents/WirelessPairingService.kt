package com.example.hiderecents

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import com.example.hiderecents.rc.AdbBridge

/**
 * 无线调试配对服务（照 Shizuku 的 AdbPairingService）：
 * - 前台服务发通知（MIUI/HyperOS 才能稳定显示，普通通知会被丢）；
 * - 用可变 PendingIntent + RemoteInput 让用户在通知里输入 6 位配对码；
 * - mDNS 自动发现本机无线调试的配对端口 / 连接端口，不用填 IP；
 * - 收到码后自动 pair(127.0.0.1) + connect + verify。
 */
class WirelessPairingService : Service() {

    companion object {
        const val CHANNEL_ID = "wireless_pairing"
        private const val NOTIF_ID = 4202
        private const val REPLY_PI = 1
        private const val ACTION_START = "com.example.hiderecents.WP_START"
        private const val ACTION_REPLY = "com.example.hiderecents.WP_REPLY"
        private const val ACTION_STOP = "com.example.hiderecents.WP_STOP"
        private const val KEY_CODE = "paring_code"
        private const val KEY_PORT = "paring_port"
        private const val TAG = "WirelessPairing"

        fun startIntent(context: Context): Intent =
            Intent(context, WirelessPairingService::class.java).setAction(ACTION_START)

        fun stopIntent(context: Context): Intent =
            Intent(context, WirelessPairingService::class.java).setAction(ACTION_STOP)
    }

    private var pairMdns: AdbMdns? = null
    private var connectMdns: AdbMdns? = null
    @Volatile private var pairPort = -1
    @Volatile private var connectPort = -1
    private val main = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "无线调试配对", NotificationManager.IMPORTANCE_HIGH).apply {
                    setSound(null, null)
                    setShowBadge(false)
                    setAllowBubbles(false)
                },
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                    finishWith(resultNotification("系统版本过低，不支持无线调试配对", false))
                    return START_NOT_STICKY
                }
                startSearch()
                startForegroundCompat(searchingNotification())
            }
            ACTION_REPLY -> {
                val results = RemoteInput.getResultsFromIntent(intent)
                val code = results?.getCharSequence(KEY_CODE)?.toString()?.filter { it.isDigit() } ?: ""
                val port = intent.getIntExtra(KEY_PORT, pairPort)
                if (code.length < 6 || port <= 0) {
                    // 只是点开输入框/内容不完整：刷新输入通知，不结束流程
                    startForegroundCompat(searchingNotification())
                    if (port > 0) {
                        main.post {
                            runCatching {
                                getSystemService(NotificationManager::class.java).notify(NOTIF_ID, inputNotification(port))
                            }
                        }
                    }
                } else {
                    startForegroundCompat(workingNotification())
                    startConnectSearch()
                    doPair(code, port)
                }
            }
            ACTION_STOP -> {
                stopSearch()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> return START_NOT_STICKY
        }
        return START_REDELIVER_INTENT
    }

    private fun startForegroundCompat(n: Notification) {
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIF_ID, n)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "startForeground failed", t)
            runCatching { getSystemService(NotificationManager::class.java).notify(NOTIF_ID, n) }
        }
    }

    private fun startSearch() {
        if (pairMdns != null) return
        pairMdns = AdbMdns(this, AdbMdns.TLS_PAIRING) { p ->
            pairPort = p
            main.post {
                runCatching {
                    getSystemService(NotificationManager::class.java).notify(NOTIF_ID, inputNotification(p))
                }
            }
        }.also { it.start() }
    }

    private fun startConnectSearch() {
        if (connectMdns != null) return
        connectMdns = AdbMdns(this, AdbMdns.TLS_CONNECT) { p -> connectPort = p }.also { it.start() }
    }

    private fun stopSearch() {
        pairMdns?.stop()
        connectMdns?.stop()
        pairMdns = null
        connectMdns = null
    }

    private fun doPair(code: String, port: Int) {
        if (code.length < 6 || port <= 0) {
            WirelessPairing.setStatus("配对码不完整或未发现配对端口")
            finishWith(resultNotification("配对失败：配对码不完整或未发现配对服务", false))
            return
        }
        Thread {
            try {
                WirelessPairing.setStatus("配对中…")
                kotlinx.coroutines.runBlocking { AdbBridge.pair(this@WirelessPairingService, "127.0.0.1", port, code) }
                WirelessPairing.setStatus("配对成功，连接中…")
                var tries = 0
                while (connectPort <= 0 && tries < 12) {
                    Thread.sleep(500)
                    tries++
                }
                if (connectPort > 0) {
                    kotlinx.coroutines.runBlocking {
                        AdbBridge.connect(this@WirelessPairingService, "127.0.0.1", connectPort)
                        AdbBridge.verify(this@WirelessPairingService)
                    }
                }
                val ok = AdbBridge.connected
                WirelessPairing.setConnected(ok)
                WirelessPairing.setEndpoint(AdbBridge.endpoint)
                WirelessPairing.setStatus(if (ok) "已连接无线调试" else "已配对，连接未成功")
                finishWith(
                    resultNotification(
                        if (ok) "无线调试已连接" else "已配对，但连接未成功（可在系统里确认无线调试仍开启）",
                        ok,
                    ),
                )
            } catch (t: Throwable) {
                WirelessPairing.setStatus("失败：" + (t.message ?: ""))
                finishWith(resultNotification("配对失败：" + (t.message ?: ""), false))
            }
        }.start()
    }

    private fun finishWith(n: Notification) {
        main.post {
            runCatching { getSystemService(NotificationManager::class.java).notify(NOTIF_ID, n) }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSearch()
            stopSelf()
        }
    }

    private fun replyAction(port: Int): NotificationCompat.Action {
        val remoteInput = RemoteInput.Builder(KEY_CODE).setLabel("6 位配对码").build()
        val replyIntent = Intent(this, WirelessPairingService::class.java)
            .setAction(ACTION_REPLY)
            .putExtra(KEY_PORT, port)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pi = PendingIntent.getForegroundService(this, REPLY_PI, replyIntent, flags)
        return NotificationCompat.Action.Builder(android.R.drawable.ic_input_add, "输入配对码", pi)
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(true)
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
            .build()
    }

    private fun baseBuilder(text: String): NotificationCompat.Builder =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setColor(0xFFAE4327.toInt())
            .setSmallIcon(R.drawable.ic_qs_visibility)
            .setContentTitle("无线调试")
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOnlyAlertOnce(false)

    private fun stopAction(): NotificationCompat.Action {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pi = PendingIntent.getService(this, 2, stopIntent(this), flags)
        return NotificationCompat.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "取消", pi).build()
    }

    private fun searchingNotification(): Notification =
        baseBuilder("正在搜索本机无线调试的配对服务…").setOngoing(true)
            .addAction(stopAction()).build()

    private fun inputNotification(port: Int): Notification =
        baseBuilder("点这里输入系统配对弹窗里的 6 位配对码").setOngoing(true)
            .addAction(replyAction(port))
            .addAction(stopAction())
            .build()

    private fun workingNotification(): Notification =
        baseBuilder("配对中，请稍候…").setOngoing(true).build()

    private fun resultNotification(text: String, ok: Boolean): Notification =
        baseBuilder(text).setOngoing(false).setAutoCancel(true).build()

    override fun onDestroy() {
        super.onDestroy()
        stopSearch()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
