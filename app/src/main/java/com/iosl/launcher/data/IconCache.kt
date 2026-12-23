package com.iosl.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class IconCache(private val ctx: Context) {
    private val cache = LruCache<String, ImageBitmap>(160)
    private val size = 192

    fun peek(pkg: String): ImageBitmap? = cache.get(pkg)

    suspend fun get(pkg: String): ImageBitmap? {
        cache.get(pkg)?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val d: Drawable = ctx.packageManager.getApplicationIcon(pkg)
                val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val c = Canvas(bmp)
                if (d is AdaptiveIconDrawable) {
                    // Adaptive layers are 108dp with a 72dp safe zone: crop to the visible 66.7%.
                    val pad = (size * 0.25f).toInt()
                    d.setBounds(-pad, -pad, size + pad, size + pad)
                } else {
                    val inset = (size * 0.06f).toInt()
                    d.setBounds(inset, inset, size - inset, size - inset)
                }
                d.draw(c)
                bmp.asImageBitmap().also { cache.put(pkg, it) }
            } catch (e: Exception) {
                null
            }
        }
    }

    fun invalidate(pkg: String) { cache.remove(pkg) }
}
