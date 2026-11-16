package com.localbypass.app.ui

import com.localbypass.app.ui.lite.liteButtonShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState
import com.localbypass.app.state.Status
import com.localbypass.app.state.trNow
import com.localbypass.app.vpn.Autopick
import com.localbypass.app.vpn.AutopickService

/** Выбранные группы проверки из настроек. */
@Composable
fun autopickGroups(): Set<Autopick.Group> {
    val youtube by AppState.autopickYouTube.collectAsState()
    val discord by AppState.autopickDiscord.collectAsState()
    val cloudflare by AppState.autopickCloudflare.collectAsState()
    val social by AppState.autopickSocial.collectAsState()
    return buildSet {
        if (youtube) add(Autopick.Group.YOUTUBE)
        if (discord) add(Autopick.Group.DISCORD)
        if (cloudflare) add(Autopick.Group.CLOUDFLARE)
        if (social) add(Autopick.Group.OTHER)
    }
}

/** Компактная кнопка подбора для главного экрана и знакомства. */
@Composable
fun AutopickButton(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val running by AppState.autopickRunning.collectAsState()
    val progress by AppState.autopickProgress.collectAsState()
    val groups = autopickGroups()
    val threshold by AppState.autopickThreshold.collectAsState()
    val interaction = rememberPressSource()

    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        OutlinedButton(
            onClick = {
                if (AppState.haptics.value) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (running) {
                    AutopickService.stop(context)
                } else {
                    AutopickService.start(context, groups, threshold, fullScan = false)
                }
            },
            shape = liteButtonShape(),
            modifier = Modifier.fillMaxWidth().pressScale(interaction),
        ) {
            Icon(
                if (running) Icons.Rounded.Stop else Icons.Rounded.AutoAwesome,
                contentDescription = null
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (running) trNow("Остановить подбор", "Stop picking") else trNow("Подобрать", "Pick"),
                maxLines = 1,
                softWrap = false
            )
        }
        if (running) {
            Spacer(Modifier.padding(top = 6.dp))
            val percent by AppState.autopickPercent.collectAsState()
            LinearProgressIndicator(
                progress = { percent / 100f },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                progress.ifBlank { trNow("Проверяю…", "Checking…") },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
                maxLines = 2,
            )
        }
    }
}

/** Полная панель автоподбора для настроек: группы, порог и запуск в фоне. */
@Composable
fun AutopickPanel(
    notify: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val youtube by AppState.autopickYouTube.collectAsState()
    val discord by AppState.autopickDiscord.collectAsState()
    val cloudflare by AppState.autopickCloudflare.collectAsState()
    val social by AppState.autopickSocial.collectAsState()
    val threshold by AppState.autopickThreshold.collectAsState()
    val running by AppState.autopickRunning.collectAsState()
    val progress by AppState.autopickProgress.collectAsState()
    val percent by AppState.autopickPercent.collectAsState()
    val aether by AppState.aether.collectAsState()
    var fullScan by remember { mutableStateOf(false) }
    var thresholdDraft by remember(threshold) { mutableStateOf(threshold.toFloat()) }
    val groups = autopickGroups()
    val interaction = rememberPressSource()

    fun buzz() {
        if (AppState.haptics.value) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            trNow(
                "Подбор проверяет конфигурации на доменах выбранных сервисов и оставляет лучшую. Работает в фоне даже с погашенным экраном.",
                "Picking checks configurations against the domains of the selected services and keeps the best one. It keeps working in the background even with the screen off."
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (aether == Status.ON || aether == Status.STARTING) {
            Text(
                trNow(
                    "Сейчас Aether включён. Для подбора его нужно выключить — иначе проверка не начнётся.",
                    "Aether is on now. Turn it off before picking, otherwise the check will not start."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        GroupCheck(
            title = "YouTube",
            checked = youtube,
            enabled = !running,
            onToggle = { value ->
                if (!value && !discord && !cloudflare && !social) {
                    notify(trNow("Оставьте хотя бы одну группу", "Keep at least one group"))
                } else {
                    AppState.setAutopickYouTube(value)
                }
            }
        )
        GroupCheck(
            title = "Discord",
            checked = discord,
            enabled = !running,
            onToggle = { value ->
                if (!value && !youtube && !cloudflare && !social) {
                    notify(trNow("Оставьте хотя бы одну группу", "Keep at least one group"))
                } else {
                    AppState.setAutopickDiscord(value)
                }
            }
        )
        GroupCheck(
            title = "Cloudflare",
            checked = cloudflare,
            enabled = !running,
            onToggle = { value ->
                if (!value && !youtube && !discord && !social) {
                    notify(trNow("Оставьте хотя бы одну группу", "Keep at least one group"))
                } else {
                    AppState.setAutopickCloudflare(value)
                }
            }
        )
        GroupCheck(
            title = trNow("Соцсети", "Social networks"),
            checked = social,
            enabled = !running,
            onToggle = { value ->
                if (!value && !youtube && !discord && !cloudflare) {
                    notify(trNow("Оставьте хотя бы одну группу", "Keep at least one group"))
                } else {
                    AppState.setAutopickSocial(value)
                }
            }
        )

        val shownThreshold = ((thresholdDraft.toInt() + 2) / 5 * 5).coerceIn(40, 100)
        Text(
            trNow("Порог успешности: $shownThreshold%", "Success threshold: $shownThreshold%"),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Slider(
            value = thresholdDraft,
            onValueChange = { thresholdDraft = it },
            onValueChangeFinished = { AppState.setAutopickThreshold(thresholdDraft.toInt()) },
            valueRange = 40f..100f,
            steps = 11,
            enabled = !running,
        )
        Text(
            trNow(
                "Конфигурация считается подходящей, если открылось не меньше $shownThreshold% проверок.",
                "A configuration is accepted if at least $shownThreshold% of checks succeeded."
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        ToggleRow(
            trNow("Полный перебор", "Full scan"),
            trNow("Проверять все конфигурации, а не останавливаться на первой подходящей", "Check every configuration instead of stopping at the first suitable one"),
            fullScan,
            onChange = { fullScan = it },
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = {
                    buzz()
                    if (running) {
                        AutopickService.stop(context)
                    } else {
                        AutopickService.start(context, groups, threshold, fullScan)
                    }
                },
                shape = liteButtonShape(),
                enabled = running || aether == Status.OFF || aether == Status.ERROR,
                modifier = Modifier.weight(1f).pressScale(interaction),
            ) {
                Icon(if (running) Icons.Rounded.Stop else Icons.Rounded.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (running) trNow("Остановить", "Stop") else trNow("Подобрать", "Pick"),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        if (running) {
            LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth())
            Text(
                progress.ifBlank { trNow("Проверяю…", "Checking…") },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun GroupCheck(
    title: String,
    checked: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, onValueChange = onToggle)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Spacer(Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge)
    }
}
