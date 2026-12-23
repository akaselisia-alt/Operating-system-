package com.iosl.launcher.ui

import android.graphics.*
import android.net.Uri
import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import kotlin.math.max

/** Procedurally generated wallpapers; each has an optional foreground layer so the lock clock can sit behind it (depth effect). */
class WallState(val bg: ImageBitmap, val fg: ImageBitmap?, val backdrop: ImageBitmap, val luminance: Float)

object Wallpapers {
    val names = listOf("Aurora", "Dusk", "Ocean", "Ember", "Meadow", "Orchid", "Slate", "Midnight")
    private val sky = listOf(
        intArrayOf(0xFF0B1B3A.toInt(), 0xFF2B6CB0.toInt(), 0xFF7EE0C3.toInt()),
        intArrayOf(0xFF2D1B4E.toInt(), 0xFFD6567D.toInt(), 0xFFFFB86B.toInt()),
        intArrayOf(0xFF021B30.toInt(), 0xFF0A6BA8.toInt(), 0xFF6FD3F0.toInt()),
        intArrayOf(0xFF2A0A12.toInt(), 0xFFC1272D.toInt(), 0xFFFFA24C.toInt()),
        intArrayOf(0xFF0E3B2E.toInt(), 0xFF3C9D6B.toInt(), 0xFFD9F27A.toInt()),
        intArrayOf(0xFF2A1148.toInt(), 0xFF8E44C7.toInt(), 0xFFF3A6E6.toInt()),
        intArrayOf(0xFF15181D.toInt(), 0xFF4A5568.toInt(), 0xFFB8C2D0.toInt()),
        intArrayOf(0xFF03040B.toInt(), 0xFF141B4D.toInt(), 0xFF5A4CC4.toInt()),
    )

    fun render(idx: Int, w: Int, h: Int): Pair<Bitmap, Bitmap?> {
        val c = sky[idx.mod(sky.size)]
        val bg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bg)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(c[0], c[1], c[2]), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        // soft glowing orbs
        val rnd = java.util.Random(idx * 7919L + 13)
        for (i in 0 until 5) {
            val rx = rnd.nextFloat() * w; val ry = rnd.nextFloat() * h * 0.8f; val r = w * (0.35f + rnd.nextFloat() * 0.5f)
            val col = c[(i + 1) % 3]
            p.shader = RadialGradient(rx, ry, r, intArrayOf((col and 0x00FFFFFF) or 0x66000000, col and 0x00FFFFFF), null, Shader.TileMode.CLAMP)
            cv.drawCircle(rx, ry, r, p)
        }
        // sun / moon
        p.shader = RadialGradient(w * 0.7f, h * 0.30f, w * 0.22f, intArrayOf(0xCCFFFFFF.toInt(), 0x00FFFFFF), null, Shader.TileMode.CLAMP)
        cv.drawCircle(w * 0.7f, h * 0.30f, w * 0.22f, p)
        p.shader = null

        // foreground peaks that rise through the lock-screen clock
        val fg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val fc = Canvas(fg)
        val dark = c[0]
        val layers = listOf(0.10f to 0.55f, 0.30f to 0.68f, 0.55f to 0.80f)
        layers.forEachIndexed { li, (peakShift, base) ->
            val path = Path()
            val top = h * (0.18f + li * 0.20f)
            path.moveTo(0f, h.toFloat())
            path.lineTo(0f, h * base)
            path.lineTo(w * (0.18f + peakShift * 0.3f), h * base - (h * base - top) * (0.55f - li * 0.1f))
            path.lineTo(w * (0.40f + peakShift * 0.4f), top)
            path.lineTo(w * (0.62f + peakShift * 0.2f), h * base - (h * base - top) * 0.6f)
            path.lineTo(w.toFloat(), h * base + h * 0.02f)
            path.lineTo(w.toFloat(), h.toFloat())
            path.close()
            val mix = 0.35f + li * 0.25f
            val col = blend(dark, 0xFF000000.toInt(), mix)
            val lp = Paint(Paint.ANTI_ALIAS_FLAG)
            lp.shader = LinearGradient(0f, top, 0f, h.toFloat(), blend(col, c[2], 0.25f - li * 0.05f), col, Shader.TileMode.CLAMP)
            fc.drawPath(path, lp)
        }
        return bg to fg
    }

    private fun blend(a: Int, b: Int, t: Float): Int {
        fun ch(s: Int) = ((a shr s and 255) * (1 - t) + (b shr s and 255) * t).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    /** Decode a user photo, centre-cropped to the screen aspect ratio (no storage permission: the picker grants the Uri). */
    fun importPhoto(ctx: Context, uri: Uri, w: Int, h: Int): Boolean {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            var sample = 1
            while (opts.outWidth / (sample * 2) >= w && opts.outHeight / (sample * 2) >= h) sample *= 2
            val src = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return false
            val scale = max(w.toFloat() / src.width, h.toFloat() / src.height)
            val sw = (w / scale).toInt().coerceAtMost(src.width); val sh = (h / scale).toInt().coerceAtMost(src.height)
            val crop = Bitmap.createBitmap(src, (src.width - sw) / 2, (src.height - sh) / 2, sw, sh)
            val out = Bitmap.createScaledBitmap(crop, w, h, true)
            File(ctx.filesDir, "wallpaper.jpg").outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            true
        } catch (e: Exception) { false }
    }

    fun build(ctx: Context, idx: Int, custom: Boolean, w: Int, h: Int): WallState {
        var bg: Bitmap; var fg: Bitmap? = null
        val f = File(ctx.filesDir, "wallpaper.jpg")
        if (custom && f.exists()) {
            bg = BitmapFactory.decodeFile(f.path)?.let { Bitmap.createScaledBitmap(it, w, h, true) } ?: render(idx, w, h).also { fg = it.second }.first
        } else { val r = render(idx, w, h); bg = r.first; fg = r.second }
        // backdrop = composite, shrunk and re-expanded (bilinear) for a cheap, GPU-free blur
        val comp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(comp).apply { drawBitmap(bg, 0f, 0f, null); fg?.let { drawBitmap(it, 0f, 0f, null) } }
        val tiny = Bitmap.createScaledBitmap(comp, (w / 28).coerceAtLeast(8), (h / 28).coerceAtLeast(8), true)
        val soft = Bitmap.createScaledBitmap(tiny, w / 4, h / 4, true)
        var sum = 0f
        val px = IntArray(64)
        val t8 = Bitmap.createScaledBitmap(comp, 8, 8, true); t8.getPixels(px, 0, 8, 0, 0, 8, 8)
        px.forEach { sum += (0.299f * (it shr 16 and 255) + 0.587f * (it shr 8 and 255) + 0.114f * (it and 255)) / 255f }
        return WallState(bg.asImageBitmap(), fg?.asImageBitmap(), soft.asImageBitmap(), sum / 64f)
    }
}
