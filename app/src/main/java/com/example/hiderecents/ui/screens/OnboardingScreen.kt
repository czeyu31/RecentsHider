package com.example.hiderecents.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hiderecents.ui.components.dshCanvasBackground
import com.example.hiderecents.ui.components.dshClickable
import com.example.hiderecents.ui.theme.AppTheme
import com.example.hiderecents.ui.theme.Dsh

enum class OnbConnect { SHIZUKU, WIRELESS, NONE }

data class OnbPerm(
    val notif: Boolean = false,
    val a11y: Boolean = false,
    val battery: Boolean = false,
    val btLoc: Boolean = false,
    val btLocAvailable: Boolean = true,
    val install: Boolean = false,
) {
    fun enabledCount(): Int {
        var n = 0
        if (notif) n++
        if (a11y) n++
        if (battery) n++
        if (btLoc) n++
        if (install) n++
        return n
    }
}

class OnbActions(
    val next: () -> Unit,
    val back: () -> Unit,
    val skip: () -> Unit,
    val ghost: () -> Unit,
    val selectConnect: (OnbConnect) -> Unit,
    val shizukuAuth: () -> Unit,
    val startPair: () -> Unit,
    val pairTargetChange: (String) -> Unit,
    val codeChange: (String) -> Unit,
    val pairConnect: () -> Unit,
    val wirelessBack: () -> Unit,
    val openNotif: () -> Unit,
    val openA11y: () -> Unit,
    val openBattery: () -> Unit,
    val requestBt: () -> Unit,
    val openInstall: () -> Unit,
    val pickTheme: (AppTheme) -> Unit,
    val enter: () -> Unit,
)

@Composable
fun OnboardingScreen(
    step: Int,
    wirelessOpen: Boolean,
    connectMode: OnbConnect,
    shizukuReady: Boolean,
    wirelessConnected: Boolean,
    pairTarget: String,
    pairCode: String,
    wirelessStatus: String,
    perm: OnbPerm,
    themeChoice: AppTheme,
    doneConnectLabel: String,
    doneThemeLabel: String,
    donePermCount: Int,
    actions: OnbActions,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().dshCanvasBackground()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            when {
                step == 0 -> ConnectPage(connectMode, shizukuReady, wirelessConnected, actions)
                step == 1 -> PermPage(perm, actions)
                step == 2 -> ThemePage(themeChoice, actions)
                else -> DonePage(doneConnectLabel, doneThemeLabel, donePermCount, actions)
            }
        }
    }
}

// ---------------------------------------------------------------- 通用

@Composable
private fun PageScaffold(
    index: Int,
    total: Int,
    onBack: (() -> Unit)?,
    onSkip: (() -> Unit)?,
    skipLabel: String,
    kicker: String,
    title: String,
    sub: String,
    content: @Composable ColumnScope.() -> Unit,
    footer: @Composable ColumnScope.() -> Unit,
) {
    val colors = Dsh.colors
    val dimens = Dsh.dimens
    Column(Modifier.fillMaxSize().padding(horizontal = dimens.screenPadding)) {
        Spacer(Modifier.height(8.dp))
        Stepper(index, total, onBack, onSkip, skipLabel)
        Spacer(Modifier.height(18.dp))
        if (kicker.isNotEmpty()) {
            Text(kicker, fontSize = 10.sp, letterSpacing = 1.8.sp, color = colors.inkFaint, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(9.dp))
        }
        Text(
            title,
            fontFamily = titleFamily(),
            fontSize = 30.sp,
            lineHeight = 35.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.2.sp,
            color = colors.ink,
        )
        Spacer(Modifier.height(10.dp))
        Text(sub, fontSize = 12.sp, lineHeight = 20.sp, color = colors.inkMuted)
        Spacer(Modifier.height(16.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { content() }
        Column { footer() }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun Stepper(index: Int, total: Int, onBack: (() -> Unit)?, onSkip: (() -> Unit)?, skipLabel: String) {
    val colors = Dsh.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("%02d / %02d".format(index, total), fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, letterSpacing = 0.6.sp, color = colors.inkFaint)
        Spacer(Modifier.width(12.dp))
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 0 until total) {
                Box(Modifier.weight(1f).height(2.dp).background(if (i < index) colors.accent else colors.hairlineStrong))
            }
        }
        if (onBack != null) {
            Spacer(Modifier.width(12.dp))
            Text("‹ 上一步", fontSize = 11.5.sp, color = colors.inkMuted, modifier = Modifier.dshClickable(onClick = onBack))
        }
        if (onSkip != null && skipLabel.isNotEmpty()) {
            Spacer(Modifier.width(12.dp))
            Text(skipLabel, fontSize = 11.5.sp, color = colors.inkMuted, letterSpacing = 0.3.sp, modifier = Modifier.dshClickable(onClick = onSkip))
        }
    }
}

@Composable
private fun titleFamily(): FontFamily = if (Dsh.surface.hasPanels) FontFamily.Default else FontFamily.Serif

@Composable
private fun PrimaryBtn(text: String, onClick: () -> Unit) {
    val colors = Dsh.colors
    Box(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(Dsh.dimens.controlRadius))
            .background(colors.accent)
            .dshClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, color = colors.accentInk)
    }
}

