package com.localbypass.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.localbypass.app.ui.lite.liteButtonShape
import com.localbypass.app.ui.theme.LocalCorner
import com.localbypass.app.util.Diagnostics
import com.localbypass.app.util.Updater
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Отдельная проверка обновлений: версия, статус, загрузка и установка.
 * Анимированное «сканирование» показывает, что запрос идёт, а не завис.
 */
@Composable
fun UpdateCheckScreen(
    onBack: () -> Unit,
    onOpenWhatsNew: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val status by AppState.updateStatus.collectAsState()
    val pending by AppState.updateInfo.collectAsState()
    val dl by AppState.dlPercent.collectAsState()
    val autoUpdate by AppState.autoUpdate.collectAsState()
    val beta by AppState.betaUpdates.collectAsState()
    val interval by AppState.updateIntervalHours.collectAsState()
    var checking by remember { mutableStateOf(false) }

    // Проверка идёт в фоновом потоке; когда появляется любой статус — считаем её завершённой.
    LaunchedEffect(status) {
        if (checking && status.isNotBlank()) checking = false
    }

    fun buzz() {
        if (AppState.haptics.value) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    Backdrop {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = trNow("Назад", "Back"))
                }
                Text(
                    tr("Проверка обновлений", "Update check"),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                ScanHero(checking)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                tr("LocalBypass ${Diagnostics.APP_VERSION}", "LocalBypass ${Diagnostics.APP_VERSION}"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                when {
                    checking -> tr("Смотрю, что нового…", "Checking what's new…")
                    pending != null -> tr("Доступно обновление", "An update is available")
                    else -> tr("Установлена актуальная версия", "You have the installed version")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            val last = AppState.lastUpdateCheck()
            if (last > 0) {
                val fmt = remember { SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()) }
                Text(
                    trNow("Последняя проверка: ${fmt.format(Date(last))}", "Last check: ${fmt.format(Date(last))}"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
            }

            Spacer(Modifier.height(14.dp))
            Button(
                onClick = {
                    buzz()
                    checking = true
                    AppState.updateStatus.value = ""
                    Updater.check(context, beta = beta, manual = true) { AppState.updateStatus.value = it }
                },
                enabled = !checking && !BuildConfig.FDROID,
                shape = liteButtonShape(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    if (checking) Icons.Rounded.Refresh else Icons.Rounded.NewReleases,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (checking) trNow("Проверяю…", "Checking…") else trNow("Проверить сейчас", "Check now"),
                    maxLines = 1,
                    softWrap = false,
                )
            }

            if (status.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        status,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            val available = pending
            if (available != null) {
                Spacer(Modifier.height(12.dp))
                UpdateAvailableCard(
                    version = available.version,
                    prerelease = available.prerelease,
                    notes = available.notes,
                    downloaded = available.localPath != null,
                    dlPercent = dl,
                    onPrimary = {
                        buzz()
                        val local = available.localPath
                        if (local != null) {
                            val file = File(local)
                            if (Updater.canInstall(context)) Updater.install(context, file)
                            else Updater.openInstallPermission(context)
                        } else {
                            Updater.downloadAndInstall(context, available) { AppState.updateStatus.value = it }
                        }
                    },
                    onWhatsNew = onOpenWhatsNew,
                )
            }

            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(LocalCorner.current),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToggleRow(
                        trNow("Автообновление", "Auto update"),
                        trNow("Проверять релизы в фоне и предлагать установку", "Check releases in the background and offer to install"),
                        autoUpdate,
                    ) { AppState.setAutoUpdate(it) }
                    ToggleRow(
                        trNow("Бета-версии", "Beta versions"),
                        trNow("Показывать бета-версии. Они ставятся только по кнопке", "Show beta versions. They are installed only by button"),
                        beta,
                    ) { AppState.setBetaUpdates(it) }
                    Text(tr("Как часто проверять", "How often to check"), style = MaterialTheme.typography.titleSmall)
                    ChoiceRow(
                        listOf(
                            "6" to trNow("6 ч", "6 h"),
                            "12" to trNow("12 ч", "12 h"),
                            "24" to trNow("24 ч", "24 h"),
                            "168" to trNow("неделя", "week"),
                        ),
                        interval.toString(),
                    ) { AppState.setUpdateIntervalHours(it.toInt()) }
                }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { buzz(); onOpenWhatsNew() },
                shape = liteButtonShape(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(tr("Что нового в этой версии", "What's new in this version"))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Пульсирующие кольца и пластина с иконкой; при проверке иконка медленно вращается. */
@Composable
private fun ScanHero(checking: Boolean) {
    val reduce = effectiveReduceMotion()
    val pulse: State<Float>? = if (!reduce) {
        val transition = rememberInfiniteTransition(label = "updateScan")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Restart),
            label = "updatePulse",
        )
    } else {
        null
    }
    val spin: State<Float>? = if (checking && !reduce) {
        val transition = rememberInfiniteTransition(label = "updateSpin")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
            label = "updateSpin",
        )
    } else {
        null
    }
    val primary = MaterialTheme.colorScheme.primary
    Box(Modifier.size(176.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            if (!reduce) {
                repeat(3) { i ->
                    val p = ((pulse?.value ?: 0f) + i / 3f) % 1f
                    drawCircle(
                        color = primary.copy(alpha = (1f - p) * 0.22f),
                        radius = size.minDimension * (0.30f + p * 0.20f),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }
        }
        Box(
            Modifier
                .size(116.dp)
                .graphicsLayer { rotationZ = spin?.value ?: 0f }
                .clip(ExpressiveShapes.byId("flower"))
                .background(
                    Brush.radialGradient(
                        listOf(primary, primary.copy(alpha = 0.62f))
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Refresh,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(52.dp),
            )
        }
    }
}

/** Карточка доступного обновления: заметки, прогресс и кнопка скачивания или установки. */
@Composable
private fun UpdateAvailableCard(
    version: String,
    prerelease: Boolean,
    notes: String,
    downloaded: Boolean,
    dlPercent: Int,
    onPrimary: () -> Unit,
    onWhatsNew: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(LocalCorner.current),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.NewReleases,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        trNow("Доступна версия $version", "Version $version is available"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    if (prerelease) {
                        Text(
                            tr("Бета-версия", "Beta version"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                    }
                }
            }
            val excerpt = notes.lineSequence().filter { it.isNotBlank() }.take(10).joinToString("\n")
            if (excerpt.isNotBlank()) {
                Text(
                    excerpt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
                )
            }
            if (dlPercent in 0..100 && !downloaded) {
                LinearProgressIndicator(
                    progress = { dlPercent / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "$dlPercent%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Button(
                onClick = onPrimary,
                shape = liteButtonShape(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (downloaded) trNow("Установить", "Install") else trNow("Скачать и установить", "Download and install"),
                    maxLines = 1,
                    softWrap = false,
                )
            }
            TextButton(onClick = onWhatsNew, modifier = Modifier.fillMaxWidth()) {
                Text(tr("Что нового", "What's new"))
            }
        }
    }
}
