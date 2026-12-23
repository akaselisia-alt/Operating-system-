package com.iosl.launcher.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iosl.launcher.LauncherViewModel
import com.iosl.launcher.data.Virtual
import com.iosl.launcher.model.*

internal class HomeCtx(
    val vm: LauncherViewModel,
    val geo: Geo,
    val prefs: Prefs,
    val edit: Boolean,
    val drag: DragState,
    val showMenu: (Pair<Item, Rect>?) -> Unit,
    val setEdit: (Boolean) -> Unit,
    val openFolder: (String) -> Unit,
    val launch: (String, Rect) -> Unit,
)

@Composable
fun rememberJiggle(key: String): Float {
    if (LocalReduceMotion.current) return 0f
    val t = rememberInfiniteTransition(label = "jiggle")
    return t.animateFloat(-1.8f, 1.8f, infiniteRepeatable(tween(115 + (key.hashCode() and 63), easing = LinearEasing), RepeatMode.Reverse), label = "rot").value
}

@Composable
fun FolderGlyph(folder: FolderItem, vm: LauncherViewModel, size: Dp) {
    GlassSurface(Modifier.size(size), iconShape(size), strength = 1.8f) {
        val mini = size * 0.24f
        Column(Modifier.align(Alignment.Center), verticalArrangement = Arrangement.spacedBy(size * 0.05f)) {
            folder.apps.take(9).chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(size * 0.05f)) { row.forEach { AppIconImage(it, vm, mini) } }
            }
        }
    }
}

@Composable
fun CellVisual(vm: LauncherViewModel, item: Item, apps: Map<String, AppEntry>, prefs: Prefs, icon: Dp, showLabel: Boolean, topPad: Dp = 6.dp) {
    Column(Modifier.fillMaxSize().padding(top = topPad), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Top) {
        when (item) {
            is AppItem -> AppIconImage(item.pkg, vm, icon)
            is FolderItem -> FolderGlyph(item, vm, icon)
        }
        if (showLabel) {
            Spacer(Modifier.height(4.dp))
            IconLabel(when (item) { is AppItem -> apps[item.pkg]?.label ?: ""; is FolderItem -> item.name }, Modifier.padding(horizontal = 2.dp))
        }
    }
}

private fun itemLabel(item: Item, apps: Map<String, AppEntry>) = when (item) { is AppItem -> apps[item.pkg]?.label ?: item.pkg; is FolderItem -> item.name + " folder" }

@Composable
internal fun HomeCell(c: HomeCtx, item: Item, target: IntOffset, apps: Map<String, AppEntry>) {
    val cur = rememberUpdatedState(c)
    val haptic = LocalHaptics.current
    val density = LocalDensity.current
    val off by animateIntOffsetAsState(target, spring(stiffness = Spring.StiffnessMediumLow), label = "cell")
    var root by remember { mutableStateOf(Offset.Zero) }
    val isDragged = c.drag.item?.key == item.key && !c.drag.fromDock
    val isMerge = c.drag.mergeKey == item.key
    val scale by animateFloatAsState(if (isMerge) 1.16f else 1f, spring(dampingRatio = 0.6f), label = "merge")
    val jig = if (c.edit && !isDragged) rememberJiggle(item.key) else 0f
    val wPx = with(density) { c.geo.cellW.toPx() }; val hPx = with(density) { c.geo.cellH.toPx() }
    val rect = { Rect(root.x, root.y, root.x + wPx, root.y + hPx) }
    val label = itemLabel(item, apps)

    Box(
        Modifier.offset { off }.size(c.geo.cellW, c.geo.cellH)
            .onGloballyPositioned { root = it.positionInRoot() }
            .graphicsLayer { scaleX = scale; scaleY = scale; rotationZ = jig; alpha = if (isDragged) 0f else 1f }
            .iconGestures(
                key = item.key, editMode = c.edit,
                onTap = {
                    val k = cur.value
                    if (!k.edit) when (item) { is AppItem -> k.launch(item.pkg, rect()); is FolderItem -> k.openFolder(item.id) }
                },
                onLongPress = { haptic(true); cur.value.showMenu(item to rect()) },
                onDragStart = { down ->
                    val k = cur.value
                    k.showMenu(null); if (!k.edit) k.setEdit(true)
                    k.drag.apply {
                        this.item = item; fromDock = false; anchor = down; pointer = root + down
                        cellW = k.geo.cellW; cellH = k.geo.cellH; icon = k.geo.icon
                    }
                    haptic(true); k.drag.update()
                },
                onDrag = { },
                onDragEnd = { },
            )
            .semantics {
                contentDescription = label
                customActions = listOf(
                    CustomAccessibilityAction("Remove from Home Screen") { c.vm.mutateLayout { l -> if (item is AppItem) LayoutOps.hideApp(l, item.pkg) else LayoutOps.deleteFolder(l.items, (item as FolderItem).id).let { l.copy(items = it) } }; true },
                )
            },
    ) {
        CellVisual(c.vm, item, apps, c.prefs, c.geo.icon, c.prefs.showLabels)
        if (c.edit && !isDragged) MinusBadge(Modifier.align(Alignment.TopStart).offset((c.geo.cellW - c.geo.icon) / 2 - 7.dp, 0.dp)) {
            c.vm.mutateLayout { l -> if (item is AppItem) LayoutOps.hideApp(l, item.pkg) else l.copy(items = LayoutOps.deleteFolder(l.items, (item as FolderItem).id)) }
        }
    }
}