@Composable
private fun GhostBtn(text: String, onClick: () -> Unit) {
    val colors = Dsh.colors
    val shape = RoundedCornerShape(Dsh.dimens.controlRadius)
    Box(
        Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(shape)
            .border(1.dp, colors.hairlineStrong, shape)
            .dshClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = 13.sp, letterSpacing = 0.4.sp, color = colors.inkMuted)
    }
}

@Composable
private fun NoteText(text: String, center: Boolean = false) {
    Text(
        text,
        fontSize = 10.5.sp,
        lineHeight = 18.sp,
        color = Dsh.colors.inkFaint,
        textAlign = if (center) TextAlign.Center else TextAlign.Start,
        modifier = if (center) Modifier.fillMaxWidth() else Modifier,
    )
}

@Composable
private fun StatusDot(label: String, tone: String) {
    val colors = Dsh.colors
    val c = if (tone == "ok") colors.accent else colors.inkFaint
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(c))
        Spacer(Modifier.width(5.dp))
        Text(label, fontSize = 10.5.sp, letterSpacing = 0.3.sp, color = c)
    }
}

@Composable
private fun OptCard(
    title: String,
    desc: String,
    action: String,
    tag: String,
    status: String,
    statusTone: String,
    selected: Boolean,
    onClick: () -> Unit,
    onAction: (() -> Unit)?,
) {
    val colors = Dsh.colors
    val dimens = Dsh.dimens
    val cardShape = RoundedCornerShape(dimens.tileRadius)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 11.dp)
            .clip(cardShape)
            .background(if (selected) colors.canvasShade else colors.canvasLift)
            .drawBehind {
                if (selected) drawRect(color = colors.accent, size = Size(3.dp.toPx(), size.height))
            }
            .border(1.dp, if (selected) colors.ink else colors.hairlineStrong, cardShape)
            .dshClickable(onClick = onClick),
    ) {
        Column(Modifier.padding(horizontal = 15.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(13.dp).clip(CircleShape).border(1.dp, if (selected) colors.accent else colors.hairlineStrong, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) Box(Modifier.size(6.dp).clip(CircleShape).background(colors.accent))
                }
                Spacer(Modifier.width(7.dp))
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp, color = colors.ink)
                if (tag == "推荐") {
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.clip(RoundedCornerShape(dimens.controlRadius)).background(colors.accent).padding(horizontal = 6.dp, vertical = 2.dp)) {
                        Text("推荐", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = colors.accentInk)
                    }
                }
                Spacer(Modifier.weight(1f))
                if (status.isNotEmpty()) StatusDot(status, statusTone)
            }
            Spacer(Modifier.height(7.dp))
            Text(desc, fontSize = 11.sp, lineHeight = 18.sp, color = colors.inkMuted, modifier = Modifier.padding(start = 20.dp))
            if (action.isNotEmpty()) {
                Spacer(Modifier.height(9.dp))
                Text(
                    action,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.3.sp,
                    color = colors.accent,
                    modifier = Modifier.padding(start = 20.dp).dshClickable { (onAction ?: onClick).invoke() },
                )
            }
        }
    }
}

// ---------------------------------------------------------------- 0 连接方式

