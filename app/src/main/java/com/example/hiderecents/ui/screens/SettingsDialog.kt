package com.example.hiderecents.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.hiderecents.BuildConfig
import com.example.hiderecents.ui.components.DshAnimatedDialog
import com.example.hiderecents.ui.components.DshGhostButton
import com.example.hiderecents.ui.components.DshIcon
import com.example.hiderecents.ui.components.DshIconKind
import com.example.hiderecents.ui.components.DshSwitch
import com.example.hiderecents.ui.components.dshCanvasBackground
import com.example.hiderecents.ui.components.dshClickable
import com.example.hiderecents.ui.components.paperHeaderRule
import com.example.hiderecents.ui.theme.AppTheme
import com.example.hiderecents.ui.theme.Dsh
import com.example.hiderecents.ui.theme.MotionEase
import com.example.hiderecents.ui.theme.rememberMotionEnabled
import kotlin.math.roundToInt

/** 选中态切换用的更快动效（原 move 是 300ms，这里收到 150ms）。 */
private fun fastFloat(enabled: Boolean): androidx.compose.animation.core.AnimationSpec<Float> =
    if (enabled) tween(150, easing = MotionEase.InOut) else tween(0)

private fun fastColor(enabled: Boolean): androidx.compose.animation.core.AnimationSpec<Color> =
    if (enabled) tween(150, easing = MotionEase.InOut) else tween(0)

@Composable
fun SettingsDialog(
    theme: AppTheme,
    keepAlive: Boolean,
    statusNotification: Boolean,
    excludeFromRecents: Boolean,
    hiddenCount: Int,
    hideGuard: Boolean,
    onThemeChange: (AppTheme) -> Unit,
    onToggleKeepAlive: (Boolean) -> Unit,
    onToggleNotification: (Boolean) -> Unit,
    onToggleExclude: (Boolean) -> Unit,
    onHideGuardChange: (Boolean) -> Unit,
    connMethod: String = "shizuku",
    shizukuReady: Boolean = false,
    wirelessConnected: Boolean = false,
    gameAnimationSpeed: Boolean = false,
    gameAnimationSupported: Boolean = false,
    onToggleGameAnimationSpeed: (Boolean) -> Unit = {},
    onConnMethodChange: (String) -> Unit = {},
    onShizukuAction: () -> Unit = {},
    onWirelessAction: () -> Unit = {},
    onReplayOnboarding: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val colors = Dsh.colors
    val type = Dsh.type
    val hasPanels = Dsh.surface.hasPanels

    DshAnimatedDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(),
    ) { close ->
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 760.dp)
                .clip(RoundedCornerShape(Dsh.dimens.panelRadius))
                .background(color = colors.canvas)
                .border(1.dp, colors.hairlineStrong, RoundedCornerShape(Dsh.dimens.panelRadius))
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                // 标题
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "设置",
                        fontFamily = if (hasPanels) FontFamily.Default else FontFamily.Serif,
                        fontSize = 32.sp,
                        lineHeight = 37.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.ink,
                    )
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(Dsh.dimens.iconRadius))
                            .then(
                                if (hasPanels) Modifier.border(1.dp, colors.hairline, RoundedCornerShape(Dsh.dimens.iconRadius))
                                else Modifier,
                            )
                            .dshClickable(onClick = close),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("×", style = type.rowTitle, color = colors.inkMuted)
                    }
                }

                // 1 连接方式
                SettingSection("连接方式") {
                    RadioRow(
                        title = "Shizuku 授权",
                        desc = "一次授权长期可用，需已安装 Shizuku。",
                        selected = connMethod == "shizuku",
                        tag = "推荐",
                        state = if (shizukuReady) "已授权" else "未授权",
                        stateOk = shizukuReady,
                        link = if (shizukuReady) "" else "去授权",
                        onClick = { onConnMethodChange("shizuku") },
                        onLink = onShizukuAction,
                    )
                    RadioRow(
                        title = "无线调试",
                        desc = "用系统无线调试配对，免装其它应用。",
                        selected = connMethod == "wireless",
                        state = if (wirelessConnected) "已连接" else "未连接",
                        stateOk = wirelessConnected,
                        link = if (wirelessConnected) "" else "开始配对",
                        onClick = { onConnMethodChange("wireless") },
                        onLink = onWirelessAction,
                    )
                    SettingNote("切换后，ADB 命令与屏幕镜像等能力才会生效。")
                }

                // 2 外观
                SettingSection("外观") {
                    RadioRow(
                        "跟随系统", "浅色用纸本，深色用石墨。",
                        selected = theme == AppTheme.SYSTEM,
                    ) { onThemeChange(AppTheme.SYSTEM) }
                    RadioRow(
                        "纸本", "暖米白纸面、墨黑正文、朱红强调。",
                        selected = theme == AppTheme.PAPER,
                    ) { onThemeChange(AppTheme.PAPER) }
                    RadioRow(
                        "石墨 · 雾玉", "冷石墨软面板、雾玉绿强调。",
                        selected = theme == AppTheme.GRAPHITE,
                    ) { onThemeChange(AppTheme.GRAPHITE) }
                }

                // 3 行为
                SettingSection("行为") {
                    SwitchRow(
                        "隐藏后台卡片", "把本应用从「最近任务」里移除。",
                        checked = excludeFromRecents,
                        onCheckedChange = onToggleExclude,
                    )
                    SwitchRow(
                        "状态通知", "常驻通知显示隐藏数量与保活状态。",
                        checked = statusNotification,
                        onCheckedChange = onToggleNotification,
                    )
                    SwitchRow(
                        "后台保活", "通过 Shizuku 设置后台运行与电池白名单。",
                        checked = keepAlive,
                        tag = if (keepAlive) "" else "未就绪",
                        link = if (keepAlive) "" else "去设置",
                        onLink = { if (!keepAlive) onToggleKeepAlive(true) },
                        onCheckedChange = onToggleKeepAlive,
                    )
                    SwitchRow(
                        "游戏动画三倍速（HyperOS）",
                        "用 Shizuku 切换 debug.game.video.speed；重启后按状态重新应用。",
                        checked = gameAnimationSpeed,
                        tag = if (gameAnimationSupported) "" else "不支持",
                        onCheckedChange = { if (gameAnimationSupported) onToggleGameAnimationSpeed(it) },
                    )
                }

                // 4 隐藏策略
                SettingSection("隐藏策略") {
                    RadioRow(
                        "持续守护", "重新打开被隐藏的应用，数秒内会再次消失。",
                        selected = hideGuard,
                    ) { onHideGuardChange(true) }
                    RadioRow(
                        "仅一次生效", "只在打开开关那一刻隐藏当前任务。",
                        selected = !hideGuard,
                    ) { onHideGuardChange(false) }
                }

                // 5 引导
                SettingSection("引导") {
                    EntryRow("重新查看首次引导", "连接方式 · 权限 · 外观") {
                        close()
                        onReplayOnboarding()
                    }
                }

                // 页脚
                Spacer(Modifier.height(18.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(colors.hairlineStrong))
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "System Tool · v" + BuildConfig.VERSION_NAME,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        color = colors.inkFaint,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "已隐藏 $hiddenCount 个应用",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        color = colors.inkFaint,
                    )
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

