package com.localbypass.app.ui

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.localbypass.app.BuildConfig
import com.localbypass.app.state.AppState
import com.localbypass.app.state.Element
import com.localbypass.app.state.Status
import com.localbypass.app.state.trNow
import com.localbypass.app.ui.lite.liteButtonShape

/** Строка в настройках: открывает полноэкранную персонализацию. */
@Composable
fun CustomizeEntry(onOpen: () -> Unit) {
    SettingsItem(
        title = tr("Персонализация", "Personalization"),
        subtitle = tr("Палитра, обои, фото, .gif-анимации и текст.", "Palette, wallpaper, photos, .gif animations and text."),
        icon = Icons.Rounded.Palette,
        onClick = onOpen,
    )
}

/**
 * Персонализация — это точная копия главного экрана Aether (только нерабочая):
 * элементы лежат прямо на нём, а добавить новый можно через меню на трёх точках.
 */
@Composable
fun CustomizeScreen(onDone: () -> Unit) {
    var showSettings by remember { mutableStateOf(false) }

    // При входе начинаем с чистого листа и выключаем режим расстановки на главном.
    LaunchedEffect(Unit) {
        AppState.selectElement(null)
        AppState.setLayoutEdit(false)
    }

    Box(Modifier.fillMaxSize()) {
        // Точная копия экрана Aether: всё на месте, но кнопки ничего не делают.
        AetherScreen(
            status = Status.OFF,
            error = null,
            since = 0L,
            excludedCount = 0,
            onToggle = {},
            onOpenSettings = {},
            onOpenApps = {},
            interactive = false,
        )
        // Элементы поверх копии: выбираются, двигаются щипком и удаляются долгим нажатием.
        ElementsLayer(forceEditing = true)
        ElementSelectionBar(Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))

        // Плавающие «Отмена» и три точки, чтобы не закрывать заголовок Aether.
        CustomizeTopBar(
            onDone = onDone,
            onOpenSettings = { showSettings = true },
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp),
        )
    }

    if (showSettings) CustomizeSettingsSheet { showSettings = false }
}

/** «Отмена» и меню из трёх точек: добавить фото, .gif-анимацию, текст или открыть настройки. */
@Composable
private fun CustomizeTopBar(
    onDone: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var askText by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    val pickPhoto = rememberPhotoPicker("image/*") { addPickedMedia(context, it) }
    // Для .gif берём image/*: не все галереи отдают гифки по MIME image/gif.
    val pickGif = rememberPhotoPicker("image/*") { uri -> addPickedGif(context, uri) }

    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        PillButton(
            text = tr("Отмена", "Cancel"),
            icon = Icons.Rounded.Close,
            container = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            content = MaterialTheme.colorScheme.onSurface,
            onClick = onDone,
        )
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            shadowElevation = 3.dp,
        ) {
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = trNow("Меню", "Menu"))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    Text(
                        tr("Добавить", "Add"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                    DropdownMenuItem(
                        text = { Text(tr("Фото", "Photo")) },
                        leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null) },
                        onClick = { menu = false; pickPhoto() },
                    )
                    DropdownMenuItem(
                        text = { Text(tr(".gif анимация", ".gif animation")) },
                        leadingIcon = { Icon(Icons.Rounded.GifBox, contentDescription = null) },
                        onClick = { menu = false; pickGif() },
                    )
                    DropdownMenuItem(
                        text = { Text(tr("Текст", "Text")) },
                        leadingIcon = { Icon(Icons.Rounded.TextFields, contentDescription = null) },
                        onClick = { menu = false; draft = ""; askText = true },
                    )
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    DropdownMenuItem(
                        text = { Text(tr("Настройки персонализации", "Personalization settings")) },
                        leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                        onClick = { menu = false; onOpenSettings() },
                    )
                    DropdownMenuItem(
                        text = { Text(tr("Готово", "Done")) },
                        leadingIcon = { Icon(Icons.Rounded.Check, contentDescription = null) },
                        onClick = { menu = false; onDone() },
                    )
                }
            }
        }
    }

    if (askText) {
        AlertDialog(
            onDismissRequest = { askText = false },
            title = { Text(tr("Текст на экране", "Text on screen")) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(60) },
                    singleLine = true,
                    label = { Text(tr("Надпись", "Caption")) },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (draft.isNotBlank()) addTextElement(draft.trim())
                    askText = false
                }) { Text(tr("Добавить", "Add"), maxLines = 1, softWrap = false) }
            },
            dismissButton = {
                TextButton(onClick = { askText = false }) {
                    Text(tr("Отмена", "Cancel"), maxLines = 1, softWrap = false)
                }
            },
        )
    }
}

/** Настройки персонализации в нижнем окне — чтобы копия экрана оставалась чистой. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomizeSettingsSheet(onDismiss: () -> Unit) {
    // skipPartiallyExpanded: лист сразу открывается целиком, иначе видна только «Палитра»,
    // а остальные настройки остаются за нижним краем.
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                tr("Персонализация", "Personalization"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Section { AppearanceSettings() }
            Section { SeasonRows() }
            Section { EffectRows() }
            Section { CustomizationRows() }
            if (!BuildConfig.LITE) Section { LayoutRows() }
            Section { ResetRow() }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Кнопка-таблетка с иконкой: «Отмена» и другие действия поверх экрана. */
@Composable
private fun PillButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(container)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = content, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
    }
}

/** Добавляет текстовый элемент в центр экрана. */
private fun addTextElement(text: String) {
    val el = Element(
        id = System.currentTimeMillis().toString(),
        kind = "text",
        x = 0.2f,
        y = 0.4f,
        sizeDp = 0,
        text = text,
    )
    AppState.addElement(el)
    AppState.selectElement(el.id)
}

/** Копирует выбранное фото в файлы приложения и добавляет элемент на экран. */
private fun addPickedMedia(context: Context, uri: Uri) {
    val id = System.currentTimeMillis().toString()
    val path = Photos.copyFrom(context, uri, "elem_$id") ?: return
    val animated = Photos.isAnimated(path)
    AppState.addElement(
        Element(
            id = id,
            kind = "photo",
            x = 0.26f,
            y = 0.28f,
            sizeDp = if (animated) 170 else 150,
            shape = "cookie",
            path = path,
        )
    )
    AppState.selectElement(id)
}

/**
 * Добавляет именно .gif-анимацию. Если выбран обычный кадр, сообщаем об этом
 * и не оставляем копию в памяти.
 */
private fun addPickedGif(context: Context, uri: Uri) {
    val id = System.currentTimeMillis().toString()
    val path = Photos.copyFrom(context, uri, "elem_$id") ?: return
    if (!Photos.isAnimated(path)) {
        Photos.delete(path)
        Toast.makeText(
            context,
            trNow("Это не .gif — выберите анимированный файл", "This is not a .gif — pick an animated file"),
            Toast.LENGTH_SHORT,
        ).show()
        return
    }
    AppState.addElement(
        Element(
            id = id,
            kind = "photo",
            x = 0.26f,
            y = 0.28f,
            sizeDp = 170,
            shape = "cookie",
            path = path,
        )
    )
    AppState.selectElement(id)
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
        OutlinedButton(shape = liteButtonShape(), onClick = { AppState.resetVisuals() }) {
            Text(text = tr("Сбросить персонализацию", "Reset personalization"), maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun Section(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (BuildConfig.LITE) 0.dp else 22.dp),
        color = if (BuildConfig.LITE) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
        shadowElevation = if (BuildConfig.LITE) 2.dp else 0.dp,
    ) {
        Column(Modifier.padding(14.dp)) { content() }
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
