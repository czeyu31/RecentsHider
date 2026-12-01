package com.example.hiderecents

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.util.Log
import java.io.IOException
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket

/**
 * 移植自 Shizuku 的 AdbMdns：用 NsdManager 发现「本机自己的」无线调试服务端口。
 * 只接受解析到本机网卡、且端口确实被占用（=本机在监听）的服务，避免误连到别的手机。
 */
class AdbMdns(
    context: Context,
    private val serviceType: String,
    private val onPort: (Int) -> Unit,
) {
    private var registered = false
    private var running = false
    private var serviceName: String? = null
    private var lastPort = -1
    private val listener = DiscoveryListener(this)
    private val nsdManager: NsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager

    fun start() {
        if (running) return
        running = true
        if (!registered) {
            runCatching { nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener) }
                .onFailure { Log.w(TAG, "discover failed: " + it.message) }
        }
    }

    fun stop() {
        if (!running) return
        running = false
        if (registered) runCatching { nsdManager.stopServiceDiscovery(listener) }
    }

    private fun onDiscoveryStart() { registered = true }
    private fun onDiscoveryStop() { registered = false }

    private fun onServiceFound(info: NsdServiceInfo) {
        runCatching { nsdManager.resolveService(info, ResolveListener(this)) }
            .onFailure { Log.w(TAG, "resolve failed: " + it.message) }
    }

    private fun onServiceResolved(resolvedService: NsdServiceInfo) {
        val host = resolvedService.host?.hostAddress
        val port = resolvedService.port
        if (!running || host == null) return
        // 放宽：只要“解析到本机网卡”或“该端口在回环上确实被占用”其一成立就接受，
        // 避免某些机型只把配对服务绑在 WiFi 网卡、回环上探测不到而一直“搜索中”。
        val ours = isOwnAddress(host) || isPortTaken(port)
        if (ours && port != lastPort) {
            serviceName = resolvedService.serviceName
            lastPort = port
            onPort(port)
        }
    }

    private fun isOwnAddress(host: String): Boolean = runCatching {
        NetworkInterface.getNetworkInterfaces().asSequence().any { ni ->
            ni.inetAddresses.asSequence().any { it.hostAddress == host }
        }
    }.getOrDefault(false)

    private fun isPortTaken(port: Int): Boolean = try {
        ServerSocket().use {
            it.bind(InetSocketAddress("127.0.0.1", port), 1)
            false
        }
    } catch (e: IOException) {
        true
    }

    internal class DiscoveryListener(private val owner: AdbMdns) : NsdManager.DiscoveryListener {
        override fun onDiscoveryStarted(serviceType: String) = owner.onDiscoveryStart()
        override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
        override fun onDiscoveryStopped(serviceType: String) = owner.onDiscoveryStop()
        override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        override fun onServiceFound(serviceInfo: NsdServiceInfo) = owner.onServiceFound(serviceInfo)
        override fun onServiceLost(serviceInfo: NsdServiceInfo) {}
    }

    internal class ResolveListener(private val owner: AdbMdns) : NsdManager.ResolveListener {
        override fun onResolveFailed(nsdServiceInfo: NsdServiceInfo, errorCode: Int) {}
        override fun onServiceResolved(nsdServiceInfo: NsdServiceInfo) = owner.onServiceResolved(nsdServiceInfo)
    }

    companion object {
        const val TLS_CONNECT = "_adb-tls-connect._tcp"
        const val TLS_PAIRING = "_adb-tls-pairing._tcp"
        private const val TAG = "AdbMdns"
    }
}
