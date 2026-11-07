package com.localbypass.app.ui

import com.localbypass.app.BuildConfig
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState
import com.localbypass.app.util.Announce
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Объявление сверху всех экранов: градиентная карточка. Пусто или ошибка — не показываем. */
@Composable
fun AnnounceBar() {
    val text by AppState.announcement.collectAsState()
    val dismissed by AppState.announcementDismissed.collectAsState()
    var taps by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            AppState.announcement.value = withContext(Dispatchers.IO) { Announce.parse(Announce.fetch()) }
            delay(10 * 60 * 1000L)
        }
    }
    val on = MaterialTheme.colorScheme.onPrimary
    text?.takeIf { it != dismissed }?.let { t ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(if (BuildConfig.LITE) 0.dp else 20.dp))
                .then(
                    if (BuildConfig.LITE) Modifier.background(MaterialTheme.colorScheme.primary)
                    else Modifier.background(
                        Brush.horizontalGradient(
                            listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
                        )
                    )
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Campaign, contentDescription = null, tint = on)
            Spacer(Modifier.width(10.dp))
            Text(
                t,
                modifier = Modifier.weight(1f).clickable {
                    taps++
                    if (taps == 5) AppState.announceTapped()
                },
                style = MaterialTheme.typography.bodyMedium,
                color = on,
            )
            TextButton(
                onClick = { AppState.dismissAnnouncement(t) },
                colors = ButtonDefaults.textButtonColors(contentColor = on),
            ) { Text(tr("Скрыть", "Hide")) }
        }
    }
}