// ---------------------------------------------------------------- 新版设置行组件

@Composable
private fun SettingSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = Dsh.colors
    val dimens = Dsh.dimens
    val hasPanels = Dsh.surface.hasPanels
    if (hasPanels) {
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(dimens.panelRadius))
                .background(Brush.verticalGradient(listOf(colors.panelTop, colors.panelBottom)))
                .border(1.dp, colors.hairlineStrong, RoundedCornerShape(dimens.panelRadius))
                .padding(horizontal = 14.dp, vertical = 4.dp),
        ) {
            Column {
                SectionLabel(title)
                Column(content = content)
            }
        }
    } else {
        Column {
            Spacer(Modifier.height(20.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.hairlineStrong))
            Spacer(Modifier.height(10.dp))
            SectionLabel(title)
            Spacer(Modifier.height(2.dp))
            Column(content = content)
        }
    }
}

@Composable
private fun SectionLabel(title: String) {
    Text(
        title,
        fontSize = 10.sp,
        letterSpacing = 1.4.sp,
        fontWeight = FontWeight.Bold,
        color = Dsh.colors.inkFaint,
        modifier = Modifier.padding(vertical = 6.dp),
    )
}

@Composable
private fun SettingNote(text: String) {
    Text(
        text,
        fontSize = 10.sp,
        lineHeight = 16.sp,
        color = Dsh.colors.inkFaint,
        modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
    )
}

