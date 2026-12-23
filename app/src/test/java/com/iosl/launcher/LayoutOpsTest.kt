package com.iosl.launcher

import com.iosl.launcher.model.*
import org.junit.Assert.*
import org.junit.Test

class LayoutOpsTest {
    private fun apps(vararg p: String) = p.map { AppItem(it) }

    @Test fun moveReorders() {
        val r = LayoutOps.move(apps("a", "b", "c", "d"), 0, 2)
        assertEquals(apps("b", "c", "a", "d"), r)
    }

    @Test fun moveClampsOutOfRangeTarget() {
        val r = LayoutOps.move(apps("a", "b", "c"), 0, 99)
        assertEquals(apps("b", "c", "a"), r)
    }

    @Test fun mergeCreatesFolder() {
        val r = LayoutOps.mergeInto(apps("a", "b", "c"), 0, 2, "f1")
        assertEquals(2, r.size)
        assertEquals(AppItem("b"), r[0])
        val f = r[1] as FolderItem
        assertEquals(listOf("c", "a"), f.apps)
    }

    @Test fun mergeIntoExistingFolder() {
        val items = listOf(FolderItem("f", "Folder", listOf("a", "b")), AppItem("c"))
        val r = LayoutOps.mergeInto(items, 1, 0, "x")
        assertEquals(1, r.size)
        assertEquals(listOf("a", "b", "c"), (r[0] as FolderItem).apps)
    }

    @Test fun mergeFolderOntoAppIsIgnored() {
        val items = listOf(FolderItem("f", "F", listOf("a", "b")), AppItem("c"))
        assertEquals(items, LayoutOps.mergeInto(items, 0, 1, "x"))
    }

    @Test fun renameFolderBlankFallsBack() {
        val items = listOf<Item>(FolderItem("f", "Old", listOf("a", "b")))
        assertEquals("New", (LayoutOps.renameFolder(items, "f", "New")[0] as FolderItem).name)
        assertEquals("Folder", (LayoutOps.renameFolder(items, "f", "  ")[0] as FolderItem).name)
    }

    @Test fun deleteFolderReturnsApps() {
        val items = listOf(AppItem("x"), FolderItem("f", "F", listOf("a", "b")), AppItem("y"))
        assertEquals(apps("x", "a", "b", "y"), LayoutOps.deleteFolder(items, "f"))
    }

    @Test fun extractDissolvesSmallFolder() {
        val items = listOf<Item>(FolderItem("f", "F", listOf("a", "b")))
        assertEquals(apps("b", "a"), LayoutOps.extractFromFolder(items, "f", "a"))
    }

    @Test fun extractKeepsLargerFolder() {
        val items = listOf<Item>(FolderItem("f", "F", listOf("a", "b", "c")))
        val r = LayoutOps.extractFromFolder(items, "f", "a")
        assertEquals(listOf("b", "c"), (r[0] as FolderItem).apps)
        assertEquals(AppItem("a"), r[1])
    }

    @Test fun dockHoldsMaxFour() {
        var l = Layout(items = apps("a", "b", "c", "d", "e"))
        listOf("a", "b", "c", "d", "e").forEach { l = LayoutOps.toDock(l, it) }
        assertEquals(listOf("a", "b", "c", "d"), l.dock)
        assertEquals(apps("e"), l.items)
    }

    @Test fun fromDockReturnsToGrid() {
        val l = LayoutOps.fromDock(Layout(items = apps("a"), dock = listOf("b")), "b", 0)
        assertEquals(apps("b", "a"), l.items)
        assertTrue(l.dock.isEmpty())
    }

    @Test fun hideAndShow() {
        val l = LayoutOps.hideApp(Layout(items = apps("a", "b"), dock = listOf("c")), "a")
        assertEquals(apps("b"), l.items)
        assertTrue("a" in l.hidden)
        assertEquals(apps("b", "a"), LayoutOps.showApp(l, "a").items)
    }

    @Test fun reconcileSeedsDockAndAppendsNew() {
        val l = LayoutOps.reconcile(Layout(), listOf("a", "b", "c"), listOf("b", "zzz"))
        assertEquals(listOf("b"), l.dock)
        assertEquals(apps("a", "c"), l.items)
        assertTrue(l.initialized)
    }

    @Test fun reconcileDropsUninstalledAndDissolvesFolders() {
        val start = Layout(items = listOf(AppItem("gone"), FolderItem("f", "F", listOf("a", "gone2"))), dock = listOf("a2"), initialized = true)
        val l = LayoutOps.reconcile(start, listOf("a", "a2", "new"), emptyList())
        assertEquals(apps("a", "new"), l.items)
        assertEquals(listOf("a2"), l.dock)
    }

    @Test fun reconcileDoesNotReAddHidden() {
        val start = Layout(items = apps("a"), hidden = setOf("h"), initialized = true)
        val l = LayoutOps.reconcile(start, listOf("a", "h"), emptyList())
        assertEquals(apps("a"), l.items)
    }

