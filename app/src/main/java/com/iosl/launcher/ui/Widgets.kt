package com.iosl.launcher.ui

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iosl.launcher.model.WidgetSpec
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.TextStyle as DateTextStyle
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

val WidgetKinds = listOf("clock" to "Clock", "calendar" to "Calendar", "battery" to "Battery", "notes" to "Notes")

@Composable
fun rememberNow(periodMs: Long = 1000L): State<LocalDateTime> {
    val s = remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(periodMs) { while (true) { s.value = LocalDateTime.now(); delay(periodMs) } }
    return s
}

data class BatteryInfo(val percent: Int, val charging: Boolean)

@Composable
fun rememberBattery(): State<BatteryInfo> {
    val ctx = LocalContext.current
    val st = remember { mutableStateOf(BatteryInfo(100, false)) }
    DisposableEffect(ctx) {
        fun read(i: Intent?) {
            if (i == null) return
            val lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1); val sc = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            if (lvl >= 0) st.value = BatteryInfo(lvl * 100 / sc, status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL)
        }
        val r = object : android.content.BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) = read(i) }
        read(ctx.registerReceiver(r, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
        onDispose { try { ctx.unregisterReceiver(r) } catch (_: Exception) {} }
    }
    return st
}

/** Frosted-glass widget container. */
@Composable
fun WidgetFrame(modifier: Modifier, content: @Composable BoxScope.() -> Unit) {
    GlassSurface(modifier, RoundedCornerShape(26.dp), strength = 1.5f) { Box(Modifier.fillMaxSize().padding(14.dp), content = content) }
}

@Composable
fun WidgetView(spec: WidgetSpec, note: String, onNote: (String) -> Unit, modifier: Modifier) {
    WidgetFrame(modifier) {
        when (spec.kind) {
            "clock" -> ClockWidget(spec.size)
            "calendar" -> CalendarWidget(spec.size)
            "battery" -> BatteryWidget(spec.size)
            "notes" -> NotesWidget(note, onNote)
        }
    }
}

@Composable
private fun BoxScope.ClockWidget(size: Int) {
    val now by rememberNow()
    if (size == 0) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center; val r = minOf(this.size.width, this.size.height) / 2f
            drawCircle(Color.White.copy(0.16f), r)
            for (i in 0 until 12) {
                val a = Math.toRadians(i * 30.0 - 90)
                drawLine(Color.White.copy(0.8f), c + Offset(cos(a).toFloat(), sin(a).toFloat()) * (r * 0.86f), c + Offset(cos(a).toFloat(), sin(a).toFloat()) * (r * 0.95f), 2f)
            }
            fun hand(frac: Double, len: Float, w: Float, col: Color) {
                val a = Math.toRadians(frac * 360 - 90)
                drawLine(col, c, c + Offset(cos(a).toFloat(), sin(a).toFloat()) * (r * len), w, StrokeCap.Round)
            }
            hand((now.hour % 12 + now.minute / 60.0) / 12.0, 0.5f, 7f, Color.White)
            hand((now.minute + now.second / 60.0) / 60.0, 0.78f, 5f, Color.White)
            hand(now.second / 60.0, 0.85f, 2.5f, Ios.Orange)
            drawCircle(Ios.Orange, 6f, c)
        }
    } else {
        Column(Modifier.align(Alignment.CenterStart)) {
            Text("%02d:%02d".format(now.hour, now.minute), color = Color.White, fontSize = if (size == 2) 64.sp else 46.sp, fontWeight = FontWeight.Bold)
            Text(now.dayOfWeek.getDisplayName(DateTextStyle.FULL, Locale.getDefault()) + ", " + now.month.getDisplayName(DateTextStyle.SHORT, Locale.getDefault()) + " " + now.dayOfMonth, color = Color.White.copy(0.8f), fontSize = 15.sp)
        }
    }
}

@Composable
private fun BoxScope.CalendarWidget(size: Int) {
    val now by rememberNow(30_000L)
    val d = now.toLocalDate()
    if (size == 0) {
        Column {
            Text(d.dayOfWeek.getDisplayName(DateTextStyle.SHORT, Locale.getDefault()).uppercase(), color = Ios.Red, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("${d.dayOfMonth}", color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.Light)
            Text(d.month.getDisplayName(DateTextStyle.FULL, Locale.getDefault()), color = Color.White.copy(0.8f), fontSize = 13.sp)
        }
    } else {
        Column {
            Text(d.month.getDisplayName(DateTextStyle.FULL, Locale.getDefault()).uppercase() + " " + d.year, color = Ios.Red, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            val first = d.withDayOfMonth(1); val lead = (first.dayOfWeek.value % 7)
            val days = d.lengthOfMonth()
            val weeks = (lead + days + 6) / 7
            Row(Modifier.fillMaxWidth()) { listOf("S", "M", "T", "W", "T", "F", "S").forEach { Text(it, Modifier.weight(1f), color = Color.White.copy(0.6f), fontSize = 11.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center) } }
            for (w in 0 until weeks) Row(Modifier.fillMaxWidth().weight(1f, fill = false).padding(vertical = if (size == 2) 6.dp else 1.dp)) {
                for (c in 0 until 7) {
                    val n = w * 7 + c - lead + 1
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (n in 1..days) {
                            val today = n == d.dayOfMonth
                            Box(Modifier.size(22.dp).then(if (today) Modifier.background(Ios.Red, androidx.compose.foundation.shape.CircleShape) else Modifier), contentAlignment = Alignment.Center) {
                                Text("$n", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxScope.BatteryWidget(size: Int) {
    val b by rememberBattery()
    Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(if (size == 0) 64.dp else 76.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val st = Stroke(9f, cap = StrokeCap.Round)
                drawArc(Color.White.copy(0.2f), 0f, 360f, false, style = st)
                drawArc(if (b.charging) Ios.Green else if (b.percent <= 20) Ios.Red else Color.White, -90f, 360f * b.percent / 100f, false, style = st)
            }
            Text("${b.percent}%", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        if (size > 0) Column(Modifier.padding(start = 16.dp)) {
            Text("Battery", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(if (b.charging) "Charging" else "On battery", color = Color.White.copy(0.75f), fontSize = 14.sp)
        }
    }
}

@Composable
private fun BoxScope.NotesWidget(note: String, onNote: (String) -> Unit) {
    var text by remember(note) { mutableStateOf(note) }
    Column {
        Text("Notes", color = Ios.Yellow, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        BasicTextField(
            text, { text = it; onNote(it) }, Modifier.fillMaxSize().padding(top = 4.dp),
            textStyle = TextStyle(color = Color.White, fontSize = 15.sp), cursorBrush = SolidColor(Ios.Yellow),
        )
    }
}
