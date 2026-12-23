package com.iosl.launcher.ui

import android.app.AlarmManager
import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iosl.launcher.LauncherViewModel
import com.iosl.launcher.data.NotificationHub
import com.iosl.launcher.model.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.format.TextStyle as DTS
import java.util.Locale
import kotlin.math.abs

val LockColors = listOf(Color.White, Color(0xFFFFE082), Color(0xFFFFB3C7), Color(0xFF9CCBFF), Color(0xFFA5F0B8), Color(0xFFFFC38A))

/** Wallpaper with a gentle horizontal parallax while paging. */
@Composable
fun WallpaperLayer(wall: WallState?, parallax: Float, includeFg: Boolean, modifier: Modifier = Modifier) {
    val pal = LocalPalette.current
    val root = LocalRootSize.current
    Canvas(modifier.fillMaxSize()) {
        if (wall == null) { drawRect(Color.Black); return@Canvas }
        val sh = (parallax * -26.dp.toPx())
        val dst = IntSize((root.width * 1.1f).toInt(), root.height)
        val off = IntOffset((sh - root.width * 0.05f).toInt(), 0)
        drawImage(wall.bg, dstOffset = off, dstSize = dst, filterQuality = FilterQuality.Medium)
        if (includeFg) wall.fg?.let { drawImage(it, dstOffset = off, dstSize = dst, filterQuality = FilterQuality.Medium) }
        if (pal.dark) drawRect(Color.Black.copy(0.30f))
    }
}

@Composable
fun ForegroundLayer(wall: WallState) {
    val root = LocalRootSize.current
    val fg = wall.fg ?: return
    Canvas(Modifier.fillMaxSize()) {
        val dst = IntSize((root.width * 1.1f).toInt(), root.height)
        drawImage(fg, dstOffset = IntOffset((-root.width * 0.05f).toInt(), 0), dstSize = dst, filterQuality = FilterQuality.Medium)
    }
}

