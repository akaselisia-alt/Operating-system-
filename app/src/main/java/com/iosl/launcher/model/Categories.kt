package com.iosl.launcher.model

import android.content.pm.ApplicationInfo

/** App Library auto-organisation: declared Android category first, then name heuristics. */
object Categories {
    val order = listOf("Social", "Entertainment", "Games", "Photo & Video", "Productivity & Finance", "Information & Reading", "Travel", "Utilities")

    fun categoryOf(pkg: String, label: String, category: Int, virtual: Boolean = false): String {
        if (virtual) return "Utilities"
        when (category) {
            ApplicationInfo.CATEGORY_SOCIAL -> return "Social"
            ApplicationInfo.CATEGORY_GAME -> return "Games"
            ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO -> return "Entertainment"
            ApplicationInfo.CATEGORY_IMAGE -> return "Photo & Video"
            ApplicationInfo.CATEGORY_NEWS -> return "Information & Reading"
            ApplicationInfo.CATEGORY_MAPS -> return "Travel"
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> return "Productivity & Finance"
        }
        val s = (pkg + " " + label).lowercase()
        return when {
            Regex("camera|photo|gallery|picture|video").containsMatchIn(s) -> "Photo & Video"
            Regex("whatsapp|telegram|messag|chat|facebook|instagram|twitter|snap|mail|sms|dialer|phone|contacts|discord|signal").containsMatchIn(s) -> "Social"
            Regex("music|spotify|player|youtube|netflix|radio|podcast|tv").containsMatchIn(s) -> "Entertainment"
            Regex("game|play\\.games").containsMatchIn(s) -> "Games"
            Regex("bank|pay|wallet|finance|docs|sheet|office|note|calendar|drive|keep").containsMatchIn(s) -> "Productivity & Finance"
            Regex("news|reader|book|weather|browser|chrome|firefox|wiki").containsMatchIn(s) -> "Information & Reading"
            Regex("maps|uber|travel|taxi|flight|hotel|transit").containsMatchIn(s) -> "Travel"
            else -> "Utilities"
        }
    }

    fun group(apps: Collection<AppEntry>): List<Pair<String, List<AppEntry>>> =
        apps.groupBy { categoryOf(it.pkg, it.label, it.category, it.virtual) }
            .mapValues { (_, v) -> v.sortedBy { it.label.lowercase() } }
            .toList()
            .sortedWith(compareByDescending<Pair<String, List<AppEntry>>> { it.second.size }.thenBy { order.indexOf(it.first) })
}