@Composable
private fun ConnectPage(mode: OnbConnect, shizukuReady: Boolean, wirelessConnected: Boolean, a: OnbActions) {
    PageScaffold(
        index = 1, total = 4, onBack = null, onSkip = a.skip, skipLabel = "跳过",
        kicker = "首次引导 · STEP 1", title = "先选一种连接方式", sub = "之后可以随时在设置里换。",
        content = {
            Spacer(Modifier.height(6.dp))
            OptCard(
                "Shizuku 授权", "一次授权长期可用。", "去授权  ›", "推荐",
                if (shizukuReady) "已授权" else "未授权", if (shizukuReady) "ok" else "",
                mode == OnbConnect.SHIZUKU, { a.selectConnect(OnbConnect.SHIZUKU) }, a.shizukuAuth,
            )
            OptCard(
                "无线调试", "免装其它应用。", "开始配对  ›", "",
                if (wirelessConnected) "已连接" else "未连接", if (wirelessConnected) "ok" else "",
                mode == OnbConnect.WIRELESS, { a.selectConnect(OnbConnect.WIRELESS) }, a.startPair,
            )
            OptCard(
                "暂时不连接", "只用基础功能。", "", "",
                "", "", mode == OnbConnect.NONE, { a.selectConnect(OnbConnect.NONE) }, null,
            )
        },
        footer = {
            PrimaryBtn("继续", a.next)
            Spacer(Modifier.height(9.dp))
            GhostBtn("稍后设置", a.ghost)
        },
    )
}

// ---------------------------------------------------------------- 无线调试子页

@Composable
private fun WirelessPage(pairTarget: String, code: String, status: String, a: OnbActions) {
    PageScaffold(
        index = 1, total = 4, onBack = null, onSkip = a.wirelessBack, skipLabel = "返回",
        kicker = "无线调试", title = "填配对地址与六位码", sub = "在系统「无线调试 › 使用配对码配对设备」里取。",
        content = {
            Spacer(Modifier.height(24.dp))
            Fld("配对地址 IP : 端口", pairTarget, a.pairTargetChange, "192.168.31.123:37129")
            Spacer(Modifier.height(14.dp))
            Text("六位配对码", fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold, color = Dsh.colors.inkFaint)
            Spacer(Modifier.height(8.dp))
            CodeBoxes(code, a.codeChange)
            Spacer(Modifier.height(18.dp))
            KvRow("状态", status.ifEmpty { "未连接" })
            KvRow("通道", "无线调试")
        },
        footer = {
            PrimaryBtn("配对并连接", a.pairConnect)
            Spacer(Modifier.height(9.dp))
            GhostBtn("返回选择", a.wirelessBack)
            Spacer(Modifier.height(11.dp))
            NoteText("重启后可能需要重新配对。")
        },
    )
}

