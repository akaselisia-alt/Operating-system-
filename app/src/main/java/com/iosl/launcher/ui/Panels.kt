package com.iosl.launcher.ui

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iosl.launcher.LauncherViewModel
import com.iosl.launcher.data.NotificationHub
import com.iosl.launcher.model.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Wrapper that slides a panel with a 0..1 progress and lets the user drag it closed. */
@Composable
fun PullPanel(
    progress: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>, height: Float, scope: CoroutineScope,
    content: @Composable BoxScope.() -> Unit,
) {
    val p = progress.value
    if (p <= 0.001f) return
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(0.38f * p))
            .pointerInput(Unit) { detectTapGestures { scope.launch { progress.animateTo(0f, spring(stiffness = 500f)) } } }
            .pointerInput(Unit) {
                detectVerticalDragGestures(onDragEnd = { scope.launch { progress.animateTo(if (progress.value > 0.6f) 1f else 0f, spring(dampingRatio = 0.85f, stiffness = 400f)) } }) { c, dy ->
                    c.consume(); scope.launch { progress.snapTo((progress.value + dy / height).coerceIn(0f, 1f)) }
                }
            },
    ) {
        Box(Modifier.fillMaxWidth().offset { IntOffset(0, (-(1f - p) * height).toInt()) }.alpha(0.2f + 0.8f * p).pointerInput(Unit) { detectTapGestures { } }, content = content)
    }
}

// ---------------------------------------------------------------- Control Centre

@Composable
fun ControlCenter(vm: LauncherViewModel, prefs: Prefs, setBrightness: (Float) -> Unit, close: () -> Unit, onLock: () -> Unit, openSettings: () -> Unit) {
    val ctx = LocalContext.current
    val haptic = LocalHaptics.current
    val sys = vm.system
    var wifi by remember { mutableStateOf(false) }
    var bt by remember { mutableStateOf(false) }
    var air by remember { mutableStateOf(false) }
    var torch by remember { mutableStateOf(false) }
    var bright by remember { mutableFloatStateOf(sys.systemBrightness()) }
    var vol by remember { mutableFloatStateOf(0f) }
    val media by NotificationHub.media.collectAsState()
    val pal = LocalPalette.current
    LaunchedEffect(Unit) {
        while (true) {
            wifi = sys.wifiOn(); bt = sys.bluetoothOn(); air = sys.airplaneOn()
            vol = sys.volume().toFloat() / sys.maxVolume().coerceAtLeast(1)
            delay(1000)
        }
    }
    DisposableEffect(Unit) { val cb = sys.registerTorch { torch = it }; onDispose { sys.unregisterTorch(cb) } }

    Column(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 16.dp).padding(top = 44.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BoxWithConstraints {
            val unit = (maxWidth - 36.dp) / 4
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // connectivity cluster
                    GlassSurface(Modifier.size(unit * 2 + 12.dp), RoundedCornerShape(32.dp), strength = 1.5f) {
                        Column(Modifier.align(Alignment.Center), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                CCRound(Icons.Rounded.AirplanemodeActive, "Airplane mode, ${if (air) "on" else "off"}", air, Ios.Orange) { sys.openAirplane(); close() }
                                CCRound(Icons.Rounded.SignalCellularAlt, "Mobile data and internet", false, Ios.Green) { sys.openInternetPanel(); close() }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                CCRound(Icons.Rounded.Wifi, "Wi-Fi, ${if (wifi) "on" else "off"}", wifi, Ios.Blue) { sys.openInternetPanel(); close() }
                                CCRound(Icons.Rounded.Bluetooth, "Bluetooth, ${if (bt) "on" else "off"}", bt, Ios.Blue) { sys.openBluetooth(); close() }
                            }
                        }
                    }
                    // now playing
                    GlassSurface(Modifier.size(unit * 2 + 12.dp), RoundedCornerShape(32.dp), strength = 1.5f) {
                        val m = media
                        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(m?.title?.ifBlank { "Playing" } ?: "Not Playing", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(m?.artist ?: "", color = Color.White.copy(0.7f), fontSize = 13.sp, maxLines = 1)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                                MediaBtn(Icons.Rounded.SkipPrevious, "Previous", m != null) { m?.controller?.transportControls?.skipToPrevious() }
                                MediaBtn(if (m?.playing == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (m?.playing == true) "Pause" else "Play", m != null) {
                                    if (m?.playing == true) m.controller.transportControls.pause() else m?.controller?.transportControls?.play()
                                }
                                MediaBtn(Icons.Rounded.SkipNext, "Next", m != null) { m?.controller?.transportControls?.skipToNext() }
                            }
                            if (m == null) Text(if (NotificationHub.hasAccess(ctx)) "Nothing is playing" else "Allow notification access for media", color = Color.White.copy(0.55f), fontSize = 11.sp)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassSlider(Icons.Rounded.WbSunny, "Brightness", bright, unit, unit * 2 + 12.dp) { bright = it; setBrightness(it.coerceIn(0.02f, 1f)) }
                    GlassSlider(Icons.AutoMirrored.Rounded.VolumeUp, "Volume", vol, unit, unit * 2 + 12.dp) { vol = it; sys.setVolume((it * sys.maxVolume()).toInt()) }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CCTile(Icons.Rounded.DarkMode, "Dark mode", pal.dark, unit, Ios.Purple) { vm.updatePrefs { it.copy(appearance = if (pal.dark) 1 else 2) } }
                            CCTile(Icons.Rounded.FlashlightOn, "Flashlight", torch, unit, Ios.Yellow) { sys.setTorch(!torch) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CCTile(Icons.Rounded.Lock, "Lock screen", false, unit, Ios.Blue) { close(); onLock() }
                            CCTile(Icons.Rounded.Notifications, "Notification access", NotificationHub.hasAccess(ctx), unit, Ios.Red) { sys.openNotificationAccess(); close() }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CCTile(Icons.Rounded.CameraAlt, "Camera", false, unit, Ios.Gray) { sys.openCamera(); close() }
                    CCTile(Icons.Rounded.Alarm, "Alarms", false, unit, Ios.Orange) { sys.openAlarms(); close() }
                    CCTile(Icons.Rounded.Calculate, "Calculator", false, unit, Ios.Gray) { sys.openCalculator(); close() }
                    CCTile(Icons.Rounded.Settings, "Launcher settings", false, unit, Ios.Gray) { close(); openSettings() }
                }
            }
        }
    }
}

