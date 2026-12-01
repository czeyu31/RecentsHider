package com.example.hiderecents

import android.app.PendingIntent
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.example.hiderecents.island.IslandPublish
import com.example.hiderecents.island.IslandSettings
import com.example.hiderecents.island.IslandStandard
import com.example.hiderecents.island.IslandV3

/**
 * 文件传输上岛：接收/发送进度与实时速度。
 *
 * 通道跟着设置里的「上岛方式」走，和心率岛、温度岛同一套（std / v3 / live），
 * 所以在这台机器上班的岛，文件传输也能上。
 *
 * 只在设置里打开「文件传输上岛」时发布。传输中点岛进文件传输页；
 * 结束后再停一帧「已接收/已发送」并停留 [KEEP_DONE_MS]，这几天里点岛就是打开刚收到的文件。
 */
object FileTransferIsland {

    /** 结束那一帧停留的时长 */
    private const val KEEP_DONE_MS = 5_000L

    private const val REQ_OPEN_PAGE = 41

    private val main = Handler(Looper.getMainLooper())

    private var startAt = 0L
    /** 最后一帧结束时刻：这段时间里进度驱动的撤岛要放行，否则「已接收」当场被撤掉 */
    @Volatile private var doneAt = 0L
    private var v3SessionId: Int? = null
    private var v3Sequence = 0

    /** 进度帧：接收/发送中，pct 0–100，speedLabel 形如「12.3 MB/s」 */
    fun publish(
        context: Context,
        fileName: String,
        pct: Int,
        isSend: Boolean,
        speedLabel: String? = null,
    ) {
        IslandSettings.load(context)
        if (!IslandSettings.transferEnabled) return
        if (startAt == 0L) startAt = System.currentTimeMillis()
        val verb = if (isSend) "发送" else "接收"
        show(
            context = context,
            // 速度放在计时左边，和截图里那个 00:03 挨着
            title = if (speedLabel.isNullOrEmpty()) "正在$verb" else "$verb $speedLabel",
            left = if (speedLabel.isNullOrEmpty()) "${verb}中" else "$verb $speedLabel",
            fileName = fileName,
            pct = pct,
            isSend = isSend,
            first = false,
            contentIntent = pageIntent(context),
        )
    }

    /**
     * 结束帧：停在 100%，[KEEP_DONE_MS] 后自动撤岛。
     *
     * @param openIntent 非空时点岛直接打开这个文件（接收完成时传）
     */
    fun finish(context: Context, fileName: String, isSend: Boolean, openIntent: PendingIntent? = null) {
        IslandSettings.load(context)
        if (!IslandSettings.transferEnabled) return
        doneAt = System.currentTimeMillis()
        show(
            context = context,
            title = if (isSend) "已发送" else "已接收",
            left = "已完成",
            fileName = fileName,
            pct = 100,
            isSend = isSend,
            first = true,
            contentIntent = openIntent ?: pageIntent(context),
        )
        main.postDelayed({
            if (System.currentTimeMillis() - doneAt >= KEEP_DONE_MS - 100) cancel(context)
        }, KEEP_DONE_MS)
    }

    /** 撤岛。结束帧的停留窗口内直接忽略，让「已接收」看得到 */
    fun cancel(context: Context) {
        if (doneAt != 0L && System.currentTimeMillis() - doneAt < KEEP_DONE_MS) return
        doneAt = 0L
        startAt = 0L
        IslandStandard.cancel(context, IslandStandard.ID_TRANSFER)
        IslandPublish.cancel(context, IslandPublish.transferId())
        v3SessionId?.let { IslandV3.dismiss(context, it) }
        v3SessionId = null
        v3Sequence = 0
    }

    private fun pageIntent(context: Context): PendingIntent =
        IslandPublish.intentFor(context, FileTransferActivity::class.java, requestCode = REQ_OPEN_PAGE)

    private fun show(
        context: Context,
        title: String,
        left: String,
        fileName: String,
        pct: Int,
        isSend: Boolean,
        first: Boolean,
        contentIntent: PendingIntent?,
    ) {
        val p = pct.coerceIn(0, 100)
        val right = "$p%"

        if (IslandSettings.mode == "std") {
            IslandPublish.cancel(context, IslandPublish.transferId())
            dismissV3(context)
            IslandStandard.post(
                context = context,
                id = IslandStandard.ID_TRANSFER,
                title = title,
                content = fileName,
                leftText = left,
                rightText = right,
                chip = right,
                progressPct = p,
                kind = IslandStandard.Kind.TRANSFER,
                sinceMs = startAt,
                contentIntent = contentIntent,
            )
            return
        }
        IslandStandard.cancel(context, IslandStandard.ID_TRANSFER)

        // 澎湃 3（系统没有实时更新）走焦点通知 V3，和心率岛、温度岛一样
        if (IslandSettings.mode == "v3" ||
            (IslandSettings.mode == "auto" && !IslandPublish.liveUpdatesSupported())
        ) {
            IslandPublish.cancel(context, IslandPublish.transferId())
            val sid = v3SessionId ?: IslandV3.newSessionId().also { v3SessionId = it }
            v3Sequence += 1
            IslandV3.publish(
                context = context,
                sessionId = sid,
                title = title,
                content = fileName,
                leftText = left,
                rightText = right,
                heart = false,
                picKey = IslandPublish.PIC_TRANSFER,
                sequence = v3Sequence,
                firstFrame = first,
                smallIcon = R.drawable.ic_transfer,
                progress = p,
            )
            return
        }

        dismissV3(context)
        IslandPublish.post(
            context = context,
            id = IslandPublish.transferId(),
            title = title,
            content = fileName,
            leftText = left,
            rightText = right,
            progressPct = p,
            heart = false,
            contentIntent = contentIntent,
            smallIcon = R.drawable.ic_transfer,
            picKey = IslandPublish.PIC_TRANSFER,
        )
    }

    private fun dismissV3(context: Context) {
        v3SessionId?.let { IslandV3.dismiss(context, it) }
        v3SessionId = null
        v3Sequence = 0
    }
}
