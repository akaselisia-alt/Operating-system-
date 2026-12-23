package com.iosl.launcher.model

/** Pure, side-effect free layout operations (unit tested). */
object LayoutOps {
    const val DOCK_MAX = 4

    /** Number of grid rows consumed by widgets on page 0. Two small widgets share one band. */
    fun widgetRows(widgets: List<WidgetSpec>): Int = widgetGroups(widgets).map { if (it.first().size == 2) 4 else 2 }.sum()

    fun widgetGroups(widgets: List<WidgetSpec>): List<List<WidgetSpec>> {
        val out = mutableListOf<List<WidgetSpec>>()
        var i = 0
        while (i < widgets.size) {
            val w = widgets[i]
            if (w.size == 0 && i + 1 < widgets.size && widgets[i + 1].size == 0) { out += listOf(w, widgets[i + 1]); i += 2 }
            else { out += listOf(w); i += 1 }
        }
        return out
    }

    fun firstPageCapacity(cols: Int, rows: Int, widgetRows: Int): Int = cols * (rows - widgetRows).coerceAtLeast(0)

    fun pageCount(itemCount: Int, cols: Int, rows: Int, widgetRows: Int): Int {
        val cap0 = firstPageCapacity(cols, rows, widgetRows)
        val cap = cols * rows
        if (itemCount <= cap0) return 1
        return 1 + (itemCount - cap0 + cap - 1) / cap
    }

    /** Global index of slot (page,row,col) where row counts from the top of the page grid (after widgets on page 0). */
    fun indexFor(page: Int, row: Int, col: Int, cols: Int, rows: Int, widgetRows: Int): Int {
        val cap0 = firstPageCapacity(cols, rows, widgetRows)
        val cap = cols * rows
        val rowOffset = if (page == 0) widgetRows else 0
        val slot = (row - rowOffset).coerceAtLeast(0) * cols + col
        return if (page == 0) slot else cap0 + (page - 1) * cap + slot
    }

    fun move(items: List<Item>, from: Int, to: Int): List<Item> {
        if (from !in items.indices) return items
        val t = to.coerceIn(0, items.size - 1)
        if (t == from) return items
        val m = items.toMutableList()
        val it = m.removeAt(from)
        m.add(t, it)
        return m
    }

    /** Drop [dragIdx] onto [targetIdx]: app+app => new folder, app+folder => joins it. */
    fun mergeInto(items: List<Item>, dragIdx: Int, targetIdx: Int, newId: String, folderName: String = "Folder"): List<Item> {
        if (dragIdx == targetIdx || dragIdx !in items.indices || targetIdx !in items.indices) return items
        val drag = items[dragIdx] as? AppItem ?: return items
        val target = items[targetIdx]
        val result = items.toMutableList()
        when (target) {
            is AppItem -> result[targetIdx] = FolderItem(newId, folderName, listOf(target.pkg, drag.pkg))
            is FolderItem -> result[targetIdx] = target.copy(apps = target.apps + drag.pkg)
        }
        result.removeAt(dragIdx)
        return result
    }

    fun renameFolder(items: List<Item>, id: String, name: String): List<Item> =
        items.map { if (it is FolderItem && it.id == id) it.copy(name = name.ifBlank { "Folder" }) else it }

    /** Delete a folder: its apps go back onto the grid where the folder was. */
    fun deleteFolder(items: List<Item>, id: String): List<Item> = items.flatMap {
        if (it is FolderItem && it.id == id) it.apps.map { p -> AppItem(p) } else listOf(it)
    }

    /** Move [pkg] out of its folder and place it right after it. Folders with <=1 app dissolve. */
    fun extractFromFolder(items: List<Item>, id: String, pkg: String): List<Item> {
        val out = mutableListOf<Item>()
        for (it in items) {
            if (it is FolderItem && it.id == id && pkg in it.apps) {
                val rest = it.apps - pkg
                when {
                    rest.isEmpty() -> {}
                    rest.size == 1 -> out += AppItem(rest[0])
                    else -> out += it.copy(apps = rest)
                }
                out += AppItem(pkg)
            } else out += it
        }
        return out
    }