@Composable
private fun CCRound(icon: ImageVector, desc: String, on: Boolean, color: Color, onClick: () -> Unit) {
    val haptic = LocalHaptics.current
    Box(
        Modifier.size(62.dp).clip(CircleShape).background(if (on) color else Color.White.copy(0.18f)).clickable(onClickLabel = desc) { haptic(false); onClick() }.semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(28.dp), tint = Color.White) }
}

@Composable
private fun MediaBtn(icon: ImageVector, desc: String, enabled: Boolean, onClick: () -> Unit) {
    Icon(icon, desc, Modifier.size(34.dp).alpha(if (enabled) 1f else 0.35f).clip(CircleShape).clickable(enabled = enabled, onClickLabel = desc) { onClick() }, tint = Color.White)
}

@Composable
private fun CCTile(icon: ImageVector, desc: String, on: Boolean, size: Dp, color: Color, onClick: () -> Unit) {
    val haptic = LocalHaptics.current
    GlassSurface(
        Modifier.size(size).clickable(onClickLabel = desc) { haptic(false); onClick() }.semantics { contentDescription = desc + if (on) ", on" else "" },
        RoundedCornerShape(26.dp), strength = if (on) 2f else 1.5f,
    ) {
        if (on) Box(Modifier.fillMaxSize().background(color.copy(0.88f)))
        Icon(icon, null, Modifier.align(Alignment.Center).size(size * 0.42f), tint = if (on && color == Ios.Yellow) Color.Black else Color.White)
    }
}

@Composable
private fun GlassSlider(icon: ImageVector, desc: String, value: Float, w: Dp, h: Dp, onChange: (Float) -> Unit) {
    var hPx by remember { mutableFloatStateOf(1f) }
    GlassSurface(
        Modifier.size(w, h).semantics { contentDescription = "$desc ${(value * 100).toInt()} percent" }
            .pointerInput(Unit) { detectTapGestures { o -> onChange((1f - o.y / hPx).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) { detectVerticalDragGestures { c, _ -> c.consume(); onChange((1f - c.position.y / hPx).coerceIn(0f, 1f)) } }
            .onSizeChanged { hPx = it.height.toFloat() },
        RoundedCornerShape(32.dp), strength = 1.5f,
    ) {
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(value.coerceIn(0f, 1f)).background(Color.White.copy(0.92f)))
        Icon(icon, null, Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp).size(26.dp), tint = if (value > 0.12f) Color(0xFF555555) else Color.White)
    }
}

