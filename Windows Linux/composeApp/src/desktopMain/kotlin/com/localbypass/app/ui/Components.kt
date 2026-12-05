package com.localbypass.app.ui

import com.localbypass.app.ui.lite.liteShapeOr
import com.localbypass.app.ui.lite.liteButtonShape
import com.localbypass.app.BuildConfig

import com.localbypass.app.state.trNow
import android.net.TrafficStats
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState
import com.localbypass.app.state.Status
import com.localbypass.app.ui.theme.LocalCompact
import com.localbypass.app.ui.theme.LocalCorner
import com.localbypass.app.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** true, если фон уже нарисован выше по дереву (MainActivity). */
private val LocalBackdropHost = compositionLocalOf { false }

/** Фон экрана: обои, фигуры темы, плавающие блики и звёзды. */
@Composable
fun Backdrop(
    showElements: Boolean = false,
    limitContentWidth: Boolean = true,
    topInset: Dp = 0.dp,
    topBar: (@Composable () -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    // Вложенный Backdrop (экраны внутри MainActivity) не рисует фон второй раз:
    // иначе фигуры, блики, дождь и обои дублируются со смещением и на границах
    // колонки контента появляются резкие швы.
    if (LocalBackdropHost.current) {
        BackdropContent(limitContentWidth, showElements, topInset, content)
        return
    }
    val c = MaterialTheme.colorScheme
    val shapeId by AppState.bgShape.collectAsState()
    val level by AppState.bgOpacity.collectAsState()
    val dim by AppState.bgDim.collectAsState()
    val alpha = when (level) {
        0 -> 0.16f
        2 -> 0.6f
        else -> 0.34f
    }
    val reduce = effectiveReduceMotion()
    val animate by AppState.bgAnimate.collectAsState()
    val windowFocused = LocalWindowInfo.current.isWindowFocused

    // The infinite transition exists only while motion is actually visible.
    // Its value is read inside graphicsLayer, so the backdrop is not
    // recomposed on every frame.
    val spinOn = animate && !reduce && windowFocused
    val spin: State<Float>? = if (spinOn) {
        val transition = rememberInfiniteTransition(label = "bgSpin")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(60_000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "spin"
        )
    } else {
        null
    }

    Box(modifier = Modifier.fillMaxSize().background(c.background)) {
        // Обои (фото или гифка) под фигурами
        val wall by AppState.wallpaperPath.collectAsState()
        val customOnNow by AppState.customOn.collectAsState()
        MediaImage(
            path = wall.takeIf { it.isNotEmpty() && customOnNow },
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            alpha = 0.35f,
            modifier = Modifier.fillMaxSize(),
        )
        if (shapeId != "none" && !BuildConfig.LITE) {
            DecorShapes(shapeId, c, alpha) { if (spinOn) spin?.value ?: 0f else 0f }
        }
        if (!BuildConfig.LITE) {
            FloatingBlobs()
            val stars by AppState.starsParallax.collectAsState()
            if (stars) StarField()
        }
        if (!BuildConfig.LITE && showElements) ElementsLayer()
        SeasonOverlay()

        // Затемнение фона: чёрная вуаль поверх обоев и фигур, но под контентом.
        val dimAlpha = when (dim) {
            1 -> 0.18f
            2 -> 0.34f
            3 -> 0.52f
            else -> 0f
        }
        if (dimAlpha > 0f) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dimAlpha)))
        }

        CompositionLocalProvider(LocalBackdropHost provides true) {
            BackdropContent(limitContentWidth, showElements, topInset, content)
        }
        // The custom title bar is drawn over the wallpaper instead of living in
        // a separate white strip; the content below is inset so nothing hides
        // behind it.
        topBar?.invoke()
    }
}

/**
 * Контейнер содержимого поверх фона: ограничивает ширину колонки на планшетах
 * и держит элементы персонализации внутри этой же области.
 */
