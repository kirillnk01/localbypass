package com.localbypass.app.ui

import com.localbypass.app.ui.lite.liteShapeOr
import com.localbypass.app.ui.lite.liteButtonShape
import com.localbypass.app.BuildConfig

import com.localbypass.app.state.trNow
import android.net.TrafficStats
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState
import com.localbypass.app.state.Status
import com.localbypass.app.ui.theme.LocalCompact
import com.localbypass.app.ui.theme.LocalCorner
import com.localbypass.app.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay

/** Фон экрана: две крупные фигуры выбранной формы поверх цвета темы. */
@Composable
fun Backdrop(content: @Composable BoxScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    val shapeId by AppState.bgShape.collectAsState()
    val level by AppState.bgOpacity.collectAsState()
    val alpha = when (level) {
        0 -> 0.16f
        2 -> 0.6f
        else -> 0.34f
    }
    val reduce = LocalReduceMotion.current
    val animate by AppState.bgAnimate.collectAsState()
    // Угол считается от общего времени, поэтому при смене экрана вращение не начинается заново
    val spin by produceState(initialValue = 0f, key1 = animate && !reduce) {
        if (animate && !reduce) {
            while (true) {
                value = ((System.currentTimeMillis() - BgClock.start) % 60_000L) / 60_000f * 360f
                delay(16)
            }
        }
    }
    val spinDeg = spin
    Box(modifier = Modifier.fillMaxSize().background(c.background)) {
        // Обои (фото из галереи) под фигурами
        val wall by AppState.wallpaperPath.collectAsState()
        val customOnNow by AppState.customOn.collectAsState()
        rememberImage(wall.takeIf { it.isNotEmpty() && customOnNow })?.let { img ->
            androidx.compose.foundation.Image(
                bitmap = img,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                alpha = 0.35f,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (shapeId != "none" && !BuildConfig.LITE) {
            DecorShapes(shapeId, c, alpha, spinDeg)
        }
        if (!BuildConfig.LITE) ElementsLayer()
        SeasonOverlay()
        // Содержимое экрана ограничивается по ширине на планшетах и в горизонтали; фон остаётся на весь экран
        val form = LocalFormFactor.current
        val contentMaxWidth = when (form) {
            FormFactor.PHONE -> androidx.compose.ui.unit.Dp.Infinity
            FormFactor.TABLET -> 640.dp
            FormFactor.TV -> 760.dp
        }
        val sideGap = if (form == FormFactor.PHONE) 0.dp else 16.dp
        Box(Modifier.align(Alignment.TopCenter).widthIn(max = contentMaxWidth).fillMaxSize().padding(horizontal = sideGap)) {
            content()
        }
    }
}

/** Карточка с большим скруглением и мягкой заливкой. Радиус меняется в настройках. */
@Composable
fun SurfaceCard(content: @Composable ColumnScope.() -> Unit) {
    val corner = LocalCorner.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(corner),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (BuildConfig.LITE) 1f else 0.94f),
        shadowElevation = if (BuildConfig.LITE) 2.dp else 0.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

/** Большая кнопка питания выразительной формы. Серая — выключено, цветная — работает. */
@Composable
fun PowerButton(status: Status, accent: Color, onLongPress: (() -> Unit)? = null, onClick: () -> Unit) {
    val currentOnClick by rememberUpdatedState(onClick)
    val currentLongPress by rememberUpdatedState(onLongPress)
    val compact = LocalCompact.current
    val outer = if (compact) 184.dp else 240.dp
    val inner = if (compact) 132.dp else 172.dp
    val shapeId by AppState.powerShape.collectAsState()
    val reduce = LocalReduceMotion.current
    val active = status == Status.ON
    val busy = status == Status.STARTING || status == Status.STOPPING
    val glow by animateFloatAsState(if (active) 1f else 0f, tween(700), label = "glow")
    val transition = rememberInfiniteTransition(label = "power")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing)),
        label = "spin"
    )
    val breathe by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "breathe"
    )
    val spinning = !reduce && status == Status.STARTING
    val scale = if (!reduce && busy) breathe else 1f

    Box(
        modifier = Modifier
            .size(outer)
            .tvFocusable { currentOnClick() }
            .pointerInput(status) {
                detectTapGestures(
                    onTap = { if (status != Status.STOPPING) currentOnClick() },
                    onLongPress = { currentLongPress?.invoke() }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(outer)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.5f * glow), Color.Transparent)))
        )
        Box(
            modifier = Modifier
                .size(inner)
                .graphicsLayer {
                    rotationZ = if (spinning) spin else 0f
                    scaleX = scale
                    scaleY = scale
                }
                .clip(ExpressiveShapes.byId(shapeId))
                .background(if (active) accent else MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PowerSettingsNew,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
fun StatusText(status: Status, onText: String, offText: String) {
    val (text, color) = when (status) {
        Status.OFF -> offText to MaterialTheme.colorScheme.onSurfaceVariant
        Status.STARTING -> trNow("Подключаю…", "Connecting…") to MaterialTheme.colorScheme.tertiary
        Status.STOPPING -> trNow("Останавливаю…", "Stopping…") to MaterialTheme.colorScheme.onSurfaceVariant
        Status.ON -> onText to MaterialTheme.colorScheme.primary
        Status.ERROR -> trNow("Не удалось запустить", "Failed to start") to MaterialTheme.colorScheme.error
    }
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = color,
        textAlign = TextAlign.Center
    )
}

@Composable
fun ErrorCard(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LocalCorner.current),
        color = MaterialTheme.colorScheme.errorContainer
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(16.dp),
            color = MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

/** Заголовок экрана. Настройки открываются вкладкой внизу, поэтому кнопки в углу нет. */
@Composable
fun ScreenHeader(title: String, subtitle: String, onTitleTap: () -> Unit = {}) {
    // Lite (Android 5–8): шапка в цветной полосе, как в Material Design 1
    val lite = BuildConfig.LITE
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (lite) Modifier.background(MaterialTheme.colorScheme.primary).padding(horizontal = 16.dp, vertical = 14.dp) else Modifier)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = if (lite) MaterialTheme.colorScheme.onPrimary else Color.Unspecified,
            modifier = Modifier.clickable { onTitleTap() },
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = if (lite) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Обратный отсчёт до автоотключения. */
@Composable
fun CountdownText(until: Long) {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(until) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val left = ((until - now) / 1000).coerceAtLeast(0L)
    Text(
        "Выключится через ${"%02d:%02d".format(left / 60, left % 60)}",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.tertiary
    )
}

@Composable
fun InfoCard(icon: ImageVector, title: String, text: String) {
    SurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = if (BuildConfig.LITE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 10.dp)
    )
}

