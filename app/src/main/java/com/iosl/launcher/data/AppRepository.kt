package com.iosl.launcher.data

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.view.View
import com.iosl.launcher.model.AppEntry

object Virtual {
    const val SETTINGS = "launcher.settings"
    const val WALLPAPER = "launcher.wallpaper"
    val all = listOf(SETTINGS)
    fun isVirtual(pkg: String) = pkg.startsWith("launcher.")
}

class AppRepository(private val ctx: Context) {
    private val pm: PackageManager = ctx.packageManager

    @Suppress("DEPRECATION")
    fun loadApps(): List<AppEntry> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val seen = HashSet<String>()
        val out = ArrayList<AppEntry>()
        for (ri in pm.queryIntentActivities(intent, 0)) {
            val pkg = ri.activityInfo.packageName
            if (pkg == ctx.packageName || !seen.add(pkg)) continue
            val installTime = try { pm.getPackageInfo(pkg, 0).firstInstallTime } catch (e: Exception) { 0L }
            out += AppEntry(pkg, ri.loadLabel(pm).toString(), ri.activityInfo.applicationInfo.category, installTime)
        }
        out += AppEntry(Virtual.SETTINGS, "Settings", virtual = true)
        return out.sortedBy { it.label.lowercase() }
    }

    /** Best-effort defaults for the dock: dialer, messages, browser, camera. */
    @Suppress("DEPRECATION")
    fun defaultDock(): List<String> {
        fun pkgFor(i: Intent): String? = pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
            ?.takeIf { it != "android" && it != ctx.packageName }
        return listOfNotNull(
            pkgFor(Intent(Intent.ACTION_DIAL)),
            pkgFor(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))),
            pkgFor(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))),
            pkgFor(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
        ).distinct()
    }

    /** Launch an installed app, using the system scale-up animation from the icon's bounds when known. */
    fun launch(pkg: String, view: View?, x: Int = 0, y: Int = 0, w: Int = 0, h: Int = 0): Boolean {
        val i = pm.getLaunchIntentForPackage(pkg) ?: return false
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return try {
            val opts = if (view != null && w > 0) ActivityOptions.makeScaleUpAnimation(view, x, y, w, h).toBundle() else null
            ctx.startActivity(i, opts)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun openAppInfo(pkg: String) {
        ctx.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun uninstall(pkg: String) {
        ctx.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun webSearch(q: String) {
        val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { ctx.startActivity(i) } catch (e: Exception) { /* no browser installed */ }
    }
}