@Composable
private fun Tag(text: String, filled: Boolean = false) {
    val colors = Dsh.colors
    val shape = RoundedCornerShape(Dsh.dimens.controlRadius)
    Box(
        Modifier
            .clip(shape)
            .then(
                if (filled) Modifier.background(colors.accent)
                else Modifier.border(1.dp, colors.hairlineStrong, shape),
            )
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (filled) colors.accentInk else colors.inkMuted,
        )
    }
}

@Composable
private fun RowDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Dsh.colors.hairline))
}

@Composable
private fun RadioDot(selected: Boolean) {
    val colors = Dsh.colors
    Box(
        Modifier
            .size(15.dp)
            .clip(CircleShape)
            .border(1.dp, if (selected) colors.accent else colors.hairlineStrong, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.size(7.dp).clip(CircleShape).background(colors.accent))
    }
}

@Composable
private fun RadioRow(
    title: String,
    desc: String,
    selected: Boolean,
    tag: String = "",
    state: String = "",
    stateOk: Boolean = false,
    link: String = "",
    onLink: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val colors = Dsh.colors
    val type = Dsh.type
    val hasPanels = Dsh.surface.hasPanels
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    // 纸本：选中行保留红色焦点竖线
                    if (!hasPanels && selected) {
                        drawRect(color = colors.accent, size = Size(2.dp.toPx(), size.height))
                    }
                }
                .dshClickable(onClick = onClick)
                .padding(start = if (hasPanels) 0.dp else 14.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(Modifier.padding(top = 2.dp)) { RadioDot(selected) }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = type.rowTitle, color = colors.ink)
                    if (tag.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        Tag(tag, filled = tag == "推荐")
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(desc, style = type.caption, color = colors.inkMuted)
            }
            if (state.isNotEmpty() || link.isNotEmpty()) {
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End) {
                    if (state.isNotEmpty()) {
                        Text(
                            state,
                            fontSize = 10.5.sp,
                            color = if (stateOk) colors.accent else colors.inkFaint,
                        )
                    }
                    if (link.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            link + "  ›",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                            modifier = Modifier.dshClickable { (onLink ?: onClick)() },
                        )
                    }
                }
            }
        }
        RowDivider()
    }
}

private data class RadioItem(
    val title: String,
    val desc: String,
    val tag: String = "",
    val state: String = "",
    val stateOk: Boolean = false,
    val link: String = "",
    val onLink: (() -> Unit)? = null,
)

/** 单选组：纸本用「一条共享红线」平滑滑到选中项（平移+伸缩），石墨选中行淡入底色。 */
@Composable
private fun RadioGroup(selectedIndex: Int, items: List<RadioItem>, onSelect: (Int) -> Unit) {
    val colors = Dsh.colors
    val hasPanels = Dsh.surface.hasPanels
    val motionEnabled = rememberMotionEnabled()
    val density = LocalDensity.current
    val tops = remember { mutableStateListOf<Float>() }
    val heights = remember { mutableStateListOf<Float>() }

    val targetTop = tops.getOrElse(selectedIndex) { 0f }
    val targetHeight = heights.getOrElse(selectedIndex) { 0f }
    val lineTop by animateFloatAsState(targetTop, fastFloat(motionEnabled), label = "rgTop")
    val lineHeight by animateFloatAsState(targetHeight, fastFloat(motionEnabled), label = "rgHeight")

    Box(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth()) {
            items.forEachIndexed { i, item ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { c ->
                            val y = c.positionInParent().y
                            val h = c.size.height.toFloat()
                            if (tops.size > i) {
                                if (tops[i] != y) tops[i] = y
                                if (heights[i] != h) heights[i] = h
                            } else {
                                tops.add(y)
                                heights.add(h)
                            }
                        },
                ) {
                    RadioLine(item, selected = i == selectedIndex, onClick = { onSelect(i) })
                }
            }
        }
        if (!hasPanels && lineHeight > 0.5f) {
            Box(
                Modifier
                    .offset { IntOffset(0, lineTop.roundToInt()) }
                    .width(2.dp)
                    .height(with(density) { lineHeight.toDp() })
                    .background(colors.accent),
            )
        }
    }
}