    @Test fun pageMathWithWidgets() {
        // 4 cols x 6 rows, a medium widget (2 rows) leaves 16 slots on page 0
        assertEquals(16, LayoutOps.firstPageCapacity(4, 6, 2))
        assertEquals(1, LayoutOps.pageCount(16, 4, 6, 2))
        assertEquals(2, LayoutOps.pageCount(17, 4, 6, 2))
        assertEquals(3, LayoutOps.pageCount(16 + 24 + 1, 4, 6, 2))
        assertEquals(0, LayoutOps.indexFor(0, 2, 0, 4, 6, 2))
        assertEquals(16, LayoutOps.indexFor(1, 0, 0, 4, 6, 2))
        assertEquals(16 + 24 + 5, LayoutOps.indexFor(2, 1, 1, 4, 6, 2))
    }

    @Test fun widgetRowsPairSmall() {
        val s = { id: String -> WidgetSpec(id, "clock", 0) }
        assertEquals(2, LayoutOps.widgetRows(listOf(s("1"), s("2"))))
        assertEquals(4, LayoutOps.widgetRows(listOf(s("1"), s("2"), s("3"))))
        assertEquals(4, LayoutOps.widgetRows(listOf(WidgetSpec("L", "calendar", 2))))
    }

    @Test fun widgetResizeAndMove() {
        var l = Layout(widgets = listOf(WidgetSpec("a", "clock", 0), WidgetSpec("b", "battery", 1)))
        l = LayoutOps.resizeWidget(l, "a", 2)
        assertEquals(2, l.widgets[0].size)
        l = LayoutOps.moveWidget(l, "a", 1)
        assertEquals("b", l.widgets[0].id)
        l = LayoutOps.removeWidget(l, "b")
        assertEquals(1, l.widgets.size)
    }

    @Test fun jsonRoundTrip() {
        val l = Layout(
            items = listOf(AppItem("a"), FolderItem("f", "My \"Folder\"", listOf("b", "c"))),
            dock = listOf("d"), widgets = listOf(WidgetSpec("w", "notes", 1)), hidden = setOf("h"), initialized = true,
        )
        assertEquals(l, Json.layoutFromJson(Json.layoutToJson(l)))
        val p = Prefs(appearance = 2, wallpaper = 3, note = "hello\nworld", reduceMotion = true)
        assertEquals(p, Json.prefsFromJson(Json.prefsToJson(p)))
    }

    @Test fun corruptJsonFallsBackToDefaults() {
        assertEquals(Layout(), Json.layoutFromJson("{not json"))
        assertEquals(Prefs(), Json.prefsFromJson("nope"))
        assertEquals(Layout(), Json.layoutFromJson(null))
    }
}

class CategoriesTest {
    @Test fun declaredCategoryWins() {
        assertEquals("Games", Categories.categoryOf("com.x", "Whatever", android.content.pm.ApplicationInfo.CATEGORY_GAME))
        assertEquals("Social", Categories.categoryOf("com.x", "Whatever", android.content.pm.ApplicationInfo.CATEGORY_SOCIAL))
    }

    @Test fun heuristicsFallback() {
        assertEquals("Photo & Video", Categories.categoryOf("com.android.camera", "Camera", -1))
        assertEquals("Social", Categories.categoryOf("org.telegram", "Telegram", -1))
        assertEquals("Utilities", Categories.categoryOf("com.foo.bar", "Torch", -1))
        assertEquals("Utilities", Categories.categoryOf("launcher.settings", "Settings", -1, virtual = true))
    }

    @Test fun groupingSortsBySizeThenName() {
        val apps = listOf(
            AppEntry("a", "Zed", -1), AppEntry("b", "Alpha", -1), AppEntry("org.telegram", "Telegram", -1),
        )
        val g = Categories.group(apps)
        assertEquals("Utilities", g[0].first)
        assertEquals(listOf("Alpha", "Zed"), g[0].second.map { it.label })
    }
}

class SearchFilterTest {
    private val apps = listOf(AppEntry("1", "Camera"), AppEntry("2", "Calculator"), AppEntry("3", "Scanner Camera"), AppEntry("4", "Clock"))

    @Test fun blankReturnsAllSorted() {
        assertEquals(listOf("Calculator", "Camera", "Clock", "Scanner Camera"), com.iosl.launcher.ui.filterApps(apps, "  ").map { it.label })
    }

    @Test fun prefixBeforeSubstring() {
        assertEquals(listOf("Camera", "Scanner Camera"), com.iosl.launcher.ui.filterApps(apps, "cam").map { it.label })
    }

    @Test fun caseInsensitiveAndNoMatch() {
        assertEquals(listOf("Clock"), com.iosl.launcher.ui.filterApps(apps, "CLO").map { it.label })
        assertTrue(com.iosl.launcher.ui.filterApps(apps, "zzz").isEmpty())
    }
}