    fun toDock(l: Layout, pkg: String, at: Int = Int.MAX_VALUE): Layout {
        if (pkg in l.dock) return l
        if (l.dock.size >= DOCK_MAX) return l
        val items = l.items.filterNot { it is AppItem && it.pkg == pkg }
        val d = l.dock.toMutableList(); d.add(at.coerceIn(0, d.size), pkg)
        return l.copy(items = items, dock = d)
    }

    fun fromDock(l: Layout, pkg: String, atItem: Int = Int.MAX_VALUE): Layout {
        if (pkg !in l.dock) return l
        val items = l.items.toMutableList(); items.add(atItem.coerceIn(0, items.size), AppItem(pkg))
        return l.copy(items = items, dock = l.dock - pkg)
    }

    fun reorderDock(l: Layout, from: Int, to: Int): Layout {
        if (from !in l.dock.indices) return l
        val d = l.dock.toMutableList(); val p = d.removeAt(from); d.add(to.coerceIn(0, d.size), p)
        return l.copy(dock = d)
    }

    /** Hide an app from the home grid (it stays in the App Library). */
    fun hideApp(l: Layout, pkg: String): Layout = l.copy(
        items = l.items.filterNot { it is AppItem && it.pkg == pkg },
        dock = l.dock - pkg,
        hidden = l.hidden + pkg,
    )

    fun showApp(l: Layout, pkg: String): Layout =
        if (pkg !in l.hidden) l else l.copy(hidden = l.hidden - pkg, items = l.items + AppItem(pkg))

    /**
     * Sync with the installed set: drops uninstalled apps, appends new ones (sorted by caller),
     * and on first run seeds the dock with [defaultDock].
     */
    fun reconcile(l: Layout, installedSorted: List<String>, defaultDock: List<String>, virtual: List<String> = emptyList()): Layout {
        val installed = (installedSorted + virtual).toSet()
        var items = l.items.mapNotNull {
            when (it) {
                is AppItem -> if (it.pkg in installed && it.pkg !in l.hidden) it else null
                is FolderItem -> {
                    val a = it.apps.filter { p -> p in installed }
                    when { a.isEmpty() -> null; a.size == 1 -> AppItem(a[0]); else -> it.copy(apps = a) }
                }
            }
        }
        var dock = l.dock.filter { it in installed }
        if (!l.initialized) dock = defaultDock.filter { it in installed }.distinct().take(DOCK_MAX)
        val known = HashSet<String>()
        items.forEach { if (it is AppItem) known += it.pkg else if (it is FolderItem) known += it.apps }
        known += dock; known += l.hidden
        val fresh = (virtual + installedSorted).filter { it !in known }.distinct()
        items = items + fresh.map { AppItem(it) }
        return l.copy(items = items, dock = dock, hidden = l.hidden.filter { it in installed }.toSet(), initialized = true)
    }

    fun addWidget(l: Layout, w: WidgetSpec): Layout = l.copy(widgets = l.widgets + w)
    fun removeWidget(l: Layout, id: String): Layout = l.copy(widgets = l.widgets.filterNot { it.id == id })
    fun resizeWidget(l: Layout, id: String, size: Int): Layout = l.copy(widgets = l.widgets.map { if (it.id == id) it.copy(size = size) else it })
    fun moveWidget(l: Layout, id: String, delta: Int): Layout {
        val i = l.widgets.indexOfFirst { it.id == id }
        if (i < 0) return l
        val j = (i + delta).coerceIn(0, l.widgets.size - 1)
        if (i == j) return l
        val m = l.widgets.toMutableList(); val w = m.removeAt(i); m.add(j, w)
        return l.copy(widgets = m)
    }
}