@Composable
fun HelpItem(title: String, text: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Строка с переключателем. */
@Composable
fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Ряд выбора в виде таблеток с прокруткой. */
@Composable
fun <T> ChoiceRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                label = { Text(label) },
                shape = liteShapeOr(RoundedCornerShape(50))
            )
        }
    }
}

/** Время работы сеанса, обновляется раз в секунду. */
@Composable
fun UptimeText(since: Long) {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(since) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val total = ((now - since) / 1000).coerceAtLeast(0L)
    Text(
        "В работе ${"%02d:%02d:%02d".format(total / 3600, (total % 3600) / 60, total % 60)}",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary
    )
}

/** Скорость приёма и отдачи приложения. Счётчики считаются по UID. */
@Composable
fun TrafficMeter() {
    var text by remember { mutableStateOf(trNow("Считаю трафик…", "Counting traffic…")) }
    LaunchedEffect(Unit) {
        val uid = android.os.Process.myUid()
        var lastRx = TrafficStats.getUidRxBytes(uid)
        var lastTx = TrafficStats.getUidTxBytes(uid)
        var lastTime = System.currentTimeMillis()
        if (lastRx < 0 || lastTx < 0) {
            text = trNow("Счётчики трафика недоступны на этом устройстве", "Traffic counters are not available on this device")
            return@LaunchedEffect
        }
        while (true) {
            delay(1000)
            val rx = TrafficStats.getUidRxBytes(uid)
            val tx = TrafficStats.getUidTxBytes(uid)
            val now = System.currentTimeMillis()
            val dt = ((now - lastTime) / 1000).coerceAtLeast(1L)
            text = "↓ ${formatRate((rx - lastRx) / dt)}/s    ↑ ${formatRate((tx - lastTx) / dt)}/s"
            lastRx = rx
            lastTx = tx
            lastTime = now
        }
    }
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

fun formatRate(bytesPerSecond: Long): String = when {
    bytesPerSecond < 1024 -> "$bytesPerSecond B"
    bytesPerSecond < 1024 * 1024 -> "%.1f КБ".format(bytesPerSecond / 1024.0)
    else -> "%.2f МБ".format(bytesPerSecond / 1024.0 / 1024.0)
}

/** Карточка с ссылкой на Telegram-канал. */
@Composable
fun ChannelCard(onOpen: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LocalCorner.current),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                tr("Telegram-канал LocalBypass", "LocalBypass Telegram channel"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                tr("Новые версии, объявления и помощь с настройкой.", "New versions, announcements and setup help."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Button(onClick = onOpen, modifier = Modifier.fillMaxWidth(), shape = liteButtonShape()) {
                Text(tr("Открыть канал", "Open channel"))
            }
        }
    }
}

/** Кнопка перезапуска в стиле приложения: таблетка с акцентным фоном и иконкой. */
@Composable
fun RestartPill(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(tr("Перезапустить", "Restart"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

/** Общие часы для вращения фигур на фоне. */
object BgClock {
    val start: Long = System.currentTimeMillis()
}

/** Декоративные фигуры: на телефоне — как раньше, на планшете и ТВ — привязаны к колонке содержимого. */
@Composable
private fun BoxScope.DecorShapes(shapeId: String, colors: androidx.compose.material3.ColorScheme, alpha: Float, spinDeg: Float) {
    val form = LocalFormFactor.current
    val contentMaxWidth = when (form) {
        FormFactor.PHONE -> androidx.compose.ui.unit.Dp.Infinity
        FormFactor.TABLET -> 640.dp
        FormFactor.TV -> 760.dp
    }
    val shape = ExpressiveShapes.byId(shapeId)
    BoxWithConstraints(Modifier.align(Alignment.TopCenter).widthIn(max = contentMaxWidth).fillMaxSize()) {
        val w = maxWidth
        val phone = form == FormFactor.PHONE
        val big = if (phone) 300.dp else (w * 0.55f).coerceIn(200.dp, 340.dp)
        val small = if (phone) 260.dp else (w * 0.45f).coerceIn(160.dp, 300.dp)
        // Фигуры уходят за края в углы и не попадают под заголовок и карточки
        val topX = w - big * 0.45f
        val topY = -big * 0.5f
        val botX = -small * 0.5f
        val botY = small * 0.4f
        Box(
            Modifier
                .size(big)
                .offset(x = topX, y = topY)
                .graphicsLayer { rotationZ = 18f + spinDeg }
                .clip(shape)
                .background(colors.tertiary.copy(alpha = alpha))
        )
        Box(
            Modifier
                .size(small)
                .align(Alignment.BottomStart)
                .offset(x = botX, y = botY)
                .graphicsLayer { rotationZ = -12f - spinDeg }
                .clip(shape)
                .background(colors.primaryContainer.copy(alpha = alpha))
        )
    }
}
