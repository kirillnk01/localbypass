package com.localbypass.app.ui

import com.localbypass.app.ui.lite.liteButtonShape
import androidx.compose.ui.graphics.Color
import com.localbypass.app.BuildConfig
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.localbypass.app.state.AppState
import com.localbypass.app.state.Element
import com.localbypass.app.state.Status
import com.localbypass.app.ui.theme.Palettes

/** Строка в настройках: открывает экран персонализации. */
@Composable
fun CustomizeEntry() {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Text(tr("Персонализация", "Personalization"), style = MaterialTheme.typography.titleSmall)
        Text(
            tr("Темы, цвета, обои, фото и текст.", "Themes, colors, wallpaper, photos and text."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(shape = liteButtonShape(), 
        onClick = { open = true },
        modifier = Modifier.padding(top = 8.dp),
        colors = if (BuildConfig.LITE) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary, contentColor = Color.White) else ButtonDefaults.buttonColors()
    ) {
            Text(tr("Открыть персонализацию", "Open personalization"))
        }
    }
    if (open) CustomizeDialog { open = false }
}

/** Экран персонализации по схеме: заголовок и «+» сверху, предпросмотр в центре, настройки внизу. */
@Composable
fun CustomizeDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            var expanded by rememberSaveable { mutableStateOf(false) }
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        ScreenHeader(
                            title = tr("Персонализация", "Personalization"),
                            subtitle = tr("Настройте главный экран", "Set up the home screen"),
                        )
                    }
                    if (!BuildConfig.LITE) AddElementButton()
                }
                PreviewArea(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 20.dp))
                Text(
                    tr("Так будет выглядеть главный экран. Нажмите элемент, чтобы выбрать.", "This is how the home screen will look. Tap an element to select it."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                )
                SettingsSheet(
                    expanded = expanded,
                    onToggle = { expanded = !expanded },
                    onDone = onDismiss,
                )
            }
        }
    }
}

/** Предпросмотр: обои, сезонный слой, кнопка включения (визуал) и элементы, которые можно двигать. */
@Composable
fun PreviewArea(modifier: Modifier) {
    val wall by AppState.wallpaperPath.collectAsState()
    val list by AppState.elements.collectAsState()
    val img = rememberImage(wall.takeIf { it.isNotEmpty() })
    Box(
        modifier
            .clip(RoundedCornerShape(if (BuildConfig.LITE) 0.dp else 28.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        SeasonOverlay()
        Box(Modifier.align(Alignment.Center)) {
            PowerButton(
                status = Status.ON,
                accent = MaterialTheme.colorScheme.primary,
                onClick = { },
            )
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (!BuildConfig.LITE) list.forEach { el -> ElementView(el, maxWidth, maxHeight, true) }
        }
    }
}

/** Нижняя панель настроек: свёрнута по умолчанию, раскрывается кнопкой «Развернуть все настройки». */
@Composable
fun SettingsSheet(expanded: Boolean, onToggle: () -> Unit, onDone: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Настройки", "Settings"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = onToggle) {
                    Text(
                        text = if (expanded) tr("Свернуть все настройки", "Collapse all settings")
                        else tr("Развернуть все настройки", "Expand all settings"),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            if (expanded) {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Section { AppearanceSettings() }
                    Section { SeasonRows() }
                    Section { EffectRows() }
                    Section { CustomizationRows() }
                    if (!BuildConfig.LITE) Section { LayoutRows() }
                    Section { ResetRow() }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDone) { Text(tr("Готово", "Done")) }
            }
        }
    }
}

