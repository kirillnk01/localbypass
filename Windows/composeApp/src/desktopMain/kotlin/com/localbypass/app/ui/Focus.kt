package com.localbypass.app.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp

/**
 * Для пульта ТВ и клавиатуры: элемент получает фокус и подсвечивается свечением.
 * Enter или центральная кнопка пульта вызывают onActivate.
 */
fun Modifier.tvFocusable(onActivate: () -> Unit): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val glow = MaterialTheme.colorScheme.primary
    this
        .onFocusChanged { focused = it.isFocused }
        .focusable()
        .onKeyEvent { e ->
            val activate = e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter
            if (activate && e.type == KeyEventType.KeyUp) {
                onActivate()
                true
            } else {
                false
            }
        }
        .drawBehind {
            if (focused) {
                val r = minOf(size.width, size.height) / 2f
                drawRoundRect(
                    color = glow.copy(alpha = 0.28f),
                    topLeft = Offset(-10.dp.toPx(), -10.dp.toPx()),
                    size = Size(size.width + 20.dp.toPx(), size.height + 20.dp.toPx()),
                    cornerRadius = CornerRadius(r + 10.dp.toPx()),
                    style = Stroke(width = 16.dp.toPx()),
                )
                drawRoundRect(
                    color = glow,
                    size = size,
                    cornerRadius = CornerRadius(r),
                    style = Stroke(width = 3.dp.toPx()),
                )
            }
        }
}
