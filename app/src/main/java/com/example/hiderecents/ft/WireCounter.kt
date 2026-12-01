package com.example.hiderecents.ft

import java.io.FilterInputStream
import java.io.InputStream

/**
 * 数一条连接上从 socket 读到的字节数。
 *
 * NanoHTTPD 把请求体在 parseBody 里自己读掉了，页面拿不到中间进度；
 * 但 body 终究是从连接的输入流里读出来的，所以在流上包一层就拿到了真实进度 ——
 * 不用改 multipart 解析，也不动收发协议。
 *
 * 用法：`wire.wrap(socketInputStream)` 交给 NanoHTTPD；解析 body 前记下 [total] 作为基线，
 * 再把 [onRead] 接上，百分比就是 `(累计 - 基线) / 文件大小`。
 */
class WireCounter {

    /** 这条连接建立以来读到的累计字节（含请求行与请求头） */
    @Volatile
    var total: Long = 0L
        private set

    /** 每读到数据回调一次，参数是累计字节数；只在解析 body 期间挂上，其余时间为 null */
    @Volatile
    var onRead: ((Long) -> Unit)? = null

    fun wrap(input: InputStream): InputStream = object : FilterInputStream(input) {
        override fun read(): Int {
            val b = super.read()
            if (b >= 0) bump(1)
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = super.read(b, off, len)
            if (n > 0) bump(n.toLong())
            return n
        }

        override fun skip(n: Long): Long {
            val s = super.skip(n)
            if (s > 0) bump(s)
            return s
        }
    }

    private fun bump(n: Long) {
        total += n
        onRead?.invoke(total)
    }
}
