package com.localbypass.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/** Фон темы СССР: силуэт Кремля с башнями и звёздами. Рисуется векторно, без картинок. */
@Composable
fun KremlinBackground() {
    Canvas(modifier = Modifier.fillMaxSize()) { drawKremlin() }
}

private fun DrawScope.drawKremlin() {
    val w = size.width
    val h = size.height
    val wall = Color(0xFFA3120A)
    val gold = Color(0xFFFFD700)
    drawRect(Brush.verticalGradient(listOf(Color(0xFF7A0E0E), Color(0xFFD52B1E), Color(0xFF3A0505)), 0f, h))
    val wallTop = h * 0.70f
    drawRect(wall, Offset(0f, wallTop), Size(w, h - wallTop))
    // Крепостные зубцы по верху стены
    val toothW = w / 18f
    var x = 0f
    while (x < w) {
        drawRect(wall, Offset(x, wallTop - toothW), Size(toothW * 0.6f, toothW))
        x += toothW
    }
    // Башни: высокие, со шпилями и звёздами
    listOf(0.10f, 0.30f, 0.50f, 0.70f, 0.90f).forEachIndexed { i, fx ->
        val cx = w * fx
        val tw = w * (if (i == 2) 0.10f else 0.075f)
        val top = h * (if (i == 2) 0.22f else 0.34f)
        drawRect(wall, Offset(cx - tw / 2, top), Size(tw, h - top))
        val spireTop = top - h * 0.14f
        val spire = Path().apply {
            moveTo(cx - tw * 0.62f, top)
            lineTo(cx, spireTop)
            lineTo(cx + tw * 0.62f, top)
            close()
        }
        drawPath(spire, wall)
        drawCircle(gold, radius = tw * 0.22f, center = Offset(cx, spireTop - tw * 0.2f))
    }
}

/** Жест в конце настроек: потяните вниз на этом участке. Срабатывает после протяжки примерно на 280 пикселей. */
@Composable
fun UssrHandle(onGesture: () -> Unit) {
    var acc by remember { mutableStateOf(0f) }
    Box(
        Modifier
            .fillMaxWidth()
            .height(120.dp)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { acc = 0f },
                    onDragEnd = { if (acc > 280f) onGesture(); acc = 0f },
                    onDragCancel = { acc = 0f },
                ) { _, dragAmount -> acc += dragAmount }
            }
    )
}
