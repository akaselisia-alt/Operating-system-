package com.iosl.launcher.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

object Ios {
    val Blue = Color(0xFF0A84FF)
    val Green = Color(0xFF34C759)
    val Red = Color(0xFFFF3B30)
    val Orange = Color(0xFFFF9F0A)
    val Yellow = Color(0xFFFFD60A)
    val Gray = Color(0xFF8E8E93)
    val Purple = Color(0xFFAF52DE)
}

@Immutable
data class Palette(val dark: Boolean) {
    val label: Color get() = if (dark) Color.White else Color(0xFF000000)
    val secondary: Color get() = if (dark) Color(0x99EBEBF5) else Color(0x993C3C43)
    val groupBg: Color get() = if (dark) Color(0xFF1C1C1E) else Color.White
    val pageBg: Color get() = if (dark) Color(0xFF000000) else Color(0xFFF2F2F7)
    val separator: Color get() = if (dark) Color(0x59545458) else Color(0x4A3C3C43)
    val glassTint: Color get() = if (dark) Color(0xFF1C1C1E) else Color.White
}

val LocalPalette = staticCompositionLocalOf { Palette(true) }
/** Pre-blurred wallpaper, drawn behind every glass surface so it genuinely refracts the backdrop. */
val LocalBackdrop = staticCompositionLocalOf<ImageBitmap?> { null }
val LocalRootSize = staticCompositionLocalOf { IntSize(1080, 2400) }
val LocalReduceMotion = staticCompositionLocalOf { false }
val LocalHaptics = staticCompositionLocalOf<(Boolean) -> Unit> { {} }

/**
 * Liquid-Glass-style surface: blurred wallpaper sampled in screen coordinates, tint, specular
 * gradient and a bright rim. Position it with Modifier.offset (not graphicsLayer) so the sampled
 * backdrop stays aligned while it animates.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    strength: Float = 1f,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val pal = LocalPalette.current
    val backdrop = LocalBackdrop.current
    val root = LocalRootSize.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    val tint = if (pal.dark) Color(0xFF2C2C2E).copy(alpha = 0.34f * strength) else Color.White.copy(alpha = 0.26f * strength)
    Box(
        modifier
            .onGloballyPositioned { origin = it.positionInRoot() }
            .clip(shape)
            .drawBehind {
                if (backdrop != null) {
                    drawImage(
                        backdrop,
                        dstOffset = IntOffset((-origin.x).roundToInt(), (-origin.y).roundToInt()),
                        dstSize = root,
                        filterQuality = FilterQuality.Medium,
                    )
                }
                drawRect(tint)
                drawRect(Brush.verticalGradient(listOf(Color.White.copy(0.20f * strength), Color.Transparent, Color.White.copy(0.05f * strength))))
            }
            .border(
                0.9.dp,
                Brush.linearGradient(listOf(Color.White.copy(0.65f), Color.White.copy(0.06f), Color.White.copy(0.32f))),
                shape,
            ),
        content = content,
    )
}
