package com.example.hiderecents

import android.content.Context
import android.util.Log
import java.io.File

/**
 * 缓存自净：App 冷启动时在后台修剪 cacheDir / externalCacheDir。
 *
 * 背景：文件传输的「待分享副本」、APK 安装拷贝、心率图、NanoHTTPD 上传临时文件等都写在
 * cacheDir 里且用完不删，长期会囤到 GB 级（系统「清除缓存」才能回收）。
 * 这里做两道保险：删掉 5 天前的文件 + 把总量压到 80MB 以内（按修改时间从旧到新删）。
 */
object CacheMaintenance {

    private const val TAG = "CacheMaintenance"
    private const val MAX_AGE_MS = 5L * 24 * 60 * 60 * 1000
    private const val MAX_TOTAL_BYTES = 80L * 1024 * 1024

    fun trim(context: Context) {
        runCatching {
            trimDir(context.cacheDir)
            context.externalCacheDir?.let { trimDir(it) }
        }.onFailure { Log.w(TAG, "trim failed", it) }
    }

    private fun trimDir(dir: File) {
        if (!dir.isDirectory) return
        val files = ArrayList<Pair<File, Long>>()
        dir.walkTopDown().forEach { f -> if (f.isFile) files.add(f to f.length()) }
        if (files.isEmpty()) return

        files.sortBy { it.first.lastModified() }
        var total = files.sumOf { it.second }
        val now = System.currentTimeMillis()

        for ((f, size) in files) {
            val expired = now - f.lastModified() > MAX_AGE_MS
            if (expired || total > MAX_TOTAL_BYTES) {
                if (runCatching { f.delete() }.getOrDefault(false)) total -= size
            }
        }

        // 清掉删空的子目录（不动根）
        runCatching {
            dir.walkBottomUp().forEach { d ->
                if (d != dir && d.isDirectory && (d.list()?.isEmpty() != false)) d.delete()
            }
        }
    }
}
