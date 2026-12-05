package com.localbypass.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.localbypass.app.core.Services
import com.localbypass.app.core.VantaArgs
import com.localbypass.app.state.trNow

/**
 * Расширенные параметры запуска ядра Vanta (`tgwsproxy`).
 *
 * Один и тот же блок показывается в быстрых настройках на экране Vanta и на
 * полном экране настроек. Все поля блокируются, пока прокси работает: ядро
 * читает аргументы только при старте.
 */
@Composable
fun VantaAdvancedSettings(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true,
) {
    val settings = Services.settings
    val cfDisableTls by settings.vantaCfDisableTls.collectAsState()
    val cfWorker by settings.vantaCfWorkerDomain.collectAsState()
    val dcOverrides by settings.vantaDcIpOverrides.collectAsState()
    val preferDirectWs by settings.vantaPreferDirectWs.collectAsState()

    // Локальная копия нужна, чтобы поле можно было недописать/очистить,
    // не затирая уже сохранённые рабочие значения.
    var workerText by remember(cfWorker) { mutableStateOf(cfWorker) }
    var dcText by remember(dcOverrides) { mutableStateOf(dcOverrides) }

    val workerValid = workerText.isBlank() || VantaArgs.isValidDomain(workerText)
    val invalidDc = VantaArgs.invalidDcTokens(dcText)
    val dcValid = invalidDc.isEmpty()

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (showDivider) {
            HorizontalDivider(Modifier.fillMaxWidth())
        }
        Text(
            trNow("Соединение с дата-центрами", "Datacenter connection"),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )

        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // На широких окнах/планшетах переключатели стоят в ряд,
            // на телефонах — друг под другом.
            if (maxWidth >= 520.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        ToggleRow(
                            title = trNow("Отключить TLS для Cloudflare", "Disable TLS for Cloudflare"),
                            subtitle = trNow(
                                "CF-прокси и Worker пойдут по ws:// (порт 80). Помогает обойти DPI",
                                "CF proxy and Worker use ws:// (port 80). Helps bypass DPI"
                            ),
                            checked = cfDisableTls,
                            enabled = enabled,
                        ) { settings.setVantaCfDisableTls(it) }
                    }
                    Column(Modifier.weight(1f)) {
                        ToggleRow(
                            title = trNow("Приоритет прямого WebSocket", "Prefer direct WebSocket"),
                            subtitle = trNow(
                                "Сначала прямое WS к DC, Cloudflare — только как резерв",
                                "Try direct WS to the DC first, Cloudflare only as fallback"
                            ),
                            checked = preferDirectWs,
                            enabled = enabled,
                        ) { settings.setVantaPreferDirectWs(it) }
                    }
                }
            } else {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToggleRow(
                        title = trNow("Отключить TLS для Cloudflare", "Disable TLS for Cloudflare"),
                        subtitle = trNow(
                            "CF-прокси и Worker пойдут по ws:// (порт 80). Помогает обойти DPI",
                            "CF proxy and Worker use ws:// (port 80). Helps bypass DPI"
                        ),
                        checked = cfDisableTls,
                        enabled = enabled,
                    ) { settings.setVantaCfDisableTls(it) }
                    ToggleRow(
                        title = trNow("Приоритет прямого WebSocket", "Prefer direct WebSocket"),
                        subtitle = trNow(
                            "Сначала прямое WS к DC, Cloudflare — только как резерв",
                            "Try direct WS to the DC first, Cloudflare only as fallback"
                        ),
                        checked = preferDirectWs,
                        enabled = enabled,
                    ) { settings.setVantaPreferDirectWs(it) }
                }
            }
        }

        OutlinedTextField(
            enabled = enabled,
            value = workerText,
            onValueChange = { value ->
                val cleaned = value.trim()
                workerText = cleaned
                if (cleaned.isEmpty()) {
                    settings.setVantaCfWorkerDomain("")
                } else if (VantaArgs.isValidDomain(cleaned)) {
                    settings.setVantaCfWorkerDomain(cleaned)
                }
            },
            label = { Text(trNow("Свой домен Cloudflare Worker", "Custom Cloudflare Worker domain")) },
            placeholder = { Text(trNow("например my-proxy.workers.dev", "for example my-proxy.workers.dev")) },
            singleLine = true,
            isError = !workerValid,
            trailingIcon = {
                if (workerText.isNotEmpty()) {
                    IconButton(onClick = {
                        workerText = ""
                        settings.setVantaCfWorkerDomain("")
                    }, enabled = enabled) {
                        Icon(
                            Icons.Rounded.Clear,
                            contentDescription = trNow("Очистить домен", "Clear domain"),
                        )
                    }
                }
            },
            supportingText = {
                Text(
                    if (!workerValid) {
                        trNow("Некорректный домен", "Invalid domain")
                    } else {
                        trNow(
                            "Пусто — автоматический подбор доменов CF. Флаг ядра: --cfproxy-worker-domain",
                            "Empty — automatic CF domain selection. Kernel flag: --cfproxy-worker-domain"
                        )
                    }
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            enabled = enabled,
            value = dcText,
            onValueChange = { value ->
                dcText = value
                settings.setVantaDcIpOverrides(value)
            },
            label = { Text(trNow("Прямые IP дата-центров (--dc-ip)", "Direct datacenter IPs (--dc-ip)")) },
            placeholder = { Text(VantaArgs.DEFAULT_DC_OVERRIDES_TEXT) },
            minLines = 2,
            maxLines = 4,
            isError = !dcValid,
            supportingText = {
                Text(
                    if (!dcValid) {
                        trNow(
                            "Некорректно: ${invalidDc.joinToString(", ")}. Формат DC:IP, например 2:149.154.167.220",
                            "Invalid: ${invalidDc.joinToString(", ")}. Format DC:IP, e.g. 2:149.154.167.220"
                        )
                    } else {
                        trNow(
                            "По одному на строку или через запятую. Пусто — рабочие DC1–DC5",
                            "One per line or comma-separated. Empty — working DC1–DC5"
                        )
                    }
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth()
        )

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                trNow(
                    "Применяется при следующем запуске прокси",
                    "Applied on the next proxy start"
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = {
                    settings.resetVantaDcIpOverrides()
                    dcText = VantaArgs.DEFAULT_DC_OVERRIDES_TEXT
                },
                enabled = enabled
            ) {
                Text(trNow("Рабочие по умолчанию", "Working defaults"))
            }
        }

        if (!enabled) {
            Spacer(Modifier.height(2.dp))
            Text(
                trNow(
                    "Параметры запуска меняются только при выключенном прокси.",
                    "Launch parameters can only be changed while the proxy is off."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}
