package com.iosl.launcher.model

import org.json.JSONArray
import org.json.JSONObject

/** One cell of the home grid: an app or a folder. */
sealed interface Item { val key: String }
data class AppItem(val pkg: String) : Item { override val key: String get() = "a:$pkg" }
data class FolderItem(val id: String, val name: String, val apps: List<String>) : Item { override val key: String get() = "f:$id" }

/** kind: clock | calendar | battery | notes.  size: 0 small (2x2), 1 medium (4x2), 2 large (4x4). */
data class WidgetSpec(val id: String, val kind: String, val size: Int)

data class Layout(
    val items: List<Item> = emptyList(),
    val dock: List<String> = emptyList(),
    val widgets: List<WidgetSpec> = emptyList(),
    val hidden: Set<String> = emptySet(),
    val initialized: Boolean = false,
)

data class AppEntry(
    val pkg: String,
    val label: String,
    val category: Int = -1,
    val installTime: Long = 0L,
    val virtual: Boolean = false,
)

data class Prefs(
    val appearance: Int = 0,          // 0 automatic (system), 1 light, 2 dark
    val wallpaper: Int = 0,           // index into generated wallpapers
    val customWallpaper: Boolean = false,
    val lockColor: Int = 0,           // index into lock clock palette
    val lockWeight: Int = 1,          // 0 light, 1 bold, 2 heavy
    val lockDepth: Boolean = true,
    val lockWidgets: Boolean = true,
    val showLabels: Boolean = true,
    val largeIcons: Boolean = false,
    val reduceMotion: Boolean = false,
    val haptics: Boolean = true,
    val note: String = "Tap to edit this note.",
)

object Json {
    fun layoutToJson(l: Layout): String {
        val o = JSONObject()
        val items = JSONArray()
        l.items.forEach {
            when (it) {
                is AppItem -> items.put(JSONObject().put("t", "a").put("p", it.pkg))
                is FolderItem -> items.put(JSONObject().put("t", "f").put("i", it.id).put("n", it.name).put("a", JSONArray(it.apps)))
            }
        }
        o.put("items", items)
        o.put("dock", JSONArray(l.dock))
        val ws = JSONArray()
        l.widgets.forEach { ws.put(JSONObject().put("i", it.id).put("k", it.kind).put("s", it.size)) }
        o.put("widgets", ws)
        o.put("hidden", JSONArray(l.hidden.toList()))
        o.put("init", l.initialized)
        return o.toString()
    }

    fun layoutFromJson(s: String?): Layout {
        if (s.isNullOrBlank()) return Layout()
        return try {
            val o = JSONObject(s)
            val items = mutableListOf<Item>()
            val ia = o.optJSONArray("items") ?: JSONArray()
            for (i in 0 until ia.length()) {
                val e = ia.getJSONObject(i)
                if (e.getString("t") == "a") items += AppItem(e.getString("p"))
                else {
                    val a = e.getJSONArray("a")
                    items += FolderItem(e.getString("i"), e.getString("n"), List(a.length()) { a.getString(it) })
                }
            }
            val da = o.optJSONArray("dock") ?: JSONArray()
            val wa = o.optJSONArray("widgets") ?: JSONArray()
            val ha = o.optJSONArray("hidden") ?: JSONArray()
            Layout(
                items, List(da.length()) { da.getString(it) },
                List(wa.length()) { val w = wa.getJSONObject(it); WidgetSpec(w.getString("i"), w.getString("k"), w.getInt("s")) },
                List(ha.length()) { ha.getString(it) }.toSet(), o.optBoolean("init", false),
            )
        } catch (e: Exception) {
            Layout()
        }
    }

    fun prefsToJson(p: Prefs): String = JSONObject()
        .put("ap", p.appearance).put("wp", p.wallpaper).put("cw", p.customWallpaper)
        .put("lc", p.lockColor).put("lw", p.lockWeight).put("ld", p.lockDepth).put("lk", p.lockWidgets)
        .put("sl", p.showLabels).put("li", p.largeIcons).put("rm", p.reduceMotion).put("hp", p.haptics)
        .put("nt", p.note).toString()

    fun prefsFromJson(s: String?): Prefs {
        if (s.isNullOrBlank()) return Prefs()
        return try {
            val o = JSONObject(s); val d = Prefs()
            Prefs(
                o.optInt("ap", d.appearance), o.optInt("wp", d.wallpaper), o.optBoolean("cw", d.customWallpaper),
                o.optInt("lc", d.lockColor), o.optInt("lw", d.lockWeight), o.optBoolean("ld", d.lockDepth),
                o.optBoolean("lk", d.lockWidgets), o.optBoolean("sl", d.showLabels), o.optBoolean("li", d.largeIcons),
                o.optBoolean("rm", d.reduceMotion), o.optBoolean("hp", d.haptics), o.optString("nt", d.note),
            )
        } catch (e: Exception) {
            Prefs()
        }
    }
}