@Composable
private fun BackdropContent(
    limitContentWidth: Boolean,
    showElements: Boolean,
    topInset: Dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val form = LocalFormFactor.current
    // В широкой горизонтали отдаём всю ширину: рельса встаёт к краю, а двухпанельные экраны дышат.
    val configuration = LocalConfiguration.current
    val wideLandscape = configuration.screenWidthDp > configuration.screenHeightDp &&
        configuration.screenWidthDp >= 600
    Box(
        Modifier
            .then(
                if (limitContentWidth && !wideLandscape) Modifier.widthIn(max = form.contentMaxWidth)
                else Modifier.fillMaxWidth()
            )
            .fillMaxSize()
            .clipToBounds()
            .padding(horizontal = form.sideGap)
            .padding(top = topInset),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (showElements && !BuildConfig.LITE) ElementsLayer()
        content()
    }
}

/** Мягкие плавающие блики в цветах темы. Работают на Canvas и не трогают layout. */
@Composable
private fun BoxScope.FloatingBlobs() {
    val colors = MaterialTheme.colorScheme
    val motion by AppState.bgAnimate.collectAsState()
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    val animate = motion && !effectiveReduceMotion() && windowFocused
    val phase: State<Float>? = if (animate) {
        val transition = rememberInfiniteTransition(label = "blobs")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(16_000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "blobPhase"
        )
    } else {
        null
    }
    val colorsList = listOf(colors.primary, colors.tertiary, colors.primaryContainer)

    // ОПТИМИЗАЦИЯ: graphicsLayer переносит отрисовку на GPU, предотвращая просадки FPS
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        val t = if (animate) phase?.value ?: 0.25f else 0.25f
        val w = size.width
        val h = size.height
        val data = listOf(
            Triple(0.16f, 0.24f, 0.46f),
            Triple(0.82f, 0.18f, 0.38f),
            Triple(0.72f, 0.78f, 0.52f),
            Triple(0.24f, 0.86f, 0.34f),
        )
        data.forEachIndexed { index, (fx, fy, fr) ->
            val wave = sin((t * 2f * PI + index * 1.7f)).toFloat()
            val cx = w * fx + wave * w * 0.04f
            val cy = h * fy + wave * h * 0.03f
            val radius = minOf(w, h) * fr * 0.5f
            val color = colorsList[index % colorsList.size]
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = 0.20f), color.copy(alpha = 0.05f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = radius
                ),
                radius = radius,
                center = Offset(cx, cy)
            )
        }
    }
}