@Composable
internal fun DockCell(c: HomeCtx, pkg: String, index: Int, count: Int, maxW: Dp, apps: Map<String, AppEntry>) {
    val cur = rememberUpdatedState(c)
    val haptic = LocalHaptics.current
    val density = LocalDensity.current
    val startX = (maxW - c.geo.cellW * count) / 2
    val target = IntOffset(with(density) { (startX + c.geo.cellW * index).roundToPx() }, 0)
    val off by animateIntOffsetAsState(target, spring(stiffness = Spring.StiffnessMediumLow), label = "dock")
    var root by remember { mutableStateOf(Offset.Zero) }
    val isDragged = c.drag.item?.key == "a:$pkg" && c.drag.fromDock
    val wPx = with(density) { c.geo.cellW.toPx() }; val hPx = with(density) { c.geo.cellH.toPx() }
    val rect = { Rect(root.x, root.y, root.x + wPx, root.y + hPx) }
    val item = AppItem(pkg)
    Box(
        Modifier.offset { off }.size(c.geo.cellW, c.geo.cellH)
            .onGloballyPositioned { root = it.positionInRoot() }
            .graphicsLayer { alpha = if (isDragged) 0f else 1f; rotationZ = 0f }
            .iconGestures(
                key = "dock$pkg", editMode = c.edit,
                onTap = { val k = cur.value; if (!k.edit) k.launch(pkg, rect()) },
                onLongPress = { haptic(true); cur.value.showMenu(item to rect()) },
                onDragStart = { down ->
                    val k = cur.value
                    k.showMenu(null); if (!k.edit) k.setEdit(true)
                    k.drag.apply { this.item = item; fromDock = true; anchor = down; pointer = root + down; cellW = k.geo.cellW; cellH = k.geo.cellH; icon = k.geo.icon }
                    haptic(true); k.drag.update()
                },
                onDrag = { }, onDragEnd = { },
            )
            .semantics { contentDescription = apps[pkg]?.label ?: pkg },
        contentAlignment = Alignment.Center,
    ) { AppIconImage(pkg, c.vm, c.geo.icon) }
}

@Composable
private fun MinusBadge(modifier: Modifier, onClick: () -> Unit) {
    GlassSurface(modifier.size(24.dp).clickable(onClickLabel = "Remove") { onClick() }, CircleShape, strength = 3f) {
        Box(Modifier.align(Alignment.Center).size(10.dp, 2.dp).background(Color.White, RoundedCornerShape(1.dp)))
    }
}

