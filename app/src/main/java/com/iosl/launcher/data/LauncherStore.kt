package com.iosl.launcher.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.iosl.launcher.model.Json
import com.iosl.launcher.model.Layout
import com.iosl.launcher.model.Prefs
import kotlinx.coroutines.flow.first

private val Context.dataStore by preferencesDataStore(name = "launcher")

/** Persists the home layout and the user's settings with Jetpack DataStore. */
class LauncherStore(private val ctx: Context) {
    private val kLayout = stringPreferencesKey("layout")
    private val kPrefs = stringPreferencesKey("prefs")

    suspend fun load(): Pair<Layout, Prefs> {
        val p = ctx.dataStore.data.first()
        return Json.layoutFromJson(p[kLayout]) to Json.prefsFromJson(p[kPrefs])
    }

    suspend fun saveLayout(l: Layout) { ctx.dataStore.edit { it[kLayout] = Json.layoutToJson(l) } }
    suspend fun savePrefs(p: Prefs) { ctx.dataStore.edit { it[kPrefs] = Json.prefsToJson(p) } }
}