@Composable
private fun RadioLine(item: RadioItem, selected: Boolean, onClick: () -> Unit) {
    val colors = Dsh.colors
    val type = Dsh.type
    val hasPanels = Dsh.surface.hasPanels
    val motionEnabled = rememberMotionEnabled()
    val shape = RoundedCornerShape(if (hasPanels) Dsh.dimens.controlRadius else 0.dp)

    val fill by animateColorAsState(
        targetValue = if (hasPanels && selected) colors.accentDim else Color.Transparent,
        animationSpec = fastColor(motionEnabled), label = "rlFill",
    )
    val rowBorder by animateColorAsState(
        targetValue = if (hasPanels && selected) colors.accentBorder else Color.Transparent,
        animationSpec = fastColor(motionEnabled), label = "rlBorder",
    )
    val ringColor by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.hairlineStrong,
        animationSpec = fastColor(motionEnabled), label = "rlRing",
    )
    val dotScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = fastFloat(motionEnabled), label = "rlDot",
    )

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(
                    if (hasPanels) {
                        Modifier.clip(shape).background(fill).border(1.dp, rowBorder, shape)
                    } else {
                        Modifier
                    },
                )
                .dshClickable(onClick = onClick)
                .padding(start = if (hasPanels) 8.dp else 14.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                Modifier
                    .padding(top = 2.dp)
                    .size(15.dp)
                    .clip(CircleShape)
                    .border(1.dp, ringColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(7.dp)
                        .graphicsLayer {
                            scaleX = dotScale
                            scaleY = dotScale
                        }
                        .clip(CircleShape)
                        .background(colors.accent),
                )
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(item.title, style = type.rowTitle, color = colors.ink)
                    if (item.tag.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        Tag(item.tag, filled = item.tag == "推荐")
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(item.desc, style = type.caption, color = colors.inkMuted)
            }
            if (item.state.isNotEmpty() || item.link.isNotEmpty()) {
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End) {
                    if (item.state.isNotEmpty()) {
                        Text(
                            item.state,
                            fontSize = 10.5.sp,
                            color = if (item.stateOk) colors.accent else colors.inkFaint,
                        )
                    }
                    if (item.link.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            item.link + "  ›",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                            modifier = Modifier.dshClickable { (item.onLink ?: onClick)() },
                        )
                    }
                }
            }
        }
        RowDivider()
    }
}

@Composable
private fun SwitchRow(
    title: String,
    desc: String,
    checked: Boolean,
    tag: String = "",
    link: String = "",
    onLink: (() -> Unit)? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = Dsh.colors
    val type = Dsh.type
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = type.rowTitle, color = colors.ink)
                    if (tag.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        Tag(tag)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(desc, style = type.caption, color = colors.inkMuted)
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                if (link.isNotEmpty()) {
                    Text(
                        link + "  ›",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent,
                        modifier = Modifier.dshClickable { (onLink ?: {}).invoke() },
                    )
                    Spacer(Modifier.height(5.dp))
                }
                DshSwitch(checked = checked, onCheckedChange = onCheckedChange)
            }
        }
        RowDivider()
    }
}

@Composable
private fun EntryRow(title: String, desc: String, onClick: () -> Unit) {
    val colors = Dsh.colors
    val type = Dsh.type
    Row(
        Modifier.fillMaxWidth().dshClickable(onClick = onClick).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = type.rowTitle, color = colors.ink)
            Spacer(Modifier.height(4.dp))
            Text(desc, style = type.caption, color = colors.inkFaint)
        }
        Spacer(Modifier.width(12.dp))
        DshIcon(DshIconKind.CHEVRON, iconSize = 12.dp, tint = colors.inkFaint)
    }
}

// ---------------------------------------------------------------- 后台保活引导弹窗（保持不变）

