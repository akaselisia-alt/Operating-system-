package com.iosl.launcher.ui

import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.iosl.launcher.LauncherViewModel
import com.iosl.launcher.data.Virtual
import com.iosl.launcher.model.*
import kotlinx.coroutines.launch

@Composable
fun LauncherRoot(vm: LauncherViewModel, setBrightness: (Float) -> Unit, registerHome: (() -> Unit) -> Unit) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val prefs by vm.prefs.collectAsState()
    val layout by vm.layout.collectAsState()
    val apps by vm.apps.collectAsState()
    val wall by vm.wall.collectAsState()
    val locked by vm.locked.collectAsState()
    val ready by vm.ready.collectAsState()

    val sysDark = isSystemInDarkTheme()
    val dark = when (prefs.appearance) { 1 -> false; 2 -> true; else -> sysDark }
    val pal = remember(dark) { Palette(dark) }
    val systemAnimsOff = remember { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    val reduce = prefs.reduceMotion || systemAnimsOff
    val haptics: (Boolean) -> Unit = remember(prefs.haptics) {
        { strong -> if (prefs.haptics) view.performHapticFeedback(if (strong) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.KEYBOARD_TAP) }
    }
    var rootSize by remember { mutableStateOf(IntSize(1080, 2400)) }

    val controller = remember { HomeController() }
    var edit by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf(false) }
    var folderId by remember { mutableStateOf<String?>(null) }
    var folderFocus by remember { mutableStateOf(false) }
    var gallery by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    val cc = remember { Animatable(0f) }
    val nc = remember { Animatable(0f) }
    val lockY = remember { Animatable(0f) }
    val hPx = rootSize.height.toFloat()

    fun goHome() {
        scope.launch {
            edit = false; search = false; folderId = null; gallery = false; settings = false
            cc.snapTo(0f); nc.snapTo(0f)
            controller.goFirst()
        }
    }
    LaunchedEffect(Unit) { registerHome { goHome() } }
    LaunchedEffect(locked, rootSize) {
        if (locked) lockY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
        else lockY.animateTo(-rootSize.height.toFloat(), tween(if (reduce) 1 else 320))
    }

    var splash by remember { mutableStateOf(false) }
    // The usual zoom animations are replaced by a photo splash shown while the app opens.
    fun launch(pkg: String, r: Rect) {
        search = false; folderId = null
        scope.launch {
            splash = true
            delay(if (reduce) 1 else 140)
            if (pkg == Virtual.SETTINGS) settings = true else vm.launch(pkg, null, 0, 0, 0, 0)
            delay(650)
            splash = false
        }
    }

    if (!ready) { Box(Modifier.fillMaxSize().background(Color.Black)); return }

    CompositionLocalProvider(
        LocalPalette provides pal, LocalBackdrop provides wall?.backdrop, LocalRootSize provides rootSize,
        LocalReduceMotion provides reduce, LocalHaptics provides haptics,
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black).onSizeChanged { rootSize = it; vm.onScreenSize(it.width, it.height) }) {
            WallpaperLayer(wall, controller.fraction.coerceIn(0f, 6f), includeFg = true)

            HomeScreen(
                vm, controller, layout, prefs, apps, edit, { edit = it },
                openFolder = { folderId = it; folderFocus = false },
                launch = ::launch, openSearch = { search = true; edit = false },
                openWidgetGallery = { gallery = true },
                renameFolder = { folderId = it; folderFocus = true },
            )

            if (search) SearchOverlay(vm, apps, { search = false }, ::launch)

            val folder = layout.items.filterIsInstance<FolderItem>().firstOrNull { it.id == folderId }
            if (folder != null) FolderOverlay(folder, vm, apps, prefs, folderFocus, { folderId = null }, ::launch)
            else if (folderId != null) folderId = null

            if (gallery) WidgetGallery(
                onAdd = { kind, size -> vm.mutateLayout { LayoutOps.addWidget(it, WidgetSpec(vm.newId(), kind, size)) }; gallery = false },
                onClose = { gallery = false },
            )

            if (settings) SettingsApp(vm, prefs, apps, layout, setBrightness) { settings = false }

            // pull-down areas: left/centre = Notification Centre, right = Control Centre
            if (!locked && !search && !settings && folderId == null) {
                val topPx = WindowInsets.statusBars.getTop(density)
                var which by remember { mutableStateOf(nc) }
                Box(
                    Modifier.fillMaxWidth().height(with(density) { topPx.toDp() } + 14.dp).pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { o -> which = if (o.x > size.width * 0.58f) cc else nc },
                            onDragEnd = { scope.launch { which.animateTo(if (which.value > 0.3f) 1f else 0f, spring(dampingRatio = 0.85f, stiffness = 400f)) } },
                            onDragCancel = { scope.launch { which.animateTo(0f) } },
                        ) { c, dy -> c.consume(); scope.launch { which.snapTo((which.value + dy / (hPx * 0.55f)).coerceIn(0f, 1f)) } }
                    },
                )
            }
            PullPanel(nc, hPx, scope) {
                NotificationCenter(vm, close = { scope.launch { nc.animateTo(0f) } }, launchPkg = { launch(it, Rect.Zero) })
            }
            PullPanel(cc, hPx, scope) {
                ControlCenter(vm, prefs, setBrightness, close = { scope.launch { cc.animateTo(0f) } }, onLock = { vm.locked.value = true }, openSettings = { settings = true })
            }

            if (lockY.value > -rootSize.height + 1f || locked) {
                LockScreen(vm, prefs, wall, lockY, scope, hPx) { vm.locked.value = false }
            }
            AnimatedVisibility(splash, enter = fadeIn(tween(120)), exit = fadeOut(tween(260))) {
                Image(painterResource(com.iosl.launcher.R.drawable.open_splash), "Opening app", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            DynamicIsland(vm) { if (!locked) scope.launch { nc.animateTo(1f) } }
        }
    }
}
