package com.iosl.launcher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iosl.launcher.LauncherViewModel
import com.iosl.launcher.model.*
import kotlinx.coroutines.delay
import kotlin.math.abs

class HomeController {
    var pager: PagerState? = null
    var fraction by mutableFloatStateOf(0f)
    suspend fun goFirst() { pager?.animateScrollToPage(0) }
}

class DragState {
    var item by mutableStateOf<Item?>(null)
    var fromDock by mutableStateOf(false)
    var pointer by mutableStateOf(Offset.Zero)
    var anchor by mutableStateOf(Offset.Zero)
    var preview by mutableStateOf<List<Item>?>(null)
    var mergeKey by mutableStateOf<String?>(null)
    var overDock by mutableStateOf(false)
    var dockSlot by mutableIntStateOf(0)
    var cellW by mutableStateOf(86.dp)
    var cellH by mutableStateOf(100.dp)
    var icon by mutableStateOf(62.dp)
    var update: () -> Unit = {}
    var finish: (Boolean) -> Unit = {}
    val active: Boolean get() = item != null
    fun clear() { item = null; preview = null; mergeKey = null; overDock = false }
}

internal class Geo(val cols: Int, val rows: Int, val cellW: Dp, val cellH: Dp, val icon: Dp)

@Composable
fun HomeScreen(
    vm: LauncherViewModel,
    controller: HomeController,
    layout: Layout,
    prefs: Prefs,
    apps: Map<String, AppEntry>,
    edit: Boolean,
    setEdit: (Boolean) -> Unit,
    openFolder: (String) -> Unit,
    launch: (String, Rect) -> Unit,
    openSearch: () -> Unit,
    openWidgetGallery: () -> Unit,
    renameFolder: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val haptic = LocalHaptics.current
    val drag = remember { DragState() }
    var menu by remember { mutableStateOf<Pair<Item, Rect>?>(null) }
    var wmenu by remember { mutableStateOf<WidgetSpec?>(null) }
    var areaRect by remember { mutableStateOf<Rect?>(null) }
    var dockRect by remember { mutableStateOf<Rect?>(null) }

    Box(modifier.fillMaxSize().pointerInput(Unit) {
        // Tracks the finger at the Initial pass so a drag survives the grabbed cell leaving composition (page change).
        awaitPointerEventScope {
            while (true) {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                if (!drag.active) continue
                val c = e.changes.firstOrNull() ?: continue
                if (!c.pressed) { drag.finish(false) } else { drag.pointer = c.position; drag.update() }
            }
        }
    }) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).windowInsetsPadding(WindowInsets.navigationBars)) {
        Spacer(Modifier.height(30.dp))
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth().onGloballyPositioned { c -> val p = c.positionInRoot(); areaRect = Rect(p.x, p.y, p.x + c.size.width, p.y + c.size.height) },
        ) {
            val cols = if (maxWidth >= 600.dp) 6 else 4
            val cellW = maxWidth / cols
            val icon = minOf(if (prefs.largeIcons) cellW * 0.82f else cellW * 0.7f, 76.dp)
            val cellH = icon + if (prefs.showLabels) 34.dp else 20.dp
            val rows = (maxHeight / cellH).toInt().coerceAtLeast(3)
            val geo = Geo(cols, rows, cellW, cellH, icon)
            val wRows = LayoutOps.widgetRows(layout.widgets).coerceAtMost(rows - 1)
            val items = drag.preview ?: layout.items
            val homePages = LayoutOps.pageCount(items.size.coerceAtLeast(layout.items.size), cols, rows, wRows)
            val pager = rememberPagerState { homePages + 1 }
            val cellWpx = with(density) { cellW.toPx() }; val cellHpx = with(density) { cellH.toPx() }

            LaunchedEffect(pager) { controller.pager = pager; snapshotFlow { pager.currentPage + pager.currentPageOffsetFraction }.collect { controller.fraction = it } }
            LaunchedEffect(homePages) { if (pager.currentPage > homePages) pager.scrollToPage(homePages) }

            fun updateTarget() {
                val di = drag.item ?: return
                val p = drag.pointer
                val dr = dockRect
                if (dr != null && p.y >= dr.top - 12f) {
                    drag.overDock = true
                    drag.dockSlot = ((p.x - dr.left) / (dr.width / LayoutOps.DOCK_MAX)).toInt().coerceIn(0, LayoutOps.DOCK_MAX - 1)
                    drag.preview = null; drag.mergeKey = null
                    return
                }
                drag.overDock = false
                val a = areaRect ?: return
                val lx = p.x - a.left; val ly = p.y - a.top
                val page = pager.currentPage.coerceAtMost(homePages - 1)
                val col = (lx / cellWpx).toInt().coerceIn(0, cols - 1)
                val rawRow = (ly / cellHpx).toInt().coerceIn(0, rows - 1)
                val row = if (page == 0 && rawRow < wRows) wRows else rawRow
                val base = if (drag.fromDock) layout.items else layout.items.filterNot { it.key == di.key }
                val idx = LayoutOps.indexFor(page, row, col, cols, rows, wRows).coerceIn(0, base.size)
                val fx = lx / cellWpx - col; val fy = ly / cellHpx - rawRow
                val mergeable = di is AppItem && row == rawRow && idx < base.size && fx in 0.2f..0.8f && fy in 0.05f..0.65f
                if (mergeable) { drag.mergeKey = base[idx].key; drag.preview = base }
                else { drag.mergeKey = null; drag.preview = base.toMutableList().apply { add(idx, di) } }
            }

            fun finishDrag(cancelled: Boolean) {
                val di = drag.item ?: return
                if (!cancelled) {
                    when {
                        drag.overDock && di is AppItem && !drag.fromDock -> vm.mutateLayout { LayoutOps.toDock(it, di.pkg, drag.dockSlot) }
                        drag.overDock && di is AppItem && drag.fromDock -> vm.mutateLayout { l -> LayoutOps.reorderDock(l, l.dock.indexOf(di.pkg), drag.dockSlot) }
                        drag.overDock -> {}
                        drag.mergeKey != null && !drag.fromDock -> {
                            val mk = drag.mergeKey
                            vm.mutateLayout { l ->
                                val d = l.items.indexOfFirst { it.key == di.key }; val t = l.items.indexOfFirst { it.key == mk }
                                l.copy(items = LayoutOps.mergeInto(l.items, d, t, vm.newId()))
                            }
                        }
                        drag.preview != null -> {
                            val pv = drag.preview!!
                            if (drag.fromDock && di is AppItem) { val at = pv.indexOfFirst { it.key == di.key }; vm.mutateLayout { LayoutOps.fromDock(it, di.pkg, at) } }
                            else vm.mutateLayout { it.copy(items = pv) }
                        }
                    }
                    haptic(false)
                }
                drag.clear()
            }

            // page-turn while holding an icon at a screen edge
            LaunchedEffect(drag.active) {
                var held = 0
                while (drag.active) {
                    val a = areaRect
                    if (a != null) {
                        val x = drag.pointer.x; val edge = with(density) { 32.dp.toPx() }
                        val dir = when { x < a.left + edge -> -1; x > a.right - edge -> 1; else -> 0 }
                        if (dir != 0 && !drag.overDock) { held += 1 } else held = 0
                        if (held >= 5) {
                            held = 0
                            val t = (pager.currentPage + dir).coerceIn(0, homePages - 1)
                            if (t != pager.currentPage) { pager.animateScrollToPage(t); updateTarget() }
                        }
                    }
                    delay(100)
                }
            }

            drag.update = ::updateTarget; drag.finish = ::finishDrag
            val ctx = HomeCtx(vm, geo, prefs, edit, drag, { menu = it }, setEdit, openFolder, launch)

            Box(Modifier.fillMaxSize().pointerInput(edit) {
                var acc = 0f
                detectVerticalDragGestures(onDragStart = { acc = 0f }, onDragEnd = { acc = 0f }) { _, dy ->
                    acc += dy
                    if (acc > 150f && !edit && !drag.active) { acc = -100000f; openSearch() }
                }
            }) {
                HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = !drag.active, beyondBoundsPageCount = 1) { page ->
                    val off = abs((pager.currentPage - page) + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                    Box(
                        Modifier.fillMaxSize()
                            .graphicsLayer { alpha = 1f - off * 0.5f; scaleX = 1f - off * 0.05f; scaleY = 1f - off * 0.05f }
                            .pointerInput(edit) { detectTapGestures(onLongPress = { if (!edit) { haptic(true); setEdit(true) } }, onTap = { if (edit) setEdit(false) }) },
                    ) {
                        if (page == homePages) LibraryPage(vm, apps, layout, prefs, launch, openSearch)
                        else {
                            val cap0 = LayoutOps.firstPageCapacity(cols, rows, wRows); val cap = cols * rows
                            val from = if (page == 0) 0 else cap0 + (page - 1) * cap
                            val to = if (page == 0) cap0 else from + cap
                            if (page == 0 && wRows > 0) WidgetBand(layout, prefs, edit, geo, wRows, vm, { wmenu = it }, { setEdit(true) })
                            val rowOff = if (page == 0) wRows else 0
                            for (i in from until minOf(to, items.size)) {
                                val item = items[i]
                                val slot = i - from
                                key(item.key) {
                                    HomeCell(ctx, item, IntOffset(((slot % cols) * cellWpx).toInt(), ((rowOff + slot / cols) * cellHpx).toInt()), apps)
                                }
                            }
                        }
                    }
                }
            }

            // context menu
            menu?.let { (item, rect) ->
                ItemMenu(item, rect, areaRect, vm, apps,
                    onDismiss = { menu = null },
                    onEdit = { menu = null; setEdit(true) },
                    onRename = { menu = null; renameFolder((item as FolderItem).id) },
                    launchInfo = { menu = null },
                )
            }
            wmenu?.let { w -> WidgetMenu(w, vm, onDismiss = { wmenu = null }) }
        }

        // page dots
        val pagerDots = controller.pager
        Row(Modifier.fillMaxWidth().height(22.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (pagerDots != null && !edit) {
                for (i in 0 until pagerDots.pageCount) {
                    val on = pagerDots.currentPage == i
                    Box(Modifier.padding(horizontal = 4.dp).size(if (on) 8.dp else 7.dp).alpha(if (on) 1f else 0.4f).background(Color.White, CircleShape)
                        .semantics { contentDescription = "Page ${i + 1} of ${pagerDots.pageCount}" })
                }
            }
        }
        // search pill (hidden while editing)
        Box(Modifier.fillMaxWidth().height(40.dp), contentAlignment = Alignment.Center) {
            if (!edit) GlassSurface(
                Modifier.width(150.dp).height(34.dp).clickable(onClickLabel = "Search") { openSearch() }.semantics { contentDescription = "Search" },
                RoundedCornerShape(17.dp),
            ) {
                Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Search, null, Modifier.size(16.dp), tint = Color.White.copy(0.85f))
                    Spacer(Modifier.width(6.dp)); Text("Search", color = Color.White.copy(0.85f), fontSize = 14.sp)
                }
            } else Row {
                GlassSurface(Modifier.height(34.dp).clickable(onClickLabel = "Add widget") { openWidgetGallery() }, RoundedCornerShape(17.dp)) { Text("+ Widget", Modifier.padding(horizontal = 16.dp).align(Alignment.Center), color = Color.White, fontSize = 15.sp) }
                Spacer(Modifier.width(12.dp))
                GlassSurface(Modifier.height(34.dp).clickable(onClickLabel = "Done") { setEdit(false) }, RoundedCornerShape(17.dp), strength = 2f) { Text("Done", Modifier.padding(horizontal = 20.dp).align(Alignment.Center), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
        // dock
        GlassSurface(
            Modifier.padding(horizontal = 12.dp).padding(bottom = 6.dp).fillMaxWidth().height(88.dp)
                .onGloballyPositioned { c -> val p = c.positionInRoot(); dockRect = Rect(p.x, p.y, p.x + c.size.width, p.y + c.size.height) },
            RoundedCornerShape(36.dp), strength = 1.3f,
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val icon = minOf(62.dp, maxWidth / 4 * 0.72f)
                val slotW = maxWidth / LayoutOps.DOCK_MAX
                val dockApps = layout.dock
                val geoD = Geo(4, 1, slotW, 88.dp, icon)
                val ctxD = HomeCtx(vm, geoD, prefs, edit, drag, { menu = it }, setEdit, openFolder, launch)
                dockApps.forEachIndexed { i, pkg ->
                    key(pkg) { DockCell(ctxD, pkg, i, dockApps.size, maxWidth, apps) }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }

    // the icon that follows the finger
    val di = drag.item
    if (di != null) {
        Box(Modifier.offset { IntOffset((drag.pointer.x - drag.anchor.x).toInt(), (drag.pointer.y - drag.anchor.y).toInt()) }.size(drag.cellW, drag.cellH).graphicsLayer { scaleX = 1.14f; scaleY = 1.14f; alpha = 0.95f }) {
            CellVisual(vm, di, apps, prefs, drag.icon, !drag.fromDock && prefs.showLabels, 0.dp)
        }
    }
}
}