/** Звёзды и лёгкий параллакс: включается тумблером в настройках. */
@Composable
private fun BoxScope.StarField() {
    val reduce = effectiveReduceMotion()
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    val animate = !reduce && windowFocused
    val ink = MaterialTheme.colorScheme.onBackground
    val phase: State<Float>? = if (animate) {
        val transition = rememberInfiniteTransition(label = "stars")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(9_000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "starPhase"
        )
    } else {
        null
    }
    val stars = remember {
        val random = Random(7)
        List(46) { Triple(random.nextFloat(), random.nextFloat(), random.nextFloat()) }
    }

    // ОПТИМИЗАЦИЯ: graphicsLayer
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        val w = size.width
        val h = size.height
        val p = phase?.value ?: 0.5f
        val shift = if (animate) (p - 0.5f) * h * 0.035f else 0f
        stars.forEachIndexed { index, (fx, fy, fr) ->
            val twinkle = if (animate) (sin((p * 2f * PI + index).toDouble()).toFloat() + 1f) / 2f else 0.5f
            drawCircle(
                color = ink.copy(alpha = 0.10f + twinkle * 0.22f),
                radius = 0.8f + fr * 2.1f,
                center = Offset(w * fx, ((h * fy + shift) % h + h) % h)
            )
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
        // Карточка непрозрачная: иначе фигуры и блики фона просвечивают сквозь неё
        // и карточка выглядит «грязной» с рваными краями.
        color = MaterialTheme.colorScheme.surface,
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
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PowerButton(
    status: Status,
    accent: Color,
    onLongPress: (() -> Unit)? = null,
    size: Dp? = null,
    onClick: () -> Unit,
) {
    val currentOnClick by rememberUpdatedState(onClick)
    val currentLongPress by rememberUpdatedState(onLongPress)
    val compact = LocalCompact.current
    val outer = size ?: if (compact) 184.dp else 240.dp
    val inner = outer * 0.715f
    val shapeId by AppState.powerShape.collectAsState()
    val reduce = effectiveReduceMotion()
    val active = status == Status.ON
    val busy = status == Status.STARTING || status == Status.STOPPING
    val glow by animateFloatAsState(if (active) 1f else 0f, tween(700), label = "glow")
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    val animateBusy = busy && !reduce && windowFocused
    val spin: State<Float>? = if (animateBusy) {
        val transition = rememberInfiniteTransition(label = "power")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(1700, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "spin"
        )
    } else {
        null
    }
    val breathe: State<Float>? = if (animateBusy) {
        val transition = rememberInfiniteTransition(label = "powerBreathe")
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.045f,
            animationSpec = infiniteRepeatable(tween(1200), RepeatMode.Reverse),
            label = "breathe"
        )
    } else {
        null
    }
    val spinning = status == Status.STARTING
    val interaction = rememberPressSource()

    Box(
        modifier = Modifier
            .size(outer)
            .pointerHoverIcon(PointerIcon.Hand)
            .pressScale(interaction)
            .tvFocusable { currentOnClick() }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                enabled = status != Status.STOPPING,
                onClick = { currentOnClick() },
                onLongClick = { currentLongPress?.invoke() }
            ),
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
                    // Анимация вращения и «дыхания» на уровне GPU: чтение
                    // состояния здесь не вызывает рекомпозицию.
                    rotationZ = if (spinning) spin?.value ?: 0f else 0f
                    val s = breathe?.value ?: 1f
                    scaleX = s
                    scaleY = s
                }
                .clip(ExpressiveShapes.byId(shapeId))
                .background(if (active) accent else MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PowerSettingsNew,
                contentDescription = null,
                modifier = Modifier.size(inner * 0.37f),
                tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

/** Крупный статус с плавной сменой текста и цвета. */
@Composable
fun StatusText(status: Status, onText: String, offText: String) {
    val target = when (status) {
        Status.OFF -> offText to MaterialTheme.colorScheme.onSurfaceVariant
        Status.STARTING -> trNow("Подключаю…", "Connecting…") to MaterialTheme.colorScheme.tertiary
        Status.STOPPING -> trNow("Останавливаю…", "Stopping…") to MaterialTheme.colorScheme.onSurfaceVariant
        Status.ON -> onText to MaterialTheme.colorScheme.primary
        Status.ERROR -> trNow("Не удалось запустить", "Failed to start") to MaterialTheme.colorScheme.error
    }
    val color by animateColorAsState(target.second, tween(450), label = "statusColor")
    AnimatedContent(
        targetState = target.first,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
        label = "statusText"
    ) { text ->
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = color,
            textAlign = TextAlign.Center
        )
    }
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
fun SectionTitle(text: String, onClick: (() -> Unit)? = null) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = if (BuildConfig.LITE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(top = 20.dp, bottom = 10.dp)
    )
}

@Composable
fun HelpItem(title: String, text: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Переключатель с лёгким пружинным «перелётом» при смене состояния. */
@Composable
fun BouncySwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, enabled: Boolean = true) {
    val scale = remember { Animatable(1f) }
    val reduce = effectiveReduceMotion()
    LaunchedEffect(checked) {
        if (!reduce) {
            scale.snapTo(0.9f)
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.34f, stiffness = Spring.StiffnessMedium)
            )
        }
    }
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = Modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
    )
}

/** Строка с переключателем. */
@Composable
fun ToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.6f)
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        BouncySwitch(checked = checked, onCheckedChange = onChange, enabled = enabled)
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

