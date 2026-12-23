package com.iosl.launcher

import android.app.Application
import android.net.Uri
import android.view.View
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.iosl.launcher.data.*
import com.iosl.launcher.model.*
import com.iosl.launcher.system.SystemControls
import com.iosl.launcher.ui.WallState
import com.iosl.launcher.ui.Wallpapers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    val repo = AppRepository(app)
    val store = LauncherStore(app)
    val icons = IconCache(app)
    val system = SystemControls(app)

    private val _apps = MutableStateFlow<Map<String, AppEntry>>(emptyMap())
    val apps: StateFlow<Map<String, AppEntry>> = _apps
    private val _layout = MutableStateFlow(Layout())
    val layout: StateFlow<Layout> = _layout
    private val _prefs = MutableStateFlow(Prefs())
    val prefs: StateFlow<Prefs> = _prefs
    private val _wall = MutableStateFlow<WallState?>(null)
    val wall: StateFlow<WallState?> = _wall
    val locked = MutableStateFlow(true)
    val ready = MutableStateFlow(false)

    private var screenW = 0
    private var screenH = 0
    private var wallKey = ""
    private var wallJob: Job? = null

    init {
        viewModelScope.launch {
            val (l, p) = store.load()
            _layout.value = l; _prefs.value = p
            refreshApps()
            ready.value = true
        }
    }

    /** Re-query PackageManager; called at start and whenever packages change. */
    fun refreshApps() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { repo.loadApps() }
            val dock = withContext(Dispatchers.IO) { repo.defaultDock() }
            _apps.value = list.associateBy { it.pkg }
            val real = list.filterNot { it.virtual }.map { it.pkg }
            val l = LayoutOps.reconcile(_layout.value, real, dock, Virtual.all)
            updateLayout(l)
        }
    }

    fun updateLayout(l: Layout) {
        if (l == _layout.value) return
        _layout.value = l
        viewModelScope.launch { store.saveLayout(l) }
    }
    fun mutateLayout(f: (Layout) -> Layout) = updateLayout(f(_layout.value))

    fun updatePrefs(f: (Prefs) -> Prefs) {
        val p = f(_prefs.value)
        if (p == _prefs.value) return
        val wallChanged = p.wallpaper != _prefs.value.wallpaper || p.customWallpaper != _prefs.value.customWallpaper
        _prefs.value = p
        viewModelScope.launch { store.savePrefs(p) }
        if (wallChanged) rebuildWall()
    }

    fun onScreenSize(w: Int, h: Int) {
        if (w <= 0 || h <= 0 || (w == screenW && h == screenH && _wall.value != null)) return
        screenW = w; screenH = h
        rebuildWall()
    }

    private fun rebuildWall() {
        if (screenW <= 0) return
        // render at reduced resolution: plenty for a wallpaper and keeps memory low
        val s = if (screenW > 720) 0.5f else 1f
        val w = (screenW * s).toInt(); val h = (screenH * s).toInt()
        val p = _prefs.value
        val key = "${p.wallpaper}/${p.customWallpaper}/$w/$h"
        wallJob?.cancel()
        wallJob = viewModelScope.launch {
            val ws = withContext(Dispatchers.Default) { Wallpapers.build(getApplication(), p.wallpaper, p.customWallpaper, w, h) }
            wallKey = key
            _wall.value = ws
        }
    }

    fun setPhotoWallpaper(uri: Uri, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { Wallpapers.importPhoto(getApplication(), uri, (screenW * if (screenW > 720) 0.5f else 1f).toInt(), (screenH * if (screenW > 720) 0.5f else 1f).toInt()) }
            if (ok) { _wall.value = null; updatePrefs { it.copy(customWallpaper = true, lockDepth = false) }; rebuildWall() }
            onDone(ok)
        }
    }

    fun launch(pkg: String, view: View?, x: Int, y: Int, w: Int, h: Int): Boolean = repo.launch(pkg, view, x, y, w, h)

    fun newId(): String = UUID.randomUUID().toString().take(8)
    fun resetLayout() { updateLayout(Layout()); refreshApps() }
}