@Composable
fun KeepAliveGuideDialog(
    batteryOk: Boolean,
    autoStartOk: Boolean,
    autoStartUnknown: Boolean,
    manualAutoStart: Boolean,
    powerPolicyNeeded: Boolean,
    powerPolicyOk: Boolean,
    onOpenBatterySettings: () -> Unit,
    onOpenAutoStartSettings: () -> Unit,
    onManualAutoStartChange: (Boolean) -> Unit,
    onOpenPowerPolicySettings: () -> Unit,
    onManualPowerPolicyChange: (Boolean) -> Unit,
    onRecheck: () -> Unit,
    onFinish: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = Dsh.colors
    val type = Dsh.type
    val allOk = batteryOk && autoStartOk && (!powerPolicyNeeded || powerPolicyOk)

    DshAnimatedDialog(onDismissRequest = onDismiss, properties = DialogProperties()) { close ->
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dsh.dimens.panelRadius))
                .background(color = colors.canvas)
                .border(1.dp, colors.hairlineStrong, RoundedCornerShape(Dsh.dimens.panelRadius))
                .padding(20.dp),
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("后台保活设置", style = type.h2, color = colors.ink)
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .dshClickable(scaleOnPress = false, onClick = close),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("×", style = type.rowTitle, color = colors.inkMuted)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (allOk) "设置都已就绪，点「完成」即可开启保活" else "请先把下面几项都设置好，保活开关才会真正打开",
                    style = type.caption,
                    color = colors.inkFaint,
                )
                Spacer(Modifier.height(18.dp))

                KeepAliveGuideRow(
                    title = "电池优化",
                    desc = "关闭对本应用的电池优化",
                    ok = batteryOk,
                    onOpen = onOpenBatterySettings,
                )
                Spacer(Modifier.height(12.dp))
                KeepAliveGuideRow(
                    title = "自启动",
                    desc = "允许本应用后台自启动",
                    ok = autoStartOk,
                    onOpen = onOpenAutoStartSettings,
                )

                if (powerPolicyNeeded) {
                    Spacer(Modifier.height(12.dp))
                    KeepAliveGuideRow(
                        title = "省电策略",
                        desc = "系统把它设成了「智能限制后台运行」，会连同后台联网一起掐掉",
                        ok = powerPolicyOk,
                        onOpen = onOpenPowerPolicySettings,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("我已把省电策略设为「无限制」", style = type.rowTitle, color = colors.ink)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "应用信息 → 省电策略 → 无限制；设完请重启一次本应用",
                                style = type.caption,
                                color = colors.inkFaint,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        DshSwitch(checked = powerPolicyOk, onCheckedChange = onManualPowerPolicyChange)
                    }
                }

                if (autoStartUnknown) {
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("我已手动允许自启动", style = type.rowTitle, color = colors.ink)
                            Spacer(Modifier.height(4.dp))
                            Text("本机读不到自启动状态，请自行确认后打开", style = type.caption, color = colors.inkFaint)
                        }
                        Spacer(Modifier.width(12.dp))
                        DshSwitch(checked = manualAutoStart, onCheckedChange = onManualAutoStartChange)
                    }
                }

                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) {
                        DshGhostButton(
                            text = "重新检测",
                            onClick = onRecheck,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Box(Modifier.weight(1f)) {
                        DshGhostButton(
                            text = if (allOk) "完成" else "稍后再说",
                            onClick = { if (allOk) onFinish() else onDismiss() },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KeepAliveGuideRow(
    title: String,
    desc: String,
    ok: Boolean,
    onOpen: () -> Unit,
) {
    val colors = Dsh.colors
    val type = Dsh.type
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = type.rowTitle, color = colors.ink)
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (ok) "已设置" else desc,
                style = type.caption,
                color = if (ok) colors.accent else colors.inkFaint,
            )
        }
        Spacer(Modifier.width(12.dp))
        DshGhostButton(text = if (ok) "已开启" else "去设置", onClick = onOpen)
    }
}

// ---------------------------------------------------------------- 独立整页版（Activity 用）

