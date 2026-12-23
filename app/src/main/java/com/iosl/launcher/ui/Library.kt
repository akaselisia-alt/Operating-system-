package com.iosl.launcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iosl.launcher.LauncherViewModel
import com.iosl.launcher.model.*

/** Last pager page: automatically organised App Library. */
@Composable
fun LibraryPage(
    vm: LauncherViewModel, apps: Map<String, AppEntry>, layout: Layout, prefs: Prefs,
    launch: (String, Rect) -> Unit, openSearch: () -> Unit,
) {
    val groups = remember(apps) { Categories.group(apps.values) }
    val recent = remember(apps) { apps.values.filter { !it.virtual }.sortedByDescending { it.installTime }.take(4) }
    val suggestions = remember(apps, layout.dock) { (layout.dock.mapNotNull { apps[it] } + apps.values.filter { !it.virtual }).distinctBy { it.pkg }.take(4) }
    val cards = remember(groups, recent, suggestions) {
        listOf("Suggestions" to suggestions, "Recently Added" to recent) + groups.map { it.first to it.second }
    }.filter { it.second.isNotEmpty() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Text("App Library", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp, bottom = 10.dp, start = 4.dp))
        GlassSurface(
            Modifier.fillMaxWidth().height(40.dp).clickable(onClickLabel = "Search App Library") { openSearch() }.semantics { contentDescription = "Search App Library" },
            RoundedCornerShape(20.dp),
        ) {
            Row(Modifier.align(Alignment.CenterStart).padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Search, null, Modifier.size(18.dp), tint = Color.White.copy(0.8f))
                Spacer(Modifier.width(8.dp)); Text("App Library", color = Color.White.copy(0.8f), fontSize = 16.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            listOf(0, 1).forEach { col ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    cards.filterIndexed { i, _ -> i % 2 == col }.forEach { (title, list) ->
                        LibraryCard(title, list, vm, launch, openSearch)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun LibraryCard(title: String, list: List<AppEntry>, vm: LauncherViewModel, launch: (String, Rect) -> Unit, more: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val pad = 12.dp; val gap = 10.dp
        val icon: Dp = (maxWidth - pad * 2 - gap) / 2
        Column {
            GlassSurface(Modifier.fillMaxWidth(), RoundedCornerShape(32.dp), strength = 1.3f) {
                Column(Modifier.padding(pad), verticalArrangement = Arrangement.spacedBy(gap)) {
                    val shown = if (list.size > 4) list.take(3) else list.take(4)
                    val total = shown.size + if (list.size > 4) 1 else 0
                    (0 until total).chunked(2).forEach { r ->
                        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                            r.forEach { idx -> if (idx < shown.size) LibIcon(shown[idx], vm, icon, launch) else MiniCluster(list.drop(3), vm, icon, more) }
                        }
                    }
                }
            }
            Text(title, Modifier.padding(start = 8.dp, top = 5.dp), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun LibIcon(e: AppEntry, vm: LauncherViewModel, size: Dp, launch: (String, Rect) -> Unit) {
    AppIconImage(e.pkg, vm, size, Modifier.clickable(onClickLabel = "Open ${e.label}") { launch(e.pkg, Rect.Zero) }.semantics { contentDescription = e.label })
}

@Composable
private fun MiniCluster(list: List<AppEntry>, vm: LauncherViewModel, size: Dp, more: () -> Unit) {
    Box(Modifier.size(size).clickable(onClickLabel = "More apps") { more() }) {
        val mini = (size - 6.dp) / 2
        Column(Modifier.align(Alignment.Center), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            list.take(4).chunked(2).forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { r.forEach { AppIconImage(it.pkg, vm, mini) } } }
        }
    }
}