/** Кнопка «Добавить»: фото или текст на главный экран. */
@Composable
fun AddElementButton() {
    val context = LocalContext.current
    var choose by remember { mutableStateOf(false) }
    var askText by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    val addPhoto = rememberPhotoPicker { uri ->
        val id = System.currentTimeMillis().toString()
        Photos.copyFrom(context, uri, "elem_$id.jpg")?.let {
            AppState.addElement(Element(id, "photo", 0.3f, 0.3f, 150, "cookie", "", it))
        }
    }
    Box(
        Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .clickable { choose = true },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Add, contentDescription = tr("Добавить", "Add"), tint = MaterialTheme.colorScheme.onPrimary)
    }
    if (choose) {
        AlertDialog(
            onDismissRequest = { choose = false },
            title = { Text(tr("Что добавить?", "What to add?")) },
            text = {
                Column {
                    OutlinedButton(shape = liteButtonShape(), onClick = { choose = false; addPhoto() }, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("Фото", "Photo"))
                    }
                    OutlinedButton(shape = liteButtonShape(), 
                        onClick = { choose = false; draft = ""; askText = true },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    ) { Text(tr("Текст", "Text")) }
                }
            },
            confirmButton = { TextButton(onClick = { choose = false }) { Text(text = tr("Отмена", "Cancel"), maxLines = 1, softWrap = false) } },
        )
    }
    if (askText) {
        AlertDialog(
            onDismissRequest = { askText = false },
            title = { Text(tr("Текст на экране", "Text on screen")) },
            text = {
                OutlinedTextField(value = draft, onValueChange = { draft = it.take(60) }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    if (draft.isNotBlank()) {
                        AppState.addElement(Element(System.currentTimeMillis().toString(), "text", 0.2f, 0.4f, 0, "", draft.trim()))
                    }
                    askText = false
                }) { Text(text = tr("Добавить", "Add"), maxLines = 1, softWrap = false) }
            },
            dismissButton = { TextButton(onClick = { askText = false }) { Text(text = tr("Отмена", "Cancel"), maxLines = 1, softWrap = false) } },
        )
    }
}

/** Палитра цветов. Случайная палитра — кнопкой «Сюрприз». */
@Composable
fun PaletteRows() {
    val palette by AppState.palette.collectAsState()
    val found by AppState.foundEaster.collectAsState()
    val options = Palettes.all
        .filter { it.id != "midnight" || "tap" in found }
        .map { it.id to it.name }
    Column(Modifier.fillMaxWidth()) {
        Text(tr("Палитра", "Palette"), style = MaterialTheme.typography.titleSmall)
        ChoiceRow(options, palette) { AppState.setPalette(it) }
        OutlinedButton(shape = liteButtonShape(), onClick = {
            val pick = Palettes.all.filter { it.id != "midnight" }.random()
            AppState.setPalette(pick.id)
        }) { Text(text = tr("Сюрприз", "Surprise me"), maxLines = 1, softWrap = false) }
    }
}

/** Интенсивность дождя и снега. */
@Composable
fun EffectRows() {
    val effects by AppState.effects.collectAsState()
    Column(Modifier.fillMaxWidth()) {
        Text(tr("Дождь и снег", "Rain and snow"), style = MaterialTheme.typography.titleSmall)
        ChoiceRow(
            listOf("off" to tr("Выкл", "Off"), "low" to tr("Слабо", "Light"), "mid" to tr("Средне", "Medium"), "high" to tr("Сильно", "Heavy")),
            effects,
        ) { AppState.setEffects(it) }
    }
}

@Composable
private fun ResetRow() {
    Column(Modifier.fillMaxWidth()) {
        Text(tr("Сброс", "Reset"), style = MaterialTheme.typography.titleSmall)
        Text(
            tr("Вернёт палитру, тему, сезон, эффекты и обои. Элементы останутся.", "Restores palette, theme, season, effects and wallpaper. Elements stay."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(shape = liteButtonShape(), onClick = { AppState.resetVisuals() }) { Text(text = tr("Сбросить персонализацию", "Reset personalization"), maxLines = 1, softWrap = false) }
    }
}

@Composable
private fun Section(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
        shape = RoundedCornerShape(if (BuildConfig.LITE) 0.dp else 24.dp),
        color = if (BuildConfig.LITE) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
        shadowElevation = if (BuildConfig.LITE) 2.dp else 0.dp,
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

/** Плашка поверх главного экрана, пока включён режим расстановки. */
@Composable
fun EditBanner() {
    val editing by AppState.layoutEdit.collectAsState()
    if (!editing) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.primary)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            tr("Перетаскивайте элементы", "Drag the elements"),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimary,
        )
        TextButton(
            onClick = {
                AppState.setLayoutEdit(false)
                AppState.saveElements()
            },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimary),
        ) { Text(tr("Готово", "Done")) }
    }
}
