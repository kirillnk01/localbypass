package com.localbypass.app.ui

import com.localbypass.app.ui.lite.liteButtonShape
import com.localbypass.app.state.trNow
import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState
import com.localbypass.app.util.Diagnostics
import com.localbypass.app.util.Links
import com.localbypass.app.util.openUrl
import com.localbypass.app.util.shareText
import android.net.Uri

private data class License(val name: String, val license: String, val url: String)

private val licenses = listOf(
    License("ByeDPI (core)", "MIT", "https://github.com/hufrea/byedpi"),
    License(trNow("ByeByeDPI (JNI-обёртка, CMake)", "ByeByeDPI (JNI wrapper, CMake)"), "GPLv3", "https://github.com/romanvht/ByeByeDPI"),
    License("hev-socks5-tunnel", "MIT", "https://github.com/heiher/hev-socks5-tunnel"),
    License("tg-ws-proxy-android (libtgwsproxy.so)", "GPLv3", "https://github.com/amurcanov/tg-ws-proxy-android"),
    License(trNow("tg-ws-proxy (оригинал)", "tg-ws-proxy (original)"), "MIT", "https://github.com/Flowseal/tg-ws-proxy"),
    License("JNA", "Apache 2.0 / LGPL", "https://github.com/java-native-access/jna"),
    License("ZXing core", "Apache 2.0", "https://github.com/zxing/zxing"),
    License("Jetpack Compose, Material 3", "Apache 2.0", "https://developer.android.com/jetpack/compose")
)

@Composable
fun AboutScreen(onBack: () -> Unit, onOpenDebug: () -> Unit = {}) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var versionTaps by remember { mutableStateOf(0) }
    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = trNow("Назад", "Back")) }
                Text(tr("О приложении", "About"), style = MaterialTheme.typography.headlineMedium)
            }
            SectionTitle(
                "LocalBypass ${Diagnostics.APP_VERSION}",
                onClick = {
                    if (AppState.haptics.value) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    versionTaps++
                    if (versionTaps == 7) {
                        AppState.markEaster(
                            "tap_about",
                            trNow("Отладочное меню открыто", "Debug menu opened")
                        )
                        onOpenDebug()
                    }
                }
            )
            SurfaceCard {
                Text(
                    tr("Бесплатное приложение с открытым исходным кодом. Работает без root и без серверов LocalBypass: трафик идёт через ваш телефон и датацентры Telegram.", "Free open-source app. Works without root and without LocalBypass servers: traffic goes through your phone and Telegram data centers."),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    tr("Распространяется под GPLv3, потому что включает GPLv3-компоненты. Исходный код всего проекта обязан быть доступен любому, кто получил APK.", "Distributed under GPLv3 because it includes GPLv3 components. The source code of the whole project must be available to anyone who received the APK."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SectionTitle(tr("Сообщество", "Community"))
            ChannelCard(onOpen = { openUrl(context, Links.CHANNEL) })
            OutlinedButton(shape = liteButtonShape(), 
                onClick = {
                    shareText(context, trNow("LocalBypass: доступ к Telegram и сайтам. Канал: ${Links.CHANNEL}", "LocalBypass: access to Telegram and sites. Channel: ${Links.CHANNEL}"), trNow("Поделиться приложением", "Share the app"))
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(tr("Поделиться приложением", "Share the app")) }

            SectionTitle(tr("Сторонние компоненты", "Third-party components"))
            licenses.forEach { lic ->
                SurfaceCard {
                    Text(lic.name, style = MaterialTheme.typography.titleSmall)
                    Text(tr("Лицензия: ${lic.license}", "License: ${lic.license}"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(shape = liteButtonShape(), 
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(lic.url)))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(tr("Открыть репозиторий", "Open repository")) }
                }
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