@Composable
fun LockScreen(
    vm: LauncherViewModel, prefs: Prefs, wall: WallState?, lockY: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    scope: CoroutineScope, height: Float, onUnlock: () -> Unit,
) {
    val ctx = LocalContext.current
    val haptic = LocalHaptics.current
    val now by rememberNow()
    val battery by rememberBattery()
    val notifs by NotificationHub.items.collectAsState()
    val access = remember(notifs) { NotificationHub.hasAccess(ctx) }
    var torch by remember { mutableStateOf(false) }
    var customize by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        val cb = vm.system.registerTorch { torch = it }
        onDispose { vm.system.unregisterTorch(cb) }
    }
    val alarm = remember(now.minute) {
        (ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager).nextAlarmClock?.triggerTime?.let {
            java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(it), java.time.ZoneId.systemDefault()).let { t -> "%02d:%02d".format(t.hour, t.minute) }
        }
    }
    val weight = when (prefs.lockWeight) { 0 -> FontWeight.Light; 1 -> FontWeight.SemiBold; else -> FontWeight.Black }
    val color = LockColors[prefs.lockColor.coerceIn(0, LockColors.lastIndex)]
    val progress = (-lockY.value / height).coerceIn(0f, 1f)

    Box(
        Modifier.fillMaxSize().offset { IntOffset(0, lockY.value.toInt()) }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            if (lockY.value < -height * 0.22f) { haptic(true); onUnlock() }
                            else lockY.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium))
                        }
                    },
                    onDragCancel = { scope.launch { lockY.animateTo(0f) } },
                ) { c, dy -> c.consume(); scope.launch { lockY.snapTo((lockY.value + dy).coerceIn(-height, 0f)) } }
            }
            .pointerInput(Unit) { detectTapGestures(onLongPress = { haptic(true); customize = true }) },
    ) {
        WallpaperLayer(wall, 0f, includeFg = false)
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).alpha(1f - progress * 0.6f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(56.dp))
            Text(
                now.dayOfWeek.getDisplayName(DTS.FULL, Locale.getDefault()) + ", " + now.month.getDisplayName(DTS.FULL, Locale.getDefault()) + " " + now.dayOfMonth,
                color = color.copy(0.92f), fontSize = 19.sp, fontWeight = FontWeight.SemiBold,
            )
            Text(
                "%d:%02d".format(if (now.hour % 12 == 0) 12 else now.hour % 12, now.minute).let { if (android.text.format.DateFormat.is24HourFormat(ctx)) "%02d:%02d".format(now.hour, now.minute) else it },
                style = TextStyle(
                    brush = if (color == Color.White) Brush.verticalGradient(listOf(Color.White, Color.White.copy(0.72f))) else Brush.verticalGradient(listOf(color, color.copy(0.75f))),
                    fontSize = 104.sp, fontWeight = weight, letterSpacing = (-3).sp,
                ),
                modifier = Modifier.semantics { contentDescription = "Time ${now.hour} ${now.minute}" },
            )
            if (prefs.lockWidgets) Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassSurface(Modifier.height(44.dp), RoundedCornerShape(22.dp), strength = 1.4f) {
                    Text((if (battery.charging) "⚡ " else "🔋 ") + "${battery.percent}%", Modifier.padding(horizontal = 16.dp).align(Alignment.Center), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
                if (alarm != null) GlassSurface(Modifier.height(44.dp), RoundedCornerShape(22.dp), strength = 1.4f) {
                    Text("⏰ $alarm", Modifier.padding(horizontal = 16.dp).align(Alignment.Center), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.weight(1f))
            // notifications
            Column(Modifier.padding(horizontal = 14.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!access) GlassSurface(Modifier.fillMaxWidth().clickable(onClickLabel = "Allow notification access") { vm.system.openNotificationAccess() }, RoundedCornerShape(24.dp), strength = 1.5f) {
                    Text("Allow notification access to see notifications here", Modifier.padding(16.dp), color = Color.White, fontSize = 14.sp)
                }
                notifs.take(3).forEach { n ->
                    GlassSurface(
                        Modifier.fillMaxWidth().clickable(onClickLabel = "Open ${n.appName}") { onUnlock(); try { n.intent?.send() } catch (_: Exception) {} },
                        RoundedCornerShape(24.dp), strength = 1.5f,
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            AppIconImage(n.pkg, vm, 38.dp)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(n.title.ifBlank { n.appName }, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                if (n.text.isNotBlank()) Text(n.text, color = Color.White.copy(0.85f), fontSize = 14.sp, maxLines = 2)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassCircleButton(Icons.Rounded.FlashlightOn, if (torch) "Turn flashlight off" else "Turn flashlight on", 56.dp, torch, Color(0xFFFFD60A)) { vm.system.setTorch(!torch) }
                Spacer(Modifier.weight(1f))
                GlassCircleButton(Icons.Rounded.CameraAlt, "Camera", 56.dp) { vm.system.openCamera() }
            }
            Spacer(Modifier.height(12.dp))
            Text("Swipe up to unlock", color = Color.White.copy(0.7f), fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.width(134.dp).height(5.dp).background(Color.White.copy(0.9f), CircleShape))
            Spacer(Modifier.height(10.dp).windowInsetsPadding(WindowInsets.navigationBars))
        }
        // depth effect: the subject stands in front of the clock
        if (prefs.lockDepth && wall?.fg != null) ForegroundLayer(wall)
        if (customize) LockCustomizer(vm, prefs) { customize = false }
    }
}

@Composable
private fun LockCustomizer(vm: LauncherViewModel, prefs: Prefs, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(0.4f)).pointerInput(Unit) { detectTapGestures { onClose() } }, contentAlignment = Alignment.BottomCenter) {
        GlassSurface(Modifier.fillMaxWidth().padding(10.dp).pointerInput(Unit) { detectTapGestures { } }, RoundedCornerShape(36.dp), strength = 2.4f) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Customize Lock Screen", Modifier.weight(1f), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Done", Modifier.clickable(onClickLabel = "Done") { onClose() }, color = Color(0xFF64B5FF), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
                Text("Clock color", color = Color.White.copy(0.7f), fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LockColors.forEachIndexed { i, c ->
                        Box(
                            Modifier.size(36.dp).background(c, CircleShape).then(if (prefs.lockColor == i) Modifier.padding(0.dp) else Modifier)
                                .clickable(onClickLabel = "Clock color ${i + 1}") { vm.updatePrefs { it.copy(lockColor = i) } },
                        ) { if (prefs.lockColor == i) Box(Modifier.align(Alignment.Center).size(14.dp).background(Color.Black.copy(0.55f), CircleShape)) }
                    }
                }
                Text("Clock weight", color = Color.White.copy(0.7f), fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Light", "Bold", "Heavy").forEachIndexed { i, n ->
                        val on = prefs.lockWeight == i
                        Box(Modifier.weight(1f).height(38.dp).background(if (on) Color.White else Color.White.copy(0.18f), RoundedCornerShape(19.dp)).clickable(onClickLabel = n) { vm.updatePrefs { it.copy(lockWeight = i) } }, contentAlignment = Alignment.Center) {
                            Text(n, color = if (on) Color.Black else Color.White, fontSize = 15.sp)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Depth effect", Modifier.weight(1f), color = Color.White, fontSize = 16.sp)
                    IosSwitch(prefs.lockDepth, { v -> vm.updatePrefs { it.copy(lockDepth = v) } }, "Depth effect")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Widgets", Modifier.weight(1f), color = Color.White, fontSize = 16.sp)
                    IosSwitch(prefs.lockWidgets, { v -> vm.updatePrefs { it.copy(lockWidgets = v) } }, "Lock screen widgets")
                }
                Text("Change the wallpaper in Settings › Wallpaper.", color = Color.White.copy(0.6f), fontSize = 12.sp)
            }
        }
    }
}
