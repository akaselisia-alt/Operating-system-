package com.iosl.launcher.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iosl.launcher.LauncherViewModel
import com.iosl.launcher.data.Virtual

/** Continuous-corner approximation used by every app icon (22.37% of the edge, as on iOS). */
fun iconShape(size: Dp) = RoundedCornerShape(size * 0.2237f)

@Composable
fun AppIconImage(pkg: String, vm: LauncherViewModel, size: Dp, modifier: Modifier = Modifier) {
    val shape = iconShape(size)
    val bmp by produceState<ImageBitmap?>(vm.icons.peek(pkg), pkg) { value = vm.icons.get(pkg) }
    Box(
        modifier.size(size).shadow(3.dp, shape, clip = false, ambientColor = Color.Black.copy(0.3f), spotColor = Color.Black.copy(0.3f)).clip(shape),
        contentAlignment = Alignment.Center,
    ) {
        if (Virtual.isVirtual(pkg)) VirtualIcon(pkg, size)
        else {
            val b = bmp
            if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Box(Modifier.fillMaxSize().background(Color(0x33808080)))
        }
        // glass rim + sheen so third-party icons share the iOS 26 look
        Box(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.White.copy(0.16f), Color.Transparent, Color.Black.copy(0.06f))))
                .border(0.8.dp, Brush.linearGradient(listOf(Color.White.copy(0.6f), Color.White.copy(0.05f), Color.White.copy(0.3f))), shape),
        )
    }
}

@Composable
fun VirtualIcon(pkg: String, size: Dp) {
    when (pkg) {
        Virtual.SETTINGS -> Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFB9BCC4), Color(0xFF7D818B)))), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Settings, null, Modifier.size(size * 0.66f), tint = Color(0xFF2C2C2E))
        }
        else -> Box(Modifier.fillMaxSize().background(Ios.Gray))
    }
}

@Composable
fun IconLabel(text: String, modifier: Modifier = Modifier, color: Color = Color.White) {
    Text(
        text, modifier, color = color, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium,
        style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(0.45f), Offset(0f, 1f), 3f)),
    )
}

/** iOS-style switch. */
/**
 * Toggle in the style of the Kyant0 catalog `LiquidToggle`: a 64x28 track and a thumb that grows and turns
 * translucent while pressed, can be dragged, and springs to its end. Drawn with plain Compose
 * (no lens refraction or chromatic aberration).
 */
@Composable
fun IosSwitch(checked: Boolean, onChange: (Boolean) -> Unit, label: String) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val dragPx = with(density) { 20.dp.toPx() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val frac = remember { androidx.compose.animation.core.Animatable(if (checked) 1f else 0f) }
    var pressed by remember { mutableStateOf(false) }
    var dragged by remember { mutableStateOf(false) }
    val press by androidx.compose.animation.core.animateFloatAsState(if (pressed) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 700f), label = "press")
    LaunchedEffect(checked) { if (!pressed) frac.animateTo(if (checked) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 600f)) }
    val off = Color(0x40787880)
    Box(
        Modifier.size(64.dp, 31.dp)
            .semantics { contentDescription = label + if (checked) ", on" else ", off" }
            .pointerInput(checked) {
                detectTapGestures(onPress = { pressed = true; tryAwaitRelease(); pressed = false }, onTap = { onChange(!checked) })
            }
            .pointerInput(checked) {
                detectHorizontalDragGestures(
                    onDragStart = { pressed = true; dragged = false },
                    onDragEnd = {
                        pressed = false
                        val on = frac.value >= 0.5f
                        scope.launch { frac.animateTo(if (on) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 600f)) }
                        if (on != checked) onChange(on)
                    },
                    onDragCancel = { pressed = false; scope.launch { frac.animateTo(if (checked) 1f else 0f) } },
                ) { c, dx -> c.consume(); scope.launch { frac.snapTo((frac.value + dx / dragPx).coerceIn(0f, 1f)) } }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.size(64.dp, 28.dp).clip(CircleShape).background(androidx.compose.ui.graphics.lerp(off, Ios.Green, frac.value)))
        Box(
            Modifier.size(40.dp, 24.dp)
                .graphicsLayer {
                    translationX = 2.dp.toPx() + frac.value * 20.dp.toPx()
                    val sc = 1f + 0.22f * press; scaleX = sc; scaleY = sc
                }
                .shadow(3.dp, CircleShape)
                .background(Color.White.copy(alpha = 1f - 0.35f * press), CircleShape)
                .border(0.8.dp, Color.White.copy(alpha = 0.6f * press), CircleShape),
        )
    }
}

@Composable
fun GlassCircleButton(icon: ImageVector, desc: String, size: Dp = 52.dp, active: Boolean = false, activeColor: Color = Color.White, onClick: () -> Unit) {
    val haptic = LocalHaptics.current
    GlassSurface(
        Modifier.size(size).clickable(onClickLabel = desc) { haptic(false); onClick() }.semantics { contentDescription = desc },
        CircleShape, strength = if (active) 2.2f else 1f,
    ) {
        if (active) Box(Modifier.fillMaxSize().background(activeColor.copy(0.92f)))
        Icon(icon, null, Modifier.align(Alignment.Center).size(size * 0.46f), tint = if (active && activeColor == Color.White) Color.Black else if (active) Color.White else Color.White)
    }
}

@Composable
fun SectionHeader(text: String) {
    val pal = LocalPalette.current
    Text(text.uppercase(), Modifier.padding(start = 32.dp, top = 22.dp, bottom = 7.dp), color = pal.secondary, fontSize = 13.sp)
}

@Composable
fun GroupCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val pal = LocalPalette.current
    Column(modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(pal.groupBg), content = content)
}

@Composable
fun Row26(
    title: String, subtitle: String? = null, value: String? = null, tint: Color? = null, icon: ImageVector? = null,
    trailing: @Composable (() -> Unit)? = null, showChevron: Boolean = false, destructive: Boolean = false, onClick: (() -> Unit)? = null,
) {
    val pal = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClickLabel = title) { onClick() } else Modifier)
            .heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null && tint != null) {
            Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(tint), contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(19.dp), tint = Color.White)
            }
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = if (destructive) Ios.Red else pal.label, fontSize = 17.sp)
            if (subtitle != null) Text(subtitle, color = pal.secondary, fontSize = 13.sp)
        }
        if (value != null) Text(value, color = pal.secondary, fontSize = 17.sp)
        if (trailing != null) { Spacer(Modifier.width(8.dp)); trailing() }
        if (showChevron) Text("›", color = pal.secondary, fontSize = 22.sp, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
fun Hairline(startInset: Dp = 16.dp) {
    val pal = LocalPalette.current
    Box(Modifier.fillMaxWidth().padding(start = startInset).height(0.5.dp).background(pal.separator))
}

@Composable
fun rememberAppContext() = LocalContext.current