@Composable
private fun Fld(label: String, value: String, onChange: (String) -> Unit, placeholder: String) {
    val colors = Dsh.colors
    val shape = RoundedCornerShape(Dsh.dimens.tileRadius)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.canvasLift)
            .border(1.dp, colors.hairlineStrong, shape)
            .padding(horizontal = 13.dp, vertical = 11.dp),
    ) {
        Text(label, fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold, color = colors.inkFaint)
        Spacer(Modifier.height(7.dp))
        Box {
            if (value.isEmpty()) {
                Text(placeholder, fontFamily = FontFamily.Monospace, fontSize = 15.sp, letterSpacing = 0.6.sp, color = colors.inkFaint)
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 15.sp, letterSpacing = 0.6.sp, color = colors.ink),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun CodeBoxes(code: String, onChange: (String) -> Unit) {
    val colors = Dsh.colors
    val shape = RoundedCornerShape(Dsh.dimens.tileRadius)
    Box(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 0 until 6) {
                val ch = if (i < code.length) code[i].toString() else ""
                Box(
                    Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(shape)
                        .background(colors.canvasLift)
                        .border(1.dp, if (ch.isNotEmpty()) colors.ink else colors.hairlineStrong, shape),
                    contentAlignment = Alignment.Center,
                ) { Text(ch, fontFamily = FontFamily.Monospace, fontSize = 19.sp, color = colors.ink) }
            }
        }
        BasicTextField(
            value = code,
            onValueChange = { s -> onChange(s.filter { it.isDigit() }.take(6)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
            cursorBrush = SolidColor(Color.Transparent),
            modifier = Modifier.fillMaxSize(),
        )
    }
}

// ---------------------------------------------------------------- 1 权限

@Composable
private fun PermPage(perm: OnbPerm, a: OnbActions) {
    val colors = Dsh.colors
    PageScaffold(
        index = 2, total = 4, onBack = a.back, onSkip = a.skip, skipLabel = "跳过",
        kicker = "首次引导 · STEP 2", title = "按需开启权限", sub = "只开需要的，之后能补。",
        content = {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("已开启", fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold, color = colors.inkFaint)
                Spacer(Modifier.weight(1f))
                StatusDot("${perm.enabledCount()} / 5", "ok")
            }
            PermRow(1, "通知使用权", "历史通知与实时活动", "", perm.notif, false, if (perm.notif) null else a.openNotif)
            PermRow(2, "无障碍服务", "手机操控与保活", "", perm.a11y, false, if (perm.a11y) null else a.openA11y)
            PermRow(3, "后台保活", "忽略电池优化", "", perm.battery, false, if (perm.battery) null else a.openBattery)
            PermRow(4, "蓝牙与定位", "心率广播", "", perm.btLoc, !perm.btLocAvailable, if (!perm.btLoc && perm.btLocAvailable) a.requestBt else null)
            PermRow(5, "安装未知应用", "APK 安装器", "可选", perm.install, false, if (perm.install) null else a.openInstall)
        },
        footer = {
            PrimaryBtn("继续", a.next)
            Spacer(Modifier.height(9.dp))
            GhostBtn("全部稍后设置", a.ghost)
        },
    )
}

@Composable
private fun PermRow(idx: Int, title: String, desc: String, tag: String, on: Boolean, na: Boolean, action: (() -> Unit)?) {
    val colors = Dsh.colors
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("%02d".format(idx), fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = colors.inkFaint, modifier = Modifier.width(20.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp, color = colors.ink)
                    if (tag.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        Box(Modifier.border(1.dp, colors.hairlineStrong, RoundedCornerShape(Dsh.dimens.controlRadius)).padding(horizontal = 6.dp, vertical = 1.dp)) {
                            Text(tag, fontSize = 9.5.sp, color = colors.inkFaint)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(desc, fontSize = 10.5.sp, lineHeight = 16.sp, color = colors.inkMuted)
                if (action != null) {
                    Spacer(Modifier.height(6.dp))
                    Text("去授权  ›", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp, color = colors.accent, modifier = Modifier.dshClickable(onClick = action))
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    if (na) "不可用" else if (on) "已授权" else "未授权",
                    fontSize = 10.sp, letterSpacing = 0.3.sp, color = if (on) colors.accent else colors.inkFaint,
                )
                Spacer(Modifier.height(5.dp))
                Sw(on, na)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.hairline))
    }
}

@Composable
private fun Sw(on: Boolean, na: Boolean) {
    val colors = Dsh.colors
    val r = RoundedCornerShape(Dsh.dimens.controlRadius)
    Box(
        Modifier
            .width(38.dp)
            .height(22.dp)
            .clip(r)
            .background(if (on) colors.accent else colors.track)
            .border(1.dp, if (on) colors.accent else colors.hairlineStrong, r),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = if (on) 18.dp else 2.dp)
                .width(15.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(Dsh.dimens.controlRadius))
                .background(if (on) colors.accentInk else colors.canvasLift)
                .border(1.dp, if (on) Color.Transparent else colors.hairlineStrong, RoundedCornerShape(Dsh.dimens.controlRadius)),
        )
    }
}

// ---------------------------------------------------------------- 2 外观

@Composable
private fun ThemePage(choice: AppTheme, a: OnbActions) {
    PageScaffold(
        index = 3, total = 4, onBack = a.back, onSkip = a.skip, skipLabel = "跳过",
        kicker = "首次引导 · STEP 3", title = "挑一个外观", sub = "之后随时能改。",
        content = {
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) { ThemeTile("paper", "纸本", "米白 · 朱红", choice == AppTheme.PAPER) { a.pickTheme(AppTheme.PAPER) } }
                Box(Modifier.weight(1f)) { ThemeTile("graphite", "石墨", "深底 · 雾玉", choice == AppTheme.GRAPHITE) { a.pickTheme(AppTheme.GRAPHITE) } }
                Box(Modifier.weight(1f)) { ThemeTile("auto", "跟随系统", "按深浅自动", choice == AppTheme.SYSTEM) { a.pickTheme(AppTheme.SYSTEM) } }
            }
            Spacer(Modifier.height(16.dp))
            NoteText("跟随系统会随手机的深色模式切换。", center = true)
        },
        footer = {
            PrimaryBtn("继续", a.next)
            Spacer(Modifier.height(9.dp))
            GhostBtn("稍后设置", a.ghost)
        },
    )
}

