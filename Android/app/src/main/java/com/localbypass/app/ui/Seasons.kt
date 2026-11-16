package com.localbypass.app.ui

import android.os.BatteryManager
import android.content.Context

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.localbypass.app.state.AppState
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.sin

enum class Season { DEFAULT, AUTUMN, WINTER }

/** Сезон: при «auto» — по календарю (сентябрь–ноябрь осень, декабрь–февраль зима), иначе как выбрано. */
fun currentSeason(mode: String, month: Int): Season = when (mode) {
    "autumn" -> Season.AUTUMN
    "winter" -> Season.WINTER
    "default" -> Season.DEFAULT
    else -> when (month) {
        12, 1, 2 -> Season.WINTER
        9, 10, 11 -> Season.AUTUMN
        else -> Season.DEFAULT
    }
}

/** Дождь или снег поверх фона. Для обычной темы ничего не рисует. */
@Composable
fun SeasonOverlay() {
    val mode by AppState.seasonMode.collectAsState()
    val reduce by AppState.reduceMotion.collectAsState()
    val month = Calendar.getInstance().get(Calendar.MONTH) + 1
    val season = currentSeason(mode, month)
    val effects by AppState.effects.collectAsState()
    val customOn by AppState.customOn.collectAsState()
    val batterySaver by AppState.batterySaver.collectAsState()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val batteryManager = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val level = batteryManager?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
    val lowBattery = batterySaver && level < 20
    if (season == Season.DEFAULT || effects == "off" || lowBattery || !customOn) return
    val factor = when (effects) { "low" -> 0.5f; "high" -> 1.6f; else -> 1f }
    val time by produceState(initialValue = 0f, key1 = reduce) {
        if (!reduce) {
            while (true) {
                withFrameNanos { value = it / 1_000_000_000f }
            }
        }
    }
    Canvas(modifier = Modifier.fillMaxSize()) {
        if (season == Season.AUTUMN) drawRain(time, factor) else drawSnow(time, reduce, factor)
    }
}

/** Дождь: три слоя по глубине. Ближние капли длиннее, быстрее и ярче. */
private fun DrawScope.drawRain(t: Float, factor: Float) {
    val w = size.width
    val h = size.height
    for (layer in 0 until 3) {
        val speed = 520f + layer * 280f
        val len = 12f + layer * 7f
        val alpha = 0.16f + layer * 0.10f
        val stroke = 0.7f + layer * 0.5f
        val count = ((40 + layer * 30) * factor).toInt()
        for (i in 0 until count) {
            val x = (i * 97.3f + layer * 31f + t * (8f + layer * 6f)).mod(w)
            val y = ((i * 211.7f * (layer + 1)) % h + t * speed) % h
            drawLine(
                color = Color(0xFFD6ECFF).copy(alpha = alpha),
                start = Offset(x, y),
                end = Offset(x - len * 0.32f, y + len),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** Снег: три слоя хлопьев. Дальние медленные и мелкие, ближние крупнее и быстрее, с покачиванием. */
private fun DrawScope.drawSnow(t: Float, reduce: Boolean, factor: Float) {
    val w = size.width
    val h = size.height
    for (layer in 0 until 3) {
        val speed = 26f + layer * 24f
        val radius = 1.3f + layer * 1.2f
        val alpha = 0.45f + layer * 0.18f
        val count = ((36 + layer * 22) * factor).toInt()
        for (i in 0 until count) {
            val sway = if (reduce) 0f else sin(t * 0.8f + i * 1.7f) * (10f + layer * 6f)
            val x = (i * 53.1f + layer * 17f + sway).mod(w)
            val y = (i * 29.3f + layer * 11f + t * speed) % (h * 0.82f)
            drawCircle(color = Color.White.copy(alpha = alpha), radius = radius, center = Offset(x, y))
        }
    }
    // Сугробы нарастают в первые 30 секунд после запуска (при выключенных анимациях — сразу полные)
    val growth = if (reduce) 1f else (t / 30f).coerceIn(0f, 1f)
    drawSnowdrifts(w, h, growth, t, reduce)
}

/** Два слоя сугробов с волнистой кромкой. Высота зависит от growth. */
private fun DrawScope.drawSnowdrifts(w: Float, h: Float, growth: Float, t: Float, reduce: Boolean) {
    val k = PI.toFloat()
    fun crest(x: Float, base: Float, amp: Float, phase: Float): Float {
        val a = 0.6f * sin(x / w * 2 * k + phase)
        val b = 0.4f * sin(x / w * 5 * k + phase * 2f)
        return base - amp * (a + b)
    }
    fun mound(base: Float, amp: Float, phase: Float, brush: Brush) {
        val path = Path().apply {
            moveTo(0f, h)
            lineTo(0f, crest(0f, base, amp, phase))
            var x = 0f
            while (x <= w) {
                lineTo(x, crest(x, base, amp, phase))
                x += 6f
            }
            lineTo(w, h)
            close()
        }
        drawPath(path = path, brush = brush)
    }
    val back = h - 30f - 80f * growth
    val front = h - 6f - 40f * growth
    mound(back, 26f * growth + 4f, 0.9f, Brush.verticalGradient(listOf(Color(0xFFE6F1FB), Color(0xFFAFCBE6)), back - 30f, h))
    mound(front, 18f * growth + 3f, 0.2f, Brush.verticalGradient(listOf(Color.White, Color(0xFFD5E6F5)), front - 20f, h))
    // Искорки на гребне: мягко мерцают
    for (i in 0 until 10) {
        val x = w * (0.08f + i * 0.09f)
        val y = crest(x, front, 18f * growth + 3f, 0.2f) - 4f
        val pulse = if (reduce) 0.7f else 0.5f + 0.5f * sin(t * 3f + i)
        drawCircle(color = Color.White.copy(alpha = pulse * growth), radius = 2.2f, center = Offset(x, y))
    }
}

/** Строки выбора сезона. */
@Composable
fun SeasonRows() {
    val mode by AppState.seasonMode.collectAsState()
    Column(Modifier) {
        Text(tr("Тема по сезону", "Season theme"), style = MaterialTheme.typography.titleSmall)
        ChoiceRow(
            listOf("auto" to tr("Авто", "Auto"), "autumn" to tr("Осень", "Autumn"), "winter" to tr("Зима", "Winter"), "default" to tr("Обычная", "Regular")),
            mode,
        ) { AppState.setSeasonMode(it) }
        val saver by AppState.batterySaver.collectAsState()
        androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(tr("Экономия батареи", "Battery saver"), modifier = Modifier.weight(1f))
            androidx.compose.material3.Switch(checked = saver, onCheckedChange = { AppState.setBatterySaver(it) })
        }
    }
}
