package com.localbypass.app.ui

import com.localbypass.app.ui.lite.liteButtonShape
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState
import com.localbypass.app.state.Element

/** Все элементы главного экрана: фото и текст. В режиме расстановки каждый можно перетаскивать. */
@Composable
fun ElementsLayer() {
    val list by AppState.elements.collectAsState()
    val editing by AppState.layoutEdit.collectAsState()
    val customOn by AppState.customOn.collectAsState()
    if (!customOn) return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        list.forEach { el -> ElementView(el, maxWidth, maxHeight, editing) }
    }
}

@Composable
fun ElementView(el: Element, maxW: Dp, maxH: Dp, editing: Boolean) {
    val density = LocalDensity.current
    val w = maxW.value
    val h = maxH.value
    val selected by AppState.selectedElement.collectAsState()
    val isSel = selected == el.id
    var mod = Modifier.offset(x = maxW * el.x, y = maxH * el.y)
    mod = mod.pointerInput(el.id) {
        detectTapGestures(
            onTap = { AppState.selectElement(if (AppState.selectedElement.value == el.id) null else el.id) },
            onLongPress = { AppState.removeElement(el.id) },
        )
    }
    if (isSel) {
        mod = mod.pointerInput(el.id, w, h) {
            detectTransformGestures { _, pan, zoom, _ ->
                AppState.moveElement(el.id, pan.x / density.density / w, pan.y / density.density / h)
                if (kotlin.math.abs(zoom - 1f) > 0.02f) {
                    AppState.elements.value.find { it.id == el.id }?.let { cur ->
                        if (cur.kind == "photo") {
                            AppState.changeElement(el.id) { it.copy(sizeDp = Math.round(cur.sizeDp * zoom).coerceIn(40, 400)) }
                        }
                    }
                }
            }
        }
    }
    if (el.kind == "photo") {
        val img = rememberImage(el.path.takeIf { it.isNotEmpty() })
        if (img != null) {
            val shape = ExpressiveShapes.byId(el.shape)
            var shapeMod = mod.size(el.sizeDp.dp).clip(shape)
            if (isSel) shapeMod = shapeMod.border(2.dp, MaterialTheme.colorScheme.primary, shape)
            Image(
                bitmap = img,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = el.alpha,
                modifier = shapeMod,
            )
        }
    } else {
        Text(
            el.text,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
            modifier = mod,
        )
    }
}

/** Строки расстановки в персонализации: режим, добавление фото и текста, список элементов, сброс. */
@Composable
fun LayoutRows() {
    val list by AppState.elements.collectAsState()
    Column {
        Text(tr("Элементы на экране", "Elements on screen"), style = MaterialTheme.typography.titleSmall)
        Text(
            tr("Нажмите элемент, чтобы выбрать. Тяните его, сжимайте щипком. Долгое нажатие удаляет.", "Tap an element to select it. Drag it, pinch to resize. Long-press to delete."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (list.isEmpty()) {
            Text(tr("Пока пусто. Нажмите «Добавить» вверху.", "Empty for now. Tap “Add” at the top."), style = MaterialTheme.typography.bodySmall)
        }
        list.forEach { el ->
            Row {
                Text(
                    if (el.kind == "photo") tr("Фото, ${el.sizeDp} dp", "Photo, ${el.sizeDp} dp") else tr("Текст: ${el.text}", "Text: ${el.text}"),
                    modifier = Modifier,
                )
                TextButton(onClick = { AppState.changeElement(el.id) { it.copy(sizeDp = (it.sizeDp - 20).coerceAtLeast(40)) } }) { Text("−") }
                TextButton(onClick = { AppState.changeElement(el.id) { it.copy(sizeDp = (it.sizeDp + 20).coerceAtMost(400)) } }) { Text("+") }
                TextButton(onClick = {
                    AppState.addElement(
                        el.copy(
                            id = System.currentTimeMillis().toString(),
                            x = (el.x + 0.05f).coerceAtMost(0.9f),
                            y = (el.y + 0.05f).coerceAtMost(0.9f),
                        )
                    )
                }) { Text(text = tr("Копия", "Copy"), maxLines = 1, softWrap = false) }
                if (el.kind == "photo") {
                    TextButton(onClick = {
                        AppState.changeElement(el.id) {
                            it.copy(alpha = if (it.alpha > 0.7f) 0.6f else if (it.alpha > 0.4f) 0.3f else 1f)
                        }
                    }) { Text(text = tr("Прозрачность", "Opacity"), maxLines = 1, softWrap = false) }
                }
                TextButton(onClick = { AppState.removeElement(el.id) }) { Text(text = tr("Удалить", "Delete"), maxLines = 1, softWrap = false) }
            }
        }
        OutlinedButton(shape = liteButtonShape(), onClick = { AppState.resetLayout() }) { Text(text = tr("Сбросить расстановку", "Reset layout"), maxLines = 1, softWrap = false) }
    }
}