// ---------------------------------------------------------------- Notification Centre

@Composable
fun NotificationCenter(vm: LauncherViewModel, close: () -> Unit, launchPkg: (String) -> Unit) {
    val ctx = LocalContext.current
    val items by NotificationHub.items.collectAsState()
    val access = remember(items) { NotificationHub.hasAccess(ctx) }
    val now by rememberNow(30_000L)
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).padding(top = 44.dp)) {
        Row(Modifier.padding(horizontal = 22.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Notification Centre", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("%02d:%02d".format(now.hour, now.minute), color = Color.White.copy(0.7f), fontSize = 15.sp)
            }
            if (items.isNotEmpty()) GlassSurface(Modifier.height(34.dp).clickable(onClickLabel = "Clear all notifications") { NotificationHub.dismissAll() }, RoundedCornerShape(17.dp), strength = 1.8f) {
                Text("Clear All", Modifier.padding(horizontal = 16.dp).align(Alignment.Center), color = Color.White, fontSize = 14.sp)
            }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!access) GlassSurface(Modifier.fillMaxWidth().clickable(onClickLabel = "Allow notification access") { vm.system.openNotificationAccess(); close() }, RoundedCornerShape(26.dp), strength = 1.8f) {
                Column(Modifier.padding(18.dp)) {
                    Text("Notifications are off", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text("Tap to allow this launcher to read your Android notifications.", color = Color.White.copy(0.8f), fontSize = 14.sp)
                }
            } else if (items.isEmpty()) Text("No Notifications", Modifier.fillMaxWidth().padding(top = 60.dp), color = Color.White.copy(0.6f), fontSize = 17.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            items.forEach { n ->
                GlassSurface(
                    Modifier.fillMaxWidth().clickable(onClickLabel = "Open ${n.appName}") { close(); try { n.intent?.send() ?: launchPkg(n.pkg) } catch (_: Exception) { launchPkg(n.pkg) } },
                    RoundedCornerShape(26.dp), strength = 1.8f,
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                        AppIconImage(n.pkg, vm, 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(n.appName.uppercase(), color = Color.White.copy(0.65f), fontSize = 11.sp)
                            Text(n.title.ifBlank { n.appName }, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (n.text.isNotBlank()) Text(n.text, color = Color.White.copy(0.88f), fontSize = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                        if (n.clearable) Icon(Icons.Rounded.Close, "Dismiss", Modifier.size(26.dp).clip(CircleShape).clickable(onClickLabel = "Dismiss") { NotificationHub.dismiss(n.key) }.padding(3.dp), tint = Color.White.copy(0.8f))
                    }
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ---------------------------------------------------------------- Dynamic Island

@Composable
fun DynamicIsland(vm: LauncherViewModel, onTap: () -> Unit) {
    var shown by remember { mutableStateOf<Triple<String, String, String?>?>(null) } // title, text, pkg
    val battery by rememberBattery()
    var wasCharging by remember { mutableStateOf(battery.charging) }
    LaunchedEffect(Unit) {
        NotificationHub.events.collect { n ->
            shown = Triple(n.title.ifBlank { n.appName }, n.text, n.pkg)
            delay(4200); shown = null
        }
    }
    LaunchedEffect(battery.charging) {
        if (battery.charging && !wasCharging) { shown = Triple("Charging", "${battery.percent}%", null); delay(3000); shown = null }
        wasCharging = battery.charging
    }
    val s = shown
    val w by animateDpAsState(if (s != null) 340.dp else 118.dp, spring(dampingRatio = 0.7f, stiffness = 380f), label = "iw")
    val h by animateDpAsState(if (s != null) 66.dp else 32.dp, spring(dampingRatio = 0.7f, stiffness = 380f), label = "ih")
    Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(top = 4.dp), contentAlignment = Alignment.TopCenter) {
        if (s != null) Row(
            Modifier.size(w, h).clip(RoundedCornerShape(h / 2)).background(Color.Black).clickable(onClickLabel = "Open notifications") { onTap() }.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (s.third != null) { AppIconImage(s.third!!, vm, 38.dp); Spacer(Modifier.width(12.dp)) }
            else Icon(Icons.Rounded.Bolt, null, Modifier.size(30.dp), tint = Ios.Green)
            Column {
                Text(s.first, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (s.second.isNotBlank()) Text(s.second, color = Color.White.copy(0.75f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
