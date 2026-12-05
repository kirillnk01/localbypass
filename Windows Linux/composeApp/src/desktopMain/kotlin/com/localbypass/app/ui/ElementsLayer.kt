package com.localbypass.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState
import com.localbypass.app.state.Element
import com.localbypass.app.ui.lite.liteButtonShape
import kotlin.math.abs
import kotlin.math.roundToInt

/** Все элементы главного экрана: фото, гифки и текст. В режиме расстановки каждый можно перетаскивать. */
@Composable
fun ElementsLayer(forceEditing: Boolean? = null) {
    val list by AppState.elements.collectAsState()
    val layoutEditing by AppState.layoutEdit.collectAsState()
    val editing = forceEditing ?: layoutEditing
    val customOn by AppState.customOn.collectAsState()
    // В персонализации элементы нужны всегда, даже если сам слой на главном выключен.
    if (!customOn && forceEditing != true) return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        list.forEach { el -> ElementView(el, maxWidth, maxHeight, editing) }
    }
}

/**
 * Один элемент главного экрана. В режиме персонализации: нажатие выбирает, тянуть — двигать,
 * щипок — менять размер, долгое нажатие — удалить. Гифки проигрываются.
 */
@Composable
fun ElementView(el: Element, maxW: Dp, maxH: Dp, editing: Boolean) {
    val density = LocalDensity.current
    val w = maxW.value
    val h = maxH.value
    val selected by AppState.selectedElement.collectAsState()
    val isSel = editing && selected == el.id
    val shape = if (el.kind == "photo") ExpressiveShapes.byId(el.shape) else RoundedCornerShape(0.dp)

    // Старые сохранённые элементы могли оказаться за краем экрана: держим их в видимой области.
    val x = el.x.coerceIn(0f, 0.9f)
    val y = el.y.coerceIn(0f, 0.9f)
    var mod = Modifier.offset(x = maxW * x, y = maxH * y)
    if (editing) {
        mod = mod.pointerInput(el.id) {
            detectTapGestures(
                onTap = {
                    AppState.selectElement(if (AppState.selectedElement.value == el.id) null else el.id)
                },
                onLongPress = {
                    if (AppState.selectedElement.value == el.id) AppState.removeElement(el.id)
                    else AppState.selectElement(el.id)
                },
            )
        }
        if (isSel) {
            mod = mod.pointerInput(el.id, w, h) {
                detectTransformGestures { _, pan, zoom, _ ->
                    AppState.moveElement(el.id, pan.x / density.density / w, pan.y / density.density / h)
                    if (abs(zoom - 1f) > 0.02f) {
                        AppState.elements.value.find { it.id == el.id }?.let { cur ->
                            if (cur.kind == "photo") {
                                AppState.changeElement(el.id) {
                                    it.copy(sizeDp = (cur.sizeDp * zoom).roundToInt().coerceIn(40, 480))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    when (el.kind) {
        "photo" -> {
            var mediaMod = mod.size(el.sizeDp.dp).clip(shape)
            if (isSel) {
                // Двойная обводка: цвет темы + тень, видно на любых обоях
                mediaMod = mediaMod
                    .border(3.dp, MaterialTheme.colorScheme.primary, shape)
                    .background(Color.White.copy(alpha = 0.10f), shape)
            }
            Box(mediaMod) {
                MediaImage(
                    path = el.path.takeIf { it.isNotEmpty() },
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    alpha = el.alpha,
                )
                if (editing && Photos.isAnimated(el.path)) {
                    MediaBadge(
                        text = "GIF",
                        icon = Icons.Rounded.Shuffle,
                    )
                }
            }
        }
        else -> {
            // Надпись не должна уезжать за правый край экрана.
            val textWidth = (maxW - maxW * x).coerceAtLeast(80.dp)
            Text(
                el.text,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = if (isSel) {
                    mod
                        .widthIn(max = textWidth)
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                        .padding(4.dp)
                } else mod.widthIn(max = textWidth),
            )
        }
    }
}

/** Панель выбранного элемента: размер, прозрачность, форма, копия и удаление. */
@Composable
fun ElementSelectionBar(modifier: Modifier = Modifier) {
    val selected by AppState.selectedElement.collectAsState()
    val list by AppState.elements.collectAsState()
    val el = remember(selected, list) { list.firstOrNull { it.id == selected } } ?: return

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        tonalElevation = 3.dp,
        shadowElevation = 8.dp,
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(
                if (el.kind == "photo") {
                    if (Photos.isAnimated(el.path)) tr(".gif анимация", ".gif animation") else tr("Фото", "Photo")
                } else tr("Текст", "Text"),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, bottom = 2.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (el.kind == "photo") {
                    IconButton(onClick = {
                        AppState.changeElement(el.id) { it.copy(sizeDp = (it.sizeDp - 20).coerceAtLeast(40)) }
                    }) { Icon(Icons.Rounded.Remove, contentDescription = tr("Меньше", "Smaller")) }
                    Text(
                        "${el.sizeDp}",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.width(34.dp),
                    )
                    IconButton(onClick = {
                        AppState.changeElement(el.id) { it.copy(sizeDp = (it.sizeDp + 20).coerceAtMost(480)) }
                    }) { Icon(Icons.Rounded.Add, contentDescription = tr("Больше", "Bigger")) }
                    IconButton(onClick = {
                        AppState.changeElement(el.id) {
                            it.copy(alpha = if (it.alpha > 0.7f) 0.6f else if (it.alpha > 0.4f) 0.3f else 1f)
                        }
                    }) { Icon(Icons.Rounded.Opacity, contentDescription = tr("Прозрачность", "Opacity")) }
                    IconButton(onClick = {
                        val ids = ExpressiveShapes.options.map { it.first }
                        val next = ids[(ids.indexOf(el.shape) + 1).mod(ids.size)]
                        AppState.changeElement(el.id) { it.copy(shape = next) }
                    }) { Icon(Icons.Rounded.Shuffle, contentDescription = tr("Форма", "Shape")) }
                }
                IconButton(onClick = {
                    AppState.addElement(
                        el.copy(
                            id = System.currentTimeMillis().toString(),
                            x = (el.x + 0.06f).coerceAtMost(0.9f),
                            y = (el.y + 0.06f).coerceAtMost(0.9f),
                        )
                    )
                }) { Icon(Icons.Rounded.ContentCopy, contentDescription = tr("Копия", "Copy")) }
                IconButton(onClick = { AppState.removeElement(el.id) }) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = tr("Удалить", "Delete"),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

/** Строки расстановки в персонализации: режим, список элементов и сброс. */
@Composable
fun LayoutRows() {
    val list by AppState.elements.collectAsState()
    val selected by AppState.selectedElement.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(tr("Элементы на экране", "Elements on screen"), style = MaterialTheme.typography.titleSmall)
        Text(
            tr(
                "Нажмите элемент, чтобы выбрать. Тяните его, сжимайте щипком. Долгое нажатие удаляет.",
                "Tap an element to select it. Drag it, pinch to resize. Long-press to delete."
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (list.isEmpty()) {
            Text(
                tr("Пока пусто. Нажмите «Добавить» вверху.", "Empty for now. Tap “Add” at the top."),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        list.forEach { el ->
            val gif = el.kind == "photo" && Photos.isAnimated(el.path)
            val isSel = selected == el.id
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (isSel) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        else Color.Transparent
                    )
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (el.kind == "photo") {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        MediaImage(
                            path = el.path,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            el.kind != "photo" -> tr("Текст: ${el.text}", "Text: ${el.text}")
                            gif -> tr("Гифка, ${el.sizeDp} dp", "GIF, ${el.sizeDp} dp")
                            else -> tr("Фото, ${el.sizeDp} dp", "Photo, ${el.sizeDp} dp")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = {
                    AppState.selectElement(if (isSel) null else el.id)
                }) {
                    Text(
                        if (isSel) tr("Выбрано", "Selected") else tr("Выбрать", "Select"),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                IconButton(onClick = { AppState.removeElement(el.id) }) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = tr("Удалить", "Delete"),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
        OutlinedButton(
            shape = liteButtonShape(),
            onClick = {
                AppState.selectElement(null)
                AppState.resetLayout()
            },
        ) { Text(text = tr("Сбросить расстановку", "Reset layout"), maxLines = 1, softWrap = false) }
    }
}