@Composable
private fun ThemeTile(kind: String, label: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    val colors = Dsh.colors
    val shape = RoundedCornerShape(Dsh.dimens.tileRadius)
    Column(Modifier.fillMaxWidth().dshClickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(258.dp)
                .clip(shape)
                .border(1.dp, if (selected) colors.ink else colors.hairlineStrong, shape),
        ) { MiniMock(kind) }
        Spacer(Modifier.height(9.dp))
        Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp, color = colors.ink)
        Spacer(Modifier.height(3.dp))
        Text(sub, fontSize = 10.sp, color = colors.inkMuted)
        Spacer(Modifier.height(7.dp))
        if (selected) {
            Box(Modifier.clip(RoundedCornerShape(Dsh.dimens.controlRadius)).background(colors.accent).padding(horizontal = 8.dp, vertical = 2.dp)) {
                Text("已选", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = colors.accentInk)
            }
        } else {
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun MiniMock(kind: String) {
    Canvas(Modifier.fillMaxSize()) {
        val paperBg = Color(0xFFF1EDE3)
        val graphiteBg = Color(0xFF0F1214)
        when (kind) {
            "paper" -> {
                drawRect(paperBg)
                drawMiniContent(Color(0xFF151410), Color(0xFFAE4327))
            }
            "graphite" -> {
                drawRect(graphiteBg)
                drawMiniContent(Color(0xFFE9EDEC), Color(0xFF8FB3A4))
            }
            else -> {
                drawRect(paperBg, size = Size(size.width / 2f, size.height))
                drawRect(graphiteBg, topLeft = Offset(size.width / 2f, 0f), size = Size(size.width / 2f, size.height))
                drawMiniContent(Color(0xFF151410), Color(0xFFAE4327), rightLimit = size.width / 2f)
                drawMiniContent(Color(0xFFE9EDEC), Color(0xFF8FB3A4), leftStart = size.width / 2f)
            }
        }
    }
}

private fun DrawScope.drawMiniContent(fg: Color, accent: Color, leftStart: Float = 0f, rightLimit: Float = Float.MAX_VALUE) {
    val padX = 10.dp.toPx()
    val x0 = leftStart + padX
    fun w(): Float = minOf(rightLimit, size.width) - x0 - padX
    drawRect(accent, topLeft = Offset(x0, 12.dp.toPx()), size = Size(22.dp.toPx(), 22.dp.toPx()))
    drawRect(fg.copy(alpha = 0.5f), topLeft = Offset(x0, 46.dp.toPx()), size = Size(w(), 3.dp.toPx()))
    drawRect(fg.copy(alpha = 0.35f), topLeft = Offset(x0, 58.dp.toPx()), size = Size(w(), 26.dp.toPx()), style = Stroke(1.dp.toPx()))
    drawRect(fg.copy(alpha = 0.5f), topLeft = Offset(x0, 94.dp.toPx()), size = Size(w() * 0.7f, 3.dp.toPx()))
    drawRect(fg.copy(alpha = 0.35f), topLeft = Offset(x0, 106.dp.toPx()), size = Size(w() * 0.4f, 3.dp.toPx()))
    drawRect(fg.copy(alpha = 0.35f), topLeft = Offset(x0, 120.dp.toPx()), size = Size(w(), 40.dp.toPx()), style = Stroke(1.dp.toPx()))
}

// ---------------------------------------------------------------- 3 完成

@Composable
private fun DonePage(connectLabel: String, themeLabel: String, permCount: Int, a: OnbActions) {
    val colors = Dsh.colors
    PageScaffold(
        index = 4, total = 4, onBack = a.back, onSkip = null, skipLabel = "",
        kicker = "首次引导 · 完成", title = "可以开始了", sub = "之后都能在设置里改。",
        content = {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$permCount", fontFamily = titleFamily(), fontSize = 52.sp, fontWeight = FontWeight.SemiBold, color = colors.ink)
                Text(" / 5", fontSize = 20.sp, color = colors.inkMuted, modifier = Modifier.padding(bottom = 8.dp))
            }
            Spacer(Modifier.height(9.dp))
            Text("权限已开启 · 连接方式已选择", fontSize = 11.sp, color = colors.inkMuted)
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.hairlineStrong))
            KvRow("连接方式", connectLabel)
            KvRow("外观", themeLabel)
            KvRow("已开启权限", "$permCount 项")
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.hairlineStrong))
        },
        footer = {
            PrimaryBtn("进入系统工具", a.enter)
            Spacer(Modifier.height(11.dp))
            NoteText("需要重跑，可以在 设置 › 首次引导 里打开。", center = true)
        },
    )
}

@Composable
private fun KvRow(k: String, v: String) {
    val colors = Dsh.colors
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(k, fontSize = 12.sp, color = colors.inkMuted)
            Spacer(Modifier.weight(1f))
            Text(v, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp, color = colors.ink)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.hairline))
    }
}
