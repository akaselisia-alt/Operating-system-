package com.iosl.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.math.roundToInt

class TabSpec(val icon: ImageVector, val label: String)

/**
 * A floating "liquid glass" bottom tab bar: a capsule of glass with a glass thumb that
 * slides between tabs, can be dragged, grows slightly while pressed and springs into place.
 *
 * Behaviour modelled on the Kyant0 AndroidLiquidGlass catalog `LiquidBottomTabs` demo, but written
 * from scratch against this project's own [GlassSurface] so it needs no extra dependency
 * (the library requires Kotlin 2.3 / Compose 1.10, this project is on Kotlin 1.9 / Compose 1.6).
 * There is no real lens refraction here: the glass is the blurred-wallpaper + tint + specular look.
 */
@Composable
fun LiquidBottomTabs(
    tabs: List<TabSpec>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pal = LocalPalette.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val n = tabs.size
    val pos = remember { Animatable(selected.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    var widthPx by remember { mutableIntStateOf(0) }
    val press by animateFloatAsState(if (dragging) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium), label = "press")
    val padPx = with(density) { 4.dp.toPx() }
    val cellPx = ((widthPx - 2 * padPx) / n).coerceAtLeast(1f)

    LaunchedEffect(selected) {
        if (!dragging) pos.animateTo(selected.toFloat(), spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow))
    }
    val shape = CircleShape
    val shown = pos.value.roundToInt().coerceIn(0, n - 1)

    CompositionLocalProvider(LocalBackdrop provides null) {
        GlassSurface(
            modifier
                .height(66.dp)
                .shadow(14.dp, shape, ambientColor = Color.Black.copy(0.25f), spotColor = Color.Black.copy(0.25f))
                .onSizeChanged { widthPx = it.width }
                .pointerInput(n, cellPx) {
                    detectTapGestures { o: Offset ->
                        val i = floor((o.x - padPx) / cellPx).toInt().coerceIn(0, n - 1)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(i)
                    }
                }
                .pointerInput(n, cellPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = {
                            dragging = false
                            val t = pos.value.roundToInt().coerceIn(0, n - 1)
                            onSelect(t)
                            scope.launch { pos.animateTo(t.toFloat(), spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) }
                        },
                        onDragCancel = {
                            dragging = false
                            scope.launch { pos.animateTo(selected.toFloat(), spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) }
                        },
                    ) { change, dx ->
                        change.consume()
                        val before = pos.value.roundToInt()
                        val next = (pos.value + dx / cellPx).coerceIn(0f, (n - 1).toFloat())
                        scope.launch { pos.snapTo(next) }
                        if (next.roundToInt() != before) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                },
            shape = shape,
            strength = 2.4f,
        ) {
            // sliding glass thumb
            val cellDp = with(density) { cellPx.toDp() }
            Box(
                Modifier
                    .padding(4.dp)
                    .offset { IntOffset((pos.value * cellPx).roundToInt(), 0) }
                    .width(cellDp)
                    .fillMaxHeight()
                    .graphicsLayer { val s = 1f + 0.07f * press; scaleX = s; scaleY = s }
                    .clip(shape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                (if (pal.dark) Color.White else Color.Black).copy(alpha = 0.16f + 0.08f * press),
                                (if (pal.dark) Color.White else Color.Black).copy(alpha = 0.08f + 0.06f * press),
                            ),
                        ),
                    )
                    .border(0.9.dp, Brush.linearGradient(listOf(Color.White.copy(0.7f), Color.White.copy(0.08f), Color.White.copy(0.4f))), shape),
            )
            Row(Modifier.fillMaxSize().padding(4.dp)) {
                tabs.forEachIndexed { i, t ->
                    val on = i == shown
                    val c = if (on) Ios.Blue else pal.label
                    Column(
                        Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = t.label + if (on) ", selected" else "" },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(t.icon, null, tint = c, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.height(2.dp))
                        Text(t.label, color = c, fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                    }
                }
            }
        }
    }
}

/**
 * A glass pill button: grows slightly while pressed and stretches/shifts a little toward the finger
 * while it is dragged, then springs back. Behaviour modelled on the Kyant0 catalog `LiquidButton`
 * (its `layerBlock` scale and tanh-limited offset), drawn with this project's [GlassSurface].
 */
@Composable
fun LiquidButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
    label: String? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val off = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var pressed by remember { mutableStateOf(false) }
    val press by animateFloatAsState(if (pressed) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium), label = "btnPress")
    CompositionLocalProvider(LocalBackdrop provides null) {
        GlassSurface(
            modifier
                .graphicsLayer {
                    val maxOffset = size.minDimension
                    val o = off.value
                    translationX = maxOffset * kotlin.math.tanh(0.05f * o.x / maxOffset)
                    translationY = maxOffset * kotlin.math.tanh(0.05f * o.y / maxOffset)
                    val s = 1f + press * (4.dp.toPx() / size.height)
                    scaleX = s; scaleY = s
                }
                .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        pressed = true
                        var total = Offset.Zero
                        do {
                            val ev = awaitPointerEvent()
                            val c = ev.changes.firstOrNull() ?: break
                            total += c.positionChange()
                            scope.launch { off.snapTo(total) }
                        } while (ev.changes.any { it.pressed })
                        pressed = false
                        scope.launch { off.animateTo(Offset.Zero, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)) }
                    }
                }
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick),
            shape = CircleShape,
            strength = 2.4f,
        ) {
            if (tint != Color.Unspecified) Box(Modifier.matchParentSize().background(tint.copy(alpha = 0.28f)))
            Row(
                Modifier.height(40.dp).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}
