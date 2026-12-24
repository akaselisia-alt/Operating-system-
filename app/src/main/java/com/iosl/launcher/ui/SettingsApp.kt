package com.iosl.launcher.ui

import android.content.Intent
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iosl.launcher.LauncherViewModel
import com.iosl.launcher.data.NotificationHub
import com.iosl.launcher.data.Virtual
import com.iosl.launcher.model.*
import kotlinx.coroutines.delay

@Composable
fun SettingsApp(vm: LauncherViewModel, prefs: Prefs, apps: Map<String, AppEntry>, layout: Layout, setBrightness: (Float) -> Unit, onClose: () -> Unit) {
    val pal = LocalPalette.current
    val ctx = LocalContext.current
    val sys = vm.system
    var page by remember { mutableStateOf("root") }
    var confirmReset by remember { mutableStateOf(false) }
    var wifi by remember { mutableStateOf(false) }
    var bt by remember { mutableStateOf(false) }
    var air by remember { mutableStateOf(false) }
    var access by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { wifi = sys.wifiOn(); bt = sys.bluetoothOn(); air = sys.airplaneOn(); access = NotificationHub.hasAccess(ctx); delay(1000) } }
    BackHandler { if (page == "root") onClose() else page = if (page == "hidden") "home" else "root" }

    val title = mapOf("display" to "Display & Brightness", "wallpaper" to "Wallpaper", "home" to "Home Screen & App Library", "lock" to "Lock Screen",
        "access" to "Accessibility", "about" to "About", "hidden" to "Hidden Apps")
    Box(Modifier.fillMaxSize().background(pal.pageBg).pointerInput(Unit) { detectTapGestures { } }) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).windowInsetsPadding(WindowInsets.navigationBars)) {
            Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (page == "root") LiquidButton({ onClose() }, label = "Close") { Text("Close", color = Ios.Blue, fontSize = 16.sp, fontWeight = FontWeight.Medium) } else Text(
                    "‹ " + (if (page == "hidden") "Back" else "Settings"),
                    Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Back") { page = if (page == "hidden") "home" else "root" }.padding(horizontal = 10.dp, vertical = 8.dp),
                    color = Ios.Blue, fontSize = 17.sp,
                )
                if (false) Text(
                    if (page == "root") "Close" else "‹ " + (if (page == "hidden") "Back" else "Settings"),
                    Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Back") { if (page == "root") onClose() else page = if (page == "hidden") "home" else "root" }.padding(horizontal = 10.dp, vertical = 8.dp),
                    color = Ios.Blue, fontSize = 17.sp,
                )
                Spacer(Modifier.weight(1f))
                if (page != "root") Text(title[page] ?: "", color = pal.label, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f)); Spacer(Modifier.width(60.dp))
            }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 110.dp)) {
                when (page) {
                    "root" -> {
                        Text("Settings", Modifier.padding(start = 20.dp, bottom = 10.dp), color = pal.label, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                        GroupCard(Modifier.padding(bottom = 18.dp)) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                AppIconImage(Virtual.SETTINGS, vm, 58.dp)
                                Spacer(Modifier.width(14.dp))
                                Column { Text("iOS 26 Launcher", color = pal.label, fontSize = 20.sp, fontWeight = FontWeight.SemiBold); Text("Home Screen, Lock Screen and widgets", color = pal.secondary, fontSize = 13.sp) }
                            }
                        }
                        GroupCard {
                            Row26("Airplane Mode", value = if (air) "On" else "Off", tint = Ios.Orange, icon = Icons.Rounded.AirplanemodeActive, showChevron = true) { sys.openAirplane() }
                            Hairline(60.dp)
                            Row26("Wi-Fi", value = if (wifi) "On" else "Off", tint = Ios.Blue, icon = Icons.Rounded.Wifi, showChevron = true) { sys.openInternetPanel() }
                            Hairline(60.dp)
                            Row26("Bluetooth", value = if (bt) "On" else "Off", tint = Ios.Blue, icon = Icons.Rounded.Bluetooth, showChevron = true) { sys.openBluetooth() }
                        }
                        Spacer(Modifier.height(18.dp))
                        GroupCard {
                            Row26("Notifications", value = if (access) "Allowed" else "Off", tint = Ios.Red, icon = Icons.Rounded.Notifications, showChevron = true) { sys.openNotificationAccess() }
                        }
                        Spacer(Modifier.height(18.dp))
                        GroupCard {
                            Row26("Display & Brightness", tint = Ios.Blue, icon = Icons.Rounded.WbSunny, showChevron = true) { page = "display" }
                            Hairline(60.dp)
                            Row26("Wallpaper", tint = Ios.Purple, icon = Icons.Rounded.Wallpaper, showChevron = true) { page = "wallpaper" }
                            Hairline(60.dp)
                            Row26("Home Screen & App Library", tint = Ios.Blue, icon = Icons.Rounded.Apps, showChevron = true) { page = "home" }
                            Hairline(60.dp)
                            Row26("Lock Screen", tint = Ios.Gray, icon = Icons.Rounded.Lock, showChevron = true) { page = "lock" }
                            Hairline(60.dp)
                            Row26("Accessibility", tint = Ios.Blue, icon = Icons.Rounded.Accessibility, showChevron = true) { page = "access" }
                        }
                        Spacer(Modifier.height(18.dp))
                        GroupCard {
                            Row26("Default Launcher", tint = Ios.Green, icon = Icons.Rounded.Home, showChevron = true) { sys.openDefaultHome() }
                            Hairline(60.dp)
                            Row26("About", tint = Ios.Gray, icon = Icons.Rounded.Info, showChevron = true) { page = "about" }
                        }
                    }
                    "display" -> {
                        SectionHeader("Appearance")
                        Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf("Light" to 1, "Dark" to 2, "Automatic" to 0).forEach { (n, v) ->
                                val on = prefs.appearance == v
                                Column(
                                    Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(pal.groupBg).then(if (on) Modifier.border(2.dp, Ios.Blue, RoundedCornerShape(20.dp)) else Modifier)
                                        .clickable(onClickLabel = "$n appearance") { vm.updatePrefs { it.copy(appearance = v) } }.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(Modifier.size(54.dp, 78.dp).clip(RoundedCornerShape(10.dp)).background(if (v == 1) Color(0xFFF2F2F7) else if (v == 2) Color(0xFF1C1C1E) else Color.Gray))
                                    Spacer(Modifier.height(8.dp)); Text(n, color = pal.label, fontSize = 14.sp)
                                }
                            }
                        }
                        SectionHeader("Brightness")
                        GroupCard {
                            var b by remember { mutableFloatStateOf(sys.systemBrightness()) }
                            Box(Modifier.padding(16.dp)) { IosSlider(b, "Brightness") { b = it; setBrightness(it.coerceIn(0.02f, 1f)) } }
                        }
                        Text("This adjusts the brightness while the launcher is open. Android keeps system brightness under its own control.", Modifier.padding(horizontal = 32.dp, vertical = 8.dp), color = pal.secondary, fontSize = 13.sp)
                    }
                    "wallpaper" -> {
                        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) vm.setPhotoWallpaper(uri) { } }
                        val thumbs = remember { List(Wallpapers.names.size) { i -> Wallpapers.render(i, 135, 292).let { (bg, fg) -> android.graphics.Bitmap.createBitmap(135, 292, android.graphics.Bitmap.Config.ARGB_8888).also { b -> android.graphics.Canvas(b).apply { drawBitmap(bg, 0f, 0f, null); fg?.let { drawBitmap(it, 0f, 0f, null) } } } } } }
                        SectionHeader("Choose a wallpaper")
                        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            thumbs.indices.chunked(3).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    row.forEach { i ->
                                        val on = !prefs.customWallpaper && prefs.wallpaper == i
                                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Image(
                                                thumbs[i].asImageBitmap(), Wallpapers.names[i] + " wallpaper",
                                                Modifier.fillMaxWidth().aspectRatio(0.46f).clip(RoundedCornerShape(16.dp)).then(if (on) Modifier.border(3.dp, Ios.Blue, RoundedCornerShape(16.dp)) else Modifier)
                                                    .clickable(onClickLabel = "Use ${Wallpapers.names[i]}") { vm.updatePrefs { it.copy(wallpaper = i, customWallpaper = false, lockDepth = true) } },
                                                contentScale = ContentScale.Crop,
                                            )
                                            Text(Wallpapers.names[i], color = pal.secondary, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                                        }
                                    }
                                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        GroupCard { Row26("Choose Photo…", tint = Ios.Green, icon = Icons.Rounded.Image, showChevron = true) { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } }
                        Text("The depth effect works with the built-in wallpapers: the subject passes in front of the lock-screen clock.", Modifier.padding(horizontal = 32.dp, vertical = 8.dp), color = pal.secondary, fontSize = 13.sp)
                    }
                    "home" -> {
                        SectionHeader("Home Screen")
                        GroupCard {
                            Row26("Show Icon Labels", trailing = { IosSwitch(prefs.showLabels, { v -> vm.updatePrefs { it.copy(showLabels = v) } }, "Show icon labels") })
                            Hairline()
                            Row26("Larger Icons", trailing = { IosSwitch(prefs.largeIcons, { v -> vm.updatePrefs { it.copy(largeIcons = v) } }, "Larger icons") })
                            Hairline()
                            Row26("Hidden Apps", value = "${layout.hidden.size}", showChevron = true) { page = "hidden" }
                        }
                        SectionHeader("Layout")
                        GroupCard { Row26("Reset Home Screen Layout", destructive = true) { confirmReset = true } }
                    }
                    "hidden" -> {
                        if (layout.hidden.isEmpty()) Text("No hidden apps. Long-press an icon and choose “Remove from Home Screen” to hide it from the Home Screen; it stays in the App Library.", Modifier.padding(24.dp), color = pal.secondary, fontSize = 15.sp)
                        else GroupCard(Modifier.padding(top = 16.dp)) {
                            layout.hidden.toList().sortedBy { apps[it]?.label ?: it }.forEachIndexed { i, p ->
                                if (i > 0) Hairline(70.dp)
                                Row26(apps[p]?.label ?: p, value = "Add", icon = null, trailing = null) { vm.mutateLayout { LayoutOps.showApp(it, p) } }
                            }
                        }
                    }
                    "lock" -> {
                        SectionHeader("Clock color")
                        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            LockColors.forEachIndexed { i, c ->
                                Box(Modifier.size(38.dp).background(c, CircleShape).border(if (prefs.lockColor == i) 3.dp else 1.dp, if (prefs.lockColor == i) Ios.Blue else pal.separator, CircleShape).clickable(onClickLabel = "Clock color ${i + 1}") { vm.updatePrefs { it.copy(lockColor = i) } })
                            }
                        }
                        SectionHeader("Clock weight")
                        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Light", "Bold", "Heavy").forEachIndexed { i, n ->
                                val on = prefs.lockWeight == i
                                Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(20.dp)).background(if (on) Ios.Blue else pal.groupBg).clickable(onClickLabel = n) { vm.updatePrefs { it.copy(lockWeight = i) } }, contentAlignment = Alignment.Center) { Text(n, color = if (on) Color.White else pal.label, fontSize = 15.sp) }
                            }
                        }
                        SectionHeader("Options")
                        GroupCard {
                            Row26("Depth Effect", trailing = { IosSwitch(prefs.lockDepth, { v -> vm.updatePrefs { it.copy(lockDepth = v) } }, "Depth effect") })
                            Hairline()
                            Row26("Lock Screen Widgets", trailing = { IosSwitch(prefs.lockWidgets, { v -> vm.updatePrefs { it.copy(lockWidgets = v) } }, "Lock screen widgets") })
                        }
                        Text("Tip: touch and hold the Lock Screen to customize it directly. This lock screen is part of the launcher and does not replace Android's secure lock screen.", Modifier.padding(horizontal = 32.dp, vertical = 8.dp), color = pal.secondary, fontSize = 13.sp)
                    }
                    "access" -> {
                        SectionHeader("Motion")
                        GroupCard {
                            Row26("Reduce Motion", subtitle = "Turns off jiggle and spring effects", trailing = { IosSwitch(prefs.reduceMotion, { v -> vm.updatePrefs { it.copy(reduceMotion = v) } }, "Reduce motion") })
                            Hairline()
                            Row26("Haptic Feedback", trailing = { IosSwitch(prefs.haptics, { v -> vm.updatePrefs { it.copy(haptics = v) } }, "Haptic feedback") })
                        }
                        SectionHeader("Display")
                        GroupCard {
                            Row26("Larger Icons", trailing = { IosSwitch(prefs.largeIcons, { v -> vm.updatePrefs { it.copy(largeIcons = v) } }, "Larger icons") })
                            Hairline()
                            Row26("Android Accessibility Settings", showChevron = true) { sys.openAccessibility() }
                        }
                        Text("Text follows the system font size. All icons, tiles and controls have screen-reader labels.", Modifier.padding(horizontal = 32.dp, vertical = 8.dp), color = pal.secondary, fontSize = 13.sp)
                    }
                    "about" -> {
                        val ver = remember { try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName } catch (e: Exception) { "1.0" } }
                        val isHome = remember {
                            val r = ctx.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
                            r?.activityInfo?.packageName == ctx.packageName
                        }
                        SectionHeader("This launcher")
                        GroupCard {
                            Row26("Version", value = ver ?: "1.0"); Hairline()
                            Row26("Default launcher", value = if (isHome) "Yes" else "No"); Hairline()
                            Row26("Installed apps", value = "${apps.count { !it.value.virtual }}"); Hairline()
                            Row26("Notification access", value = if (access) "Allowed" else "Off")
                        }
                        SectionHeader("Device")
                        GroupCard {
                            Row26("Model", value = Build.MODEL); Hairline()
                            Row26("Android", value = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                        }
                        Text("An independent iOS 26-inspired launcher. It does not contain Apple code or assets.", Modifier.padding(horizontal = 32.dp, vertical = 8.dp), color = pal.secondary, fontSize = 13.sp)
                    }
                }
            }
        }

        val tabPages = listOf("root", "display", "wallpaper", "home", "lock")
        val tabSpecs = remember { listOf(TabSpec(Icons.Rounded.Settings, "General"), TabSpec(Icons.Rounded.WbSunny, "Display"), TabSpec(Icons.Rounded.Wallpaper, "Wallpaper"), TabSpec(Icons.Rounded.Apps, "Home"), TabSpec(Icons.Rounded.Lock, "Lock")) }
        LiquidBottomTabs(
            tabSpecs, selected = when (page) { "display" -> 1; "wallpaper" -> 2; "home", "hidden" -> 3; "lock" -> 4; else -> 0 }, onSelect = { page = tabPages[it] },
            modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 20.dp, vertical = 12.dp).fillMaxWidth(),
        )
        if (confirmReset) Box(Modifier.fillMaxSize().background(Color.Black.copy(0.4f)).pointerInput(Unit) { detectTapGestures { confirmReset = false } }, contentAlignment = Alignment.Center) {
            Column(Modifier.width(280.dp).clip(RoundedCornerShape(26.dp)).background(pal.groupBg).padding(20.dp).pointerInput(Unit) { detectTapGestures { } }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Reset Home Screen Layout?", color = pal.label, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text("Icons, folders, widgets and hidden apps return to their defaults.", Modifier.padding(vertical = 8.dp), color = pal.secondary, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(21.dp)).background(pal.separator.copy(0.2f)).clickable(onClickLabel = "Cancel") { confirmReset = false }, contentAlignment = Alignment.Center) { Text("Cancel", color = Ios.Blue, fontSize = 16.sp) }
                    Box(Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(21.dp)).background(Ios.Red).clickable(onClickLabel = "Reset") { vm.resetLayout(); confirmReset = false }, contentAlignment = Alignment.Center) { Text("Reset", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}

@Composable
fun IosSlider(value: Float, desc: String, onChange: (Float) -> Unit) {
    var w by remember { mutableFloatStateOf(1f) }
    Box(
        Modifier.fillMaxWidth().height(30.dp).onSizeChanged { w = it.width.toFloat() }
            .semantics { contentDescription = "$desc ${(value * 100).toInt()} percent" }
            .pointerInput(Unit) { detectTapGestures { o -> onChange((o.x / w).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) { detectHorizontalDragGestures { c, _ -> c.consume(); onChange((c.position.x / w).coerceIn(0f, 1f)) } },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color(0x40787880)))
        Box(Modifier.fillMaxWidth(value.coerceIn(0f, 1f)).height(6.dp).clip(CircleShape).background(Ios.Blue))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            Box(Modifier.offset((maxWidth - 28.dp) * value.coerceIn(0f, 1f)).size(28.dp).background(Color.White, CircleShape).border(0.5.dp, Color(0x33000000), CircleShape))
        }
    }
}
