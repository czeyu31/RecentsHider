package com.example.hiderecents.rc

import android.content.Context
import android.util.Log
import ernest.ascrcpy.adb.AdbChannel
import ernest.ascrcpy.adb.AdbClient
import ernest.ascrcpy.adb.AdbEndpoint
import ernest.ascrcpy.adb.DefaultAdbClient

/**
 * ADB host 授权通道（「本软件无线调试」，beta 专用）。
 *
 * 这是除 Shizuku 之外的第二条 shell 来源：控制端自己实现 adb 客户端，
 * 通过被控端的「无线调试」配对一次拿到授权，之后就能以 shell 身份
 * push/启动 scrcpy 服务端，并直接打开 localabstract 通道。
 *
 * 关键点（之前一版没做对）：Android「无线调试」的**配对端口**和**连接端口是两个不同的端口**，
 * 配对用 `pairWireless(host:配对端口, code)`，连接要用主界面显示的 `host:主端口`。
 * 这里把两者分开，并提供「配对→连接→验证」一步到位的入口。
 *
 * 与 Shizuku 通道并存、互不影响。
 */
object AdbBridge {

    private const val TAG = "AdbBridge"

    private var client: AdbClient? = null

    /** 是否已建立可用的无线 ADB 连接（connect 成功或 shell 校验通过）。 */
    @Volatile
    var connected: Boolean = false
        private set

    /** 已连接的主端口端点 host:port，便于状态展示/重连。 */
    @Volatile
    var endpoint: String = ""
        private set

    private fun client(context: Context): AdbClient =
        client ?: DefaultAdbClient.factory(context).create().also { client = it }

    /** 配对：被控端「无线调试 → 使用配对码配对设备」里显示的 IP:配对端口 + 六位码。 */
    suspend fun pair(context: Context, host: String, pairPort: Int, code: String): String {
        return runCatching {
            client(context).pairWireless(AdbEndpoint(host, pairPort), code).toString()
        }.onFailure { Log.w(TAG, "pair failed", it) }
            .getOrElse { throw it }
    }

    /** 连接：配对之后用「无线调试」主端口（不是配对端口）建立会话。成功后标记 connected。 */
    suspend fun connect(context: Context, host: String, mainPort: Int): String {
        return runCatching {
            val banner = client(context).connectWireless(AdbEndpoint(host, mainPort)).banner
            connected = true
            endpoint = "$host:$mainPort"
            banner
        }.onFailure { Log.w(TAG, "connect failed", it) }
            .getOrElse { throw it }
    }

    /**
     * 验证：实际跑一次 `id` 确认真的拿到了 shell 身份（避免「连接成功但没授权」的假象）。
     * 返回 (ok, 输出或错误)。
     */
    suspend fun verify(context: Context): Pair<Boolean, String> {
        val out = runCatching { client(context).shell("id").text() }
            .getOrElse { return Pair(false, it.message ?: "verify failed") }
        val ok = out.contains("uid=")
        if (ok) connected = true
        return Pair(ok, out.trim())
    }

    suspend fun shell(context: Context, command: String): String {
        return runCatching { client(context).shell(command).text() }
            .getOrElse { "ERR: " + (it.message ?: "") }
    }

    suspend fun pushAsset(context: Context, assetName: String, remotePath: String): Boolean {
        return runCatching {
            context.assets.open(assetName).use { input ->
                client(context).push(input, remotePath)
            }
            Log.i(TAG, "pushed $assetName -> $remotePath")
            true
        }.onFailure { Log.w(TAG, "push failed", it) }.getOrDefault(false)
    }

    suspend fun openChannel(context: Context, name: String): AdbChannel? =
        runCatching { client(context).open(name) }
            .onFailure { Log.w(TAG, "open failed: $name", it) }
            .getOrNull()

    /** 断开并释放底层连接。 */
    fun disconnect() {
        runCatching { client?.close() }
        client = null
        connected = false
        endpoint = ""
    }

    /** 兼容旧调用。 */
    fun close() = disconnect()
}
