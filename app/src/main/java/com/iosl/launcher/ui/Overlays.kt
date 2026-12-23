package com.iosl.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iosl.launcher.LauncherViewModel
import com.iosl.launcher.model.*

/** Pure filter used by Search (unit tested): prefix matches first, then substring matches. */
fun filterApps(all: Collection<AppEntry>, query: String): List<AppEntry> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return all.sortedBy { it.label.lowercase() }
    val (pre, rest) = all.filter { it.label.lowercase().contains(q) }.sortedBy { it.label.lowercase() }.partition { it.label.lowercase().startsWith(q) }
    return pre + rest
}

@Composable
fun SearchOverlay(vm: LauncherViewModel, apps: Map<String, AppEntry>, onClose: () -> Unit, launch: (String, Rect) -> Unit) {
    var q by remember { mutableStateOf("") }
    val fr = remember { FocusRequester() }
    val kb = LocalSoftwareKeyboardController.current
    val results = remember(apps, q) { filterApps(apps.values, q) }
    LaunchedEffect(Unit) { fr.requestFocus() }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(0.45f)).pointerInput(Unit) { detectTapGestures { kb?.hide(); onClose() } }) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).imePadding().padding(horizontal = 14.dp).pointerInput(Unit) { detectTapGestures { } }) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassSurface(Modifier.weight(1f).height(46.dp), RoundedCornerShape(23.dp), strength = 1.8f) {
                    Row(Modifier.align(Alignment.CenterStart).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Search, null, Modifier.size(20.dp), tint = Color.White.copy(0.8f))
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f)) {
                            if (q.isEmpty()) Text("Search", color = Color.White.copy(0.55f), fontSize = 17.sp)
                            BasicTextField(
                                q, { q = it }, Modifier.fillMaxWidth().focusRequester(fr).semantics { contentDescription = "Search apps" },
                                singleLine = true, textStyle = TextStyle(color = Color.White, fontSize = 17.sp), cursorBrush = SolidColor(Color.White),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = {
                                    val first = results.firstOrNull()
                                    if (first != null) { kb?.hide(); launch(first.pkg, Rect.Zero) } else if (q.isNotBlank()) vm.repo.webSearch(q)
                                }),
                            )
                        }
                    }
                }
                Text("Cancel", Modifier.padding(start = 12.dp).clickable(onClickLabel = "Cancel") { kb?.hide(); onClose() }, color = Color.White, fontSize = 17.sp)
            }
            Spacer(Modifier.height(12.dp))
            GlassSurface(Modifier.fillMaxWidth().weight(1f, fill = false), RoundedCornerShape(26.dp), strength = 1.6f) {
                LazyColumn(Modifier.fillMaxWidth()) {
                    if (q.isNotBlank()) item {
                        Text("Search the web for “$q”", Modifier.fillMaxWidth().clickable(onClickLabel = "Search the web") { vm.repo.webSearch(q) }.padding(16.dp), color = Ios.Blue.copy(alpha = 1f).let { Color(0xFF64B5FF) }, fontSize = 16.sp)
                    }
                    items(results, key = { it.pkg }) { e ->
                        Row(
                            Modifier.fillMaxWidth().clickable(onClickLabel = "Open ${e.label}") { kb?.hide(); launch(e.pkg, Rect.Zero) }.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIconImage(e.pkg, vm, 42.dp)
                            Spacer(Modifier.width(14.dp))
                            Text(e.label, color = Color.White, fontSize = 17.sp)
                        }
                    }
                    if (results.isEmpty() && q.isNotBlank()) item { Text("No apps found", Modifier.padding(16.dp), color = Color.White.copy(0.6f)) }
                }
            }
        }
    }
}

@Composable
fun FolderOverlay(
    folder: FolderItem, vm: LauncherViewModel, apps: Map<String, AppEntry>, prefs: Prefs, focusTitle: Boolean,
    onClose: () -> Unit, launch: (String, Rect) -> Unit,
) {
    var name by remember(folder.id) { mutableStateOf(folder.name) }
    var sel by remember { mutableStateOf<String?>(null) }
    val fr = remember { FocusRequester() }
    val haptic = LocalHaptics.current
    fun close() { vm.mutateLayout { it.copy(items = LayoutOps.renameFolder(it.items, folder.id, name)) }; onClose() }
    LaunchedEffect(focusTitle) { if (focusTitle) fr.requestFocus() }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(0.35f)).pointerInput(Unit) { detectTapGestures { close() } }, contentAlignment = Alignment.Center) {
        Column(Modifier.padding(24.dp).pointerInput(Unit) { detectTapGestures { sel = null } }, horizontalAlignment = Alignment.CenterHorizontally) {
            BasicTextField(
                name, { name = it }, Modifier.focusRequester(fr).semantics { contentDescription = "Folder name" }, singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
                cursorBrush = SolidColor(Color.White), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { close() }),
            )
            Spacer(Modifier.height(14.dp))
            GlassSurface(Modifier.fillMaxWidth().heightIn(max = 420.dp), RoundedCornerShape(38.dp), strength = 1.8f) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    folder.apps.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth()) {
                            row.forEach { pkg ->
                                Column(
                                    Modifier.weight(1f).pointerInput(pkg) { detectTapGestures(onTap = { if (sel == null) launch(pkg, Rect.Zero) else sel = null }, onLongPress = { haptic(true); sel = pkg }) }
                                        .semantics { contentDescription = apps[pkg]?.label ?: pkg },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    AppIconImage(pkg, vm, 62.dp)
                                    Spacer(Modifier.height(4.dp))
                                    IconLabel(apps[pkg]?.label ?: "")
                                    if (sel == pkg) Text(
                                        "Move out", Modifier.padding(top = 4.dp).background(Color.White.copy(0.9f), RoundedCornerShape(12.dp)).clickable(onClickLabel = "Move out of folder") {
                                            vm.mutateLayout { it.copy(items = LayoutOps.extractFromFolder(it.items, folder.id, pkg)) }; sel = null
                                            if (folder.apps.size <= 2) onClose()
                                        }.padding(horizontal = 10.dp, vertical = 3.dp),
                                        color = Color.Black, fontSize = 12.sp,
                                    )
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WidgetGallery(onAdd: (String, Int) -> Unit, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(0.4f)).pointerInput(Unit) { detectTapGestures { onClose() } }, contentAlignment = Alignment.BottomCenter) {
        GlassSurface(
            Modifier.fillMaxWidth().padding(10.dp).windowInsetsPadding(WindowInsets.navigationBars).pointerInput(Unit) { detectTapGestures { } },
            RoundedCornerShape(38.dp), strength = 2.2f,
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).heightIn(max = 560.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Widgets", Modifier.weight(1f), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("Done", Modifier.clickable(onClickLabel = "Close") { onClose() }, color = Color(0xFF64B5FF), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
                WidgetKinds.forEach { (kind, name) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        WidgetView(WidgetSpec("preview", kind, 0), "Notes", {}, Modifier.size(120.dp))
                        Spacer(Modifier.width(16.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("S", "M", "L").forEachIndexed { i, s ->
                                    Box(
                                        Modifier.size(width = 44.dp, height = 34.dp).background(Color.White.copy(0.2f), RoundedCornerShape(17.dp)).clickable(onClickLabel = "Add $name ${listOf("small", "medium", "large")[i]} widget") { onAdd(kind, i) },
                                        contentAlignment = Alignment.Center,
                                    ) { Text(s, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                                }
                            }
                            Text("Tap a size to add", color = Color.White.copy(0.6f), fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
