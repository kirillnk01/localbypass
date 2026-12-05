package com.localbypass.app.ui

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.localbypass.app.BuildConfig
import com.localbypass.app.state.AppLog
import com.localbypass.app.state.AppState
import com.localbypass.app.state.trNow

/** Скрытое отладочное меню: принудительные экраны, анимации и сброс флагов. */
@Composable
fun DebugScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val reduceMotion by AppState.reduceMotion.collectAsState()
    val debugNoMotion by AppState.debugNoMotion.collectAsState()
    val bgAnimate by AppState.bgAnimate.collectAsState()
    val stars by AppState.starsParallax.collectAsState()
    val log by androidx.compose.runtime.produceState<String>(initialValue = "") {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            AppLog.readLines(80).joinToString("\n")
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = trNow("Назад", "Back"))
                }
                Text(
                    tr("Отладка", "Debug"),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                trNow(
                    "Служебный экран. Здесь можно принудительно открыть знакомство или обновление, выключить анимации и сбросить флаги первого запуска.",
                    "Service screen. Force the introduction or update screen, turn animations off and reset first-run flags."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    SettingsCard {
                        SettingsLabel(trNow("Версия и устройство", "Version and device"))
                        Text(
                            "LocalBypass ${BuildConfig.VERSION_NAME} «${trNow("Голубь", "Pigeon")}» (${BuildConfig.VERSION_CODE}pigeon)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Aether: ${AppState.aether.value} · Vanta: ${AppState.vanta.value}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item {
                    SettingsCard {
                        SettingsLabel(trNow("Принудительно открыть", "Force open"))
                        DebugAction(
                            icon = Icons.Rounded.AutoAwesome,
                            title = trNow("Знакомство", "Introduction"),
                            subtitle = trNow("Показать онбординг заново", "Show onboarding again")
                        ) { AppState.requestScreen("onboarding") }
                        DebugAction(
                            icon = Icons.Rounded.Science,
                            title = trNow("Экран обновления", "Update screen"),
                            subtitle = trNow("Список изменений из Google-документа", "Changelog from the Google document")
                        ) { AppState.requestScreen("update") }
                        DebugAction(
                            icon = Icons.Rounded.BugReport,
                            title = trNow("Диагностика", "Diagnostics"),
                            subtitle = trNow("Проверить VPN, сеть и окружение", "Check VPN, network and environment")
                        ) { AppState.requestScreen("diagnostics") }
                    }
                }
                item {
                    SettingsCard {
                        SettingsLabel(trNow("Анимации", "Animations"))
                        ToggleRow(
                            trNow("Отключить все анимации", "Turn all animations off"),
                            trNow("Отладочный тумблер, не меняет обычную настройку", "Debug switch, does not change the usual setting"),
                            debugNoMotion,
                            icon = Icons.Rounded.Animation,
                            onChange = { AppState.setDebugNoMotion(it) }
                        )
                        ToggleRow(
                            trNow("Уменьшение анимаций", "Reduce motion"),
                            trNow("Обычная настройка приложения", "The regular app setting"),
                            reduceMotion,
                            icon = Icons.Rounded.DarkMode,
                            onChange = { AppState.setReduceMotion(it) }
                        )
                        ToggleRow(
                            trNow("Движение фигур", "Shape movement"),
                            trNow("Вращение фигур и блики на фоне", "Shape rotation and background blobs"),
                            bgAnimate,
                            icon = Icons.Rounded.Layers,
                            onChange = { AppState.setBgAnimate(it) }
                        )
                        ToggleRow(
                            trNow("Звёзды и параллакс", "Stars and parallax"),
                            trNow("Звёздный слой на главном экране", "Star layer on the home screen"),
                            stars,
                            icon = Icons.Rounded.AutoAwesome,
                            onChange = { AppState.setStarsParallax(it) }
                        )
                    }
                }
                item {
                    SettingsCard {
                        SettingsLabel(trNow("Сброс", "Reset"))
                        Text(
                            trNow(
                                "Сбрасывает onboarding_completed и last_seen_version: при следующем запуске снова появятся знакомство и «что нового».",
                                "Resets onboarding_completed and last_seen_version: the introduction and “what's new” appear again on the next launch."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                AppState.resetIntroFlags()
                                AppState.postMessage(trNow("Флаги первого запуска сброшены", "First-run flags reset"))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(trNow("Сбросить знакомство и последнюю версию", "Reset introduction and last version"))
                        }
                        OutlinedButton(
                            onClick = { AppLog.clear() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(trNow("Очистить журнал", "Clear log"))
                        }
                    }
                }
                item {
                    SettingsCard {
                        SettingsLabel(trNow("Журнал", "Log"))
                        Text(
                            log.ifBlank { trNow("Журнал пуст", "Log is empty") },
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun DebugAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    SettingsItem(
        title = title,
        subtitle = subtitle,
        icon = icon,
        onClick = onClick
    )
}