/** Время работы сеанса, обновляется раз в секунду. Цифры меняются «слот-машиной». */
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
    val time = "%02d:%02d:%02d".format(total / 3600, (total % 3600) / 60, total % 60)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            trNow("В работе ", "Uptime "),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        SlotText(
            text = time,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
    }
}

/** Скорость приёма и отдачи приложения. Счётчики считаются по UID. */
@Composable
fun TrafficMeter() {
    var rxRate by remember { mutableStateOf<Long?>(null) }
    var txRate by remember { mutableStateOf<Long?>(null) }
    var unavailable by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val uid = android.os.Process.myUid()
        // The sampler runs on a background thread; wait for its first snapshot
        // instead of querying the system from the UI thread.
        TrafficStats.start()
        var waited = 0
        while (waited < 5_000) {
            if (TrafficStats.getUidRxBytes(uid) >= 0 && TrafficStats.getUidTxBytes(uid) >= 0) break
            delay(250)
            waited += 250
        }
        var lastRx = TrafficStats.getUidRxBytes(uid)
        var lastTx = TrafficStats.getUidTxBytes(uid)
        if (lastRx < 0 || lastTx < 0) {
            unavailable = true
            return@LaunchedEffect
        }
        var lastTime = System.currentTimeMillis()
        while (true) {
            delay(1000)
            val rx = TrafficStats.getUidRxBytes(uid)
            val tx = TrafficStats.getUidTxBytes(uid)
            if (rx < 0 || tx < 0) continue
            val now = System.currentTimeMillis()
            // Use the real elapsed time; a slow frame or a busy machine should
            // not make the rate look higher than it is.
            val dt = ((now - lastTime) / 1000.0).coerceAtLeast(0.25)
            // Counter reset (reboot, interface change) must show 0, not a spike.
            rxRate = ((rx - lastRx).coerceAtLeast(0L) / dt).toLong()
            txRate = ((tx - lastTx).coerceAtLeast(0L) / dt).toLong()
            lastRx = rx
            lastTx = tx
            lastTime = now
        }
    }
    if (unavailable) {
        Text(
            trNow("Счётчики трафика недоступны на этом устройстве", "Traffic counters are not available on this device"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    val rx = rxRate
    val tx = txRate
    if (rx == null || tx == null) {
        Text(
            trNow("Считаю трафик…", "Counting traffic…"),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("↓ ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SlotText(
            text = formatRate(rx),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text("/s   ↑ ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SlotText(
            text = formatRate(tx),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text("/s", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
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

/**
 * Декоративные фигуры привязаны к настоящим углам окна, а не к центрированной
 * колонке содержимого. Раньше контейнер ограничивался шириной контента, из-за
 * чего большой круг оказывался посреди экрана и перекрывал карточки.
 */
@Composable
private fun BoxScope.DecorShapes(
    shapeId: String,
    colors: androidx.compose.material3.ColorScheme,
    alpha: Float,
    spinDeg: () -> Float,
) {
    val form = LocalFormFactor.current
    val shape = ExpressiveShapes.byId(shapeId)
    // Заполняем всё окно: фигуры должны жить в углах окна.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val phone = form == FormFactor.PHONE
        val big = if (phone) 260.dp else (minOf(maxWidth, maxHeight) * 0.5f).coerceIn(220.dp, 380.dp)
        val small = big * 0.72f
        // Верхний правый угол: фигура уходит за край, оставляя в кадре сектор.
        Box(
            Modifier
                .size(big)
                .align(Alignment.TopEnd)
                .offset(x = big * 0.42f, y = -big * 0.42f)
                .graphicsLayer { rotationZ = 18f + spinDeg() }
                .clip(shape)
                .background(colors.tertiary.copy(alpha = alpha))
        )
        // Нижний левый угол: симметрично уходит за край.
        Box(
            Modifier
                .size(small)
                .align(Alignment.BottomStart)
                .offset(x = -small * 0.42f, y = small * 0.42f)
                .graphicsLayer { rotationZ = -12f - spinDeg() }
                .clip(shape)
                .background(colors.primaryContainer.copy(alpha = alpha))
        )
    }
}