@Composable
fun SettingsScreen(
    theme: AppTheme,
    keepAlive: Boolean,
    statusNotification: Boolean,
    excludeFromRecents: Boolean,
    hiddenCount: Int,
    hideGuard: Boolean,
    connMethod: String,
    shizukuReady: Boolean,
    wirelessConnected: Boolean,
    gameAnimationSpeed: Boolean = false,
    gameAnimationSupported: Boolean = false,
    onToggleGameAnimationSpeed: (Boolean) -> Unit = {},
    onBack: () -> Unit,
    onThemeChange: (AppTheme) -> Unit,
    onToggleKeepAlive: (Boolean) -> Unit,
    onToggleNotification: (Boolean) -> Unit,
    onToggleExclude: (Boolean) -> Unit,
    onHideGuardChange: (Boolean) -> Unit,
    onConnMethodChange: (String) -> Unit,
    onShizukuAction: () -> Unit,
    onWirelessAction: () -> Unit,
    onReplayOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Dsh.colors
    val hasPanels = Dsh.surface.hasPanels
    val dimens = Dsh.dimens
    Box(modifier.fillMaxSize().dshCanvasBackground()) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = dimens.screenPadding),
        ) {
            Spacer(Modifier.height(4.dp))
            Row(
                Modifier.fillMaxWidth().height(56.dp).paperHeaderRule(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(dimens.iconRadius))
                        .dshClickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    DshIcon(DshIconKind.BACK, iconSize = 15.dp, tint = colors.inkMuted)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "设置",
                        fontFamily = if (hasPanels) FontFamily.Default else FontFamily.Serif,
                        fontSize = 30.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.ink,
                    )
                }
            }
            Spacer(Modifier.height(if (hasPanels) dimens.gapM else 6.dp))

            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                SettingSection("连接方式") {
                    RadioGroup(
                        selectedIndex = if (connMethod == "wireless") 1 else 0,
                        items = listOf(
                            RadioItem(
                                "Shizuku 授权", "一次授权长期可用，需已安装 Shizuku。",
                                tag = "推荐",
                                state = if (shizukuReady) "已授权" else "未授权", stateOk = shizukuReady,
                                link = if (shizukuReady) "" else "去授权", onLink = onShizukuAction,
                            ),
                            RadioItem(
                                "无线调试", "用系统无线调试配对，免装其它应用。",
                                state = if (wirelessConnected) "已连接" else "未连接", stateOk = wirelessConnected,
                                link = if (wirelessConnected) "" else "开始配对", onLink = onWirelessAction,
                            ),
                        ),
                        onSelect = { idx -> onConnMethodChange(if (idx == 1) "wireless" else "shizuku") },
                    )
                    SettingNote("切换后，ADB 命令与屏幕镜像等能力才会生效。")
                }

                SettingSection("外观") {
                    RadioGroup(
                        selectedIndex = when (theme) {
                            AppTheme.SYSTEM -> 0
                            AppTheme.PAPER -> 1
                            else -> 2
                        },
                        items = listOf(
                            RadioItem("跟随系统", "浅色用纸本，深色用石墨。"),
                            RadioItem("纸本", "暖米白纸面、墨黑正文、朱红强调。"),
                            RadioItem("石墨 · 雾玉", "冷石墨软面板、雾玉绿强调。"),
                        ),
                        onSelect = { idx ->
                            onThemeChange(
                                when (idx) {
                                    0 -> AppTheme.SYSTEM
                                    1 -> AppTheme.PAPER
                                    else -> AppTheme.GRAPHITE
                                },
                            )
                        },
                    )
                }

                SettingSection("行为") {
                    SwitchRow(
                        "隐藏后台卡片", "把本应用从「最近任务」里移除。",
                        checked = excludeFromRecents, onCheckedChange = onToggleExclude,
                    )
                    SwitchRow(
                        "状态通知", "常驻通知显示隐藏数量与保活状态。",
                        checked = statusNotification, onCheckedChange = onToggleNotification,
                    )
                    SwitchRow(
                        "后台保活", "通过 Shizuku 设置后台运行与电池白名单。",
                        checked = keepAlive,
                        tag = if (keepAlive) "" else "未就绪",
                        link = if (keepAlive) "" else "去设置",
                        onLink = { if (!keepAlive) onToggleKeepAlive(true) },
                        onCheckedChange = onToggleKeepAlive,
                    )
                    SwitchRow(
                        "游戏动画三倍速（HyperOS）",
                        "用 Shizuku 切换 debug.game.video.speed；重启后按状态重新应用。",
                        checked = gameAnimationSpeed,
                        tag = if (gameAnimationSupported) "" else "不支持",
                        onCheckedChange = { if (gameAnimationSupported) onToggleGameAnimationSpeed(it) },
                    )
                }

                SettingSection("隐藏策略") {
                    RadioGroup(
                        selectedIndex = if (hideGuard) 0 else 1,
                        items = listOf(
                            RadioItem("持续守护", "重新打开被隐藏的应用，数秒内会再次消失。"),
                            RadioItem("仅一次生效", "只在打开开关那一刻隐藏当前任务。"),
                        ),
                        onSelect = { idx -> onHideGuardChange(idx == 0) },
                    )
                }

                SettingSection("引导") {
                    EntryRow("重新查看首次引导", "连接方式 · 权限 · 外观") { onReplayOnboarding() }
                }

                Spacer(Modifier.height(18.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(colors.hairlineStrong))
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "System Tool · v" + BuildConfig.VERSION_NAME,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        color = colors.inkFaint,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "已隐藏 $hiddenCount 个应用",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        color = colors.inkFaint,
                    )
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

