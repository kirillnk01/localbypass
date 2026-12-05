package com.localbypass.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.localbypass.app.BuildConfig
import com.localbypass.app.state.AppState
import com.localbypass.app.state.trNow
import com.localbypass.app.util.Changelog
import com.localbypass.app.util.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Полноэкранный список изменений: анимированный логотип, переливающийся заголовок
 * и каскадное появление пунктов. Текст берётся из Google-документа.
 */
@Composable
fun UpdateScreen(onBack: () -> Unit, onOpenCheck: () -> Unit = {}) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val docState by produceState<Pair<Boolean, String?>>(false to null) {
        value = true to withContext(Dispatchers.IO) { Changelog.fetch() }
    }
    val loaded = docState.first
    val doc = docState.second
    val fallbackTitle = "${BuildConfig.VERSION_NAME} «${trNow("Голубь", "Pigeon")}»"
    val title = Changelog.title(doc, fallbackTitle)
    val entries = remember(doc) {
        Changelog.parse(doc).ifEmpty { listOf(Changelog.empty()) }
    }
    val update by AppState.updateInfo.collectAsState()

    var appear by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appear = true }
    val logoScale by animateFloatAsState(
        targetValue = if (appear) 1f else 0.55f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow),
        label = "updateLogoScale"
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (appear) 1f else 0f,
        animationSpec = tween(350),
        label = "updateLogoAlpha"
    )
    val brush = shimmerBrush(
        base = MaterialTheme.colorScheme.onBackground,
        highlight = MaterialTheme.colorScheme.primary
    )

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = trNow("Назад", "Back"))
                }
                Text(
                    tr("Что нового", "What's new"),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                    ) {
                        Box(Modifier.graphicsLayer { alpha = logoAlpha }, contentAlignment = Alignment.Center) {
                            CelebrationBurst(Modifier.size(240.dp))
                            BoxLogo(logoScale, logoAlpha)
                        }
                        Spacer(Modifier.size(14.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.displaySmall.copy(brush = brush),
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            trNow(
                                "Спасибо, что пользуетесь LocalBypass",
                                "Thanks for using LocalBypass"
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                if (!loaded) {
                    items(3) { index ->
                        LoadingEntry(index)
                    }
                } else {
                    items(entries.size) { index ->
                        val entry = entries[index]
                        ChangelogRow(entry = entry, index = index)
                    }
                }

                item {
                    if (update != null) {
                        val info = update
                        Surface(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    trNow("Доступна версия ${info?.version}", "Version ${info?.version} is available"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                val local = info?.localPath
                                Button(
                                    onClick = {
                                        if (AppState.haptics.value) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        if (info == null) return@Button
                                        if (local != null) {
                                            val file = File(local)
                                            if (Updater.canInstall(context)) Updater.install(context, file)
                                            else Updater.openInstallPermission(context)
                                        } else {
                                            Updater.downloadAndInstall(context, info) { AppState.updateStatus.value = it }
                                        }
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        if (local != null) trNow("Установить", "Install") else trNow("Скачать", "Download"),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.size(12.dp))
                    OutlinedButton(
                        onClick = {
                            if (AppState.haptics.value) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onOpenCheck()
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            trNow("Проверить обновления", "Check for updates"),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Spacer(Modifier.size(8.dp))
                    Button(
                        onClick = {
                            if (AppState.haptics.value) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onBack()
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            trNow("Круто!", "Nice!"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.size(16.dp))
                }
            }
        }
    }
}

/** Лёгкий салют из точек при открытии экрана «Что нового». */
@Composable
private fun CelebrationBurst(modifier: Modifier = Modifier) {
    val reduce = effectiveReduceMotion()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (!reduce) progress.animateTo(1f, tween(1200, easing = FastOutSlowInEasing))
    }
    if (reduce) return
    val colors = MaterialTheme.colorScheme
    val palette = listOf(colors.primary, colors.secondary, colors.tertiary, colors.primaryContainer)
    Canvas(modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val p = progress.value
        repeat(28) { i ->
            val angle = i * (2f * PI.toFloat() / 28f)
            val speed = 0.55f + (i % 5) * 0.11f
            val distance = size.minDimension * 0.46f * p * speed
            val drop = 90f * p * p
            val pos = Offset(
                center.x + cos(angle) * distance,
                center.y + sin(angle) * distance + drop,
            )
            drawCircle(
                color = palette[i % palette.size].copy(alpha = (1f - p) * 0.85f),
                radius = 2.5f + (i % 3) * 1.2f,
                center = pos,
            )
        }
    }
}

/** Логотип с пружинным появлением. */
@Composable
private fun BoxLogo(scale: Float, alpha: Float) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.alpha = alpha
        }
    ) {
        AnimatedLogo(size = 112.dp)
    }
}

@Composable
private fun ChangelogRow(entry: Changelog.Entry, index: Int) {
    var shown by remember(entry) { mutableStateOf(false) }
    LaunchedEffect(entry) {
        delay(index * 60L)
        shown = true
    }
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(300), label = "entryAlpha")
    val shift by animateFloatAsState(if (shown) 0f else 18f, tween(300), label = "entryShift")
    if (entry.heading) {
        Text(
            text = entry.text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .graphicsLayer {
                    this.alpha = alpha
                    translationY = shift
                }
        )
        return
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.alpha = alpha
                translationY = shift
            },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.Top) {
            Text(entry.icon, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(10.dp))
            Text(
                entry.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun LoadingEntry(index: Int) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(index * 60L)
        shown = true
    }
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(260), label = "loadEntry")
    Surface(
        modifier = Modifier.fillMaxWidth().graphicsLayer { this.alpha = alpha },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            SkeletonLine(width = 22.dp, height = 22.dp)
            Spacer(Modifier.width(10.dp))
            SkeletonLine(width = 230.dp, height = 14.dp)
        }
    }
}

