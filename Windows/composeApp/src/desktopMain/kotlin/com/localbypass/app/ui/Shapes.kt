package com.localbypass.app.ui

import com.localbypass.app.state.trNow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import com.localbypass.app.state.AppState

/**
 * Фигура в полярных координатах: радиус меняется по косинусу, получаются выступы.
 * petals — число выступов, amp — глубина (0 даёт круг).
 */
class WaveShape(private val petals: Int, private val amp: Double) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val rx = size.width / 2f
        val ry = size.height / 2f
        val path = Path()
        val steps = 240
        for (i in 0..steps) {
            val t = i.toDouble() / steps * 2 * PI
            val r = 1.0 - amp * (0.5 + 0.5 * cos(petals * t))
            val x = cx + (rx * r * cos(t)).toFloat()
            val y = cy + (ry * r * sin(t)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

/** Скруглённый квадрат: суперэллипс |x|^p + |y|^p = 1. */
class SuperEllipseShape(private val p: Double) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val rx = size.width / 2f
        val ry = size.height / 2f
        val path = Path()
        val steps = 240
        for (i in 0..steps) {
            val t = i.toDouble() / steps * 2 * PI
            val c = cos(t)
            val s = sin(t)
            val x = sign(c) * abs(c).pow(2.0 / p)
            val y = sign(s) * abs(s).pow(2.0 / p)
            val px = cx + (rx * x).toFloat()
            val py = cy + (ry * y).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        return Outline.Generic(path)
    }
}

/** Фигуры для кнопки питания. Выбор хранится в настройках (powerShape). */
object ExpressiveShapes {
    private val cookie = WaveShape(petals = 9, amp = 0.12)
    private val circle = WaveShape(petals = 1, amp = 0.0)
    private val squircle = SuperEllipseShape(p = 4.0)
    private val flower = WaveShape(petals = 6, amp = 0.22)

    fun byId(id: String): Shape = when (id) {
        "circle" -> circle
        "squircle" -> squircle
        "flower" -> flower
        else -> cookie
    }

    /** Фигуры фона. По умолчанию — печенье. «none» отключает фигуры. */
    val backgroundOptions = listOf(
        "cookie" to trNow("Печенье", "Cookie"),
        "flower" to trNow("Цветок", "Flower"),
        "squircle" to trNow("Квадрат", "Square"),
        "circle" to trNow("Круг", "Circle"),
        "none" to trNow("Нет", "No")
    )

    val options = listOf("cookie" to trNow("Печенье", "Cookie"), "circle" to trNow("Круг", "Circle"), "squircle" to trNow("Квадрат", "Square"), "flower" to trNow("Цветок", "Flower"))
}
