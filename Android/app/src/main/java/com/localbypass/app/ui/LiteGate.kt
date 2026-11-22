package com.localbypass.app.ui

import com.localbypass.app.ui.lite.liteButtonShape
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.trNow

/** Адрес страницы релизов основной версии (для Android 9 и новее). */
private const val FULL_RELEASES = "https://gitlab.com/kirillnk/localbypass/-/releases"

/**
 * Экран lite-версии на Android 9 и новее. Lite создан для Android 5–8,
 * на новых системах предлагается полная версия.
 */
@Composable
fun LiteGate() {
    val context = LocalContext.current
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                trNow("Эта версия для Android 5–8", "This version is for Android 5–8"),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            Text(
                trNow(
                    "Вы установили облегчённую версию LocalBypass Lite. На вашем телефоне (Android 9 и новее) доступна полная версия: в ней больше возможностей, она быстрее и получает обновления.",
                    "You installed the light LocalBypass Lite. Your phone (Android 9 or newer) can run the full version: it has more features, runs faster and receives updates."
                ),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 480.dp)
            )
            Spacer(Modifier.height(24.dp))
            Button(shape = liteButtonShape(), onClick = { openFullReleases(context) }) {
                Text(trNow("Скачать последнюю версию", "Download the latest version"))
            }
        }
    }
}

private fun openFullReleases(context: Context) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(FULL_RELEASES)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}