@Composable
internal fun WidgetBand(
    layout: Layout, prefs: Prefs, edit: Boolean, geo: Geo, wRows: Int, vm: LauncherViewModel,
    onTapWidget: (WidgetSpec) -> Unit, onLongPress: () -> Unit,
) {
    val groups = remember(layout.widgets) { LayoutOps.widgetGroups(layout.widgets) }
    val haptic = LocalHaptics.current
    Column(Modifier.fillMaxWidth()) {
        groups.forEach { g ->
            val rows = if (g.first().size == 2) 4 else 2
            Row(Modifier.fillMaxWidth().height(geo.cellH * rows).padding(horizontal = 10.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                g.forEach { w ->
                    val jig = if (edit) rememberJiggle(w.id) * 0.4f else 0f
                    Box(
                        Modifier.weight(1f).fillMaxHeight().graphicsLayer { rotationZ = jig }
                            .pointerInput(edit, w.id) { detectTapGestures(onLongPress = { haptic(true); onLongPress() }, onTap = { if (edit) onTapWidget(w) }) }
                            .semantics { contentDescription = "${w.kind} widget" },
                    ) {
                        WidgetView(w, prefs.note, { t -> vm.updatePrefs { it.copy(note = t) } }, Modifier.fillMaxSize())
                    }
                }
                if (g.size == 1 && g.first().size == 0) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun ItemMenu(
    item: Item, rect: Rect, area: Rect?, vm: LauncherViewModel, apps: Map<String, AppEntry>,
    onDismiss: () -> Unit, onEdit: () -> Unit, onRename: () -> Unit, launchInfo: () -> Unit,
) {
    val density = LocalDensity.current
    val a = area ?: Rect.Zero
    val w = 230.dp
    val wPx = with(density) { w.toPx() }
    val x = (rect.center.x - a.left - wPx / 2).coerceIn(8f, (a.width - wPx - 8f).coerceAtLeast(8f))
    val below = rect.bottom - a.top + 8f
    val y = if (below + with(density) { 240.dp.toPx() } > a.height) (rect.top - a.top - with(density) { 240.dp.toPx() } - 8f).coerceAtLeast(8f) else below
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDismiss() } }) {
        GlassSurface(Modifier.offset { IntOffset(x.toInt(), y.toInt()) }.width(w), RoundedCornerShape(22.dp), strength = 2.4f) {
            Column {
                @Composable fun entry(t: String, red: Boolean = false, last: Boolean = false, f: () -> Unit) {
                    Text(t, Modifier.fillMaxWidth().clickable(onClickLabel = t) { f() }.padding(horizontal = 18.dp, vertical = 13.dp), color = if (red) Ios.Red else Color.White, fontSize = 17.sp)
                    if (!last) Box(Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(0.18f)))
                }
                when (item) {
                    is AppItem -> {
                        entry("Edit Home Screen") { onEdit() }
                        entry("Remove from Home Screen", last = Virtual.isVirtual(item.pkg)) { vm.mutateLayout { LayoutOps.hideApp(it, item.pkg) }; onDismiss() }
                        if (!Virtual.isVirtual(item.pkg)) {
                            entry("App Info") { vm.repo.openAppInfo(item.pkg); onDismiss() }
                            entry("Uninstall", red = true, last = true) { vm.repo.uninstall(item.pkg); onDismiss() }
                        }
                    }
                    is FolderItem -> {
                        entry("Rename Folder") { onRename() }
                        entry("Edit Home Screen") { onEdit() }
                        entry("Delete Folder", red = true, last = true) { vm.mutateLayout { it.copy(items = LayoutOps.deleteFolder(it.items, item.id)) }; onDismiss() }
                    }
                }
            }
        }
    }
}

@Composable
internal fun WidgetMenu(w: WidgetSpec, vm: LauncherViewModel, onDismiss: () -> Unit) {
    val cur = vm.layout.collectAsState().value.widgets.firstOrNull { it.id == w.id } ?: w
    Box(Modifier.fillMaxSize().background(Color.Black.copy(0.25f)).pointerInput(Unit) { detectTapGestures { onDismiss() } }, contentAlignment = Alignment.Center) {
        GlassSurface(Modifier.width(280.dp).pointerInput(Unit) { detectTapGestures { } }, RoundedCornerShape(28.dp), strength = 2.4f) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(WidgetKinds.firstOrNull { it.first == cur.kind }?.second ?: "Widget", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Small", "Medium", "Large").forEachIndexed { i, n ->
                        val on = cur.size == i
                        Box(
                            Modifier.weight(1f).height(36.dp).background(if (on) Color.White.copy(0.9f) else Color.White.copy(0.15f), RoundedCornerShape(18.dp))
                                .clickable(onClickLabel = "$n size") { vm.mutateLayout { LayoutOps.resizeWidget(it, w.id, i) } },
                            contentAlignment = Alignment.Center,
                        ) { Text(n, color = if (on) Color.Black else Color.White, fontSize = 14.sp) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Move up" to -1, "Move down" to 1).forEach { (n, d) ->
                        Box(Modifier.weight(1f).height(36.dp).background(Color.White.copy(0.15f), RoundedCornerShape(18.dp)).clickable(onClickLabel = n) { vm.mutateLayout { LayoutOps.moveWidget(it, w.id, d) } }, contentAlignment = Alignment.Center) { Text(n, color = Color.White, fontSize = 14.sp) }
                    }
                }
                Box(Modifier.fillMaxWidth().height(40.dp).background(Ios.Red.copy(0.85f), RoundedCornerShape(20.dp)).clickable(onClickLabel = "Remove widget") { vm.mutateLayout { LayoutOps.removeWidget(it, w.id) }; onDismiss() }, contentAlignment = Alignment.Center) { Text("Remove Widget", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}
