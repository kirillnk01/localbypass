package com.localbypass.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.trNow

/**
 * Предупреждение в сборке для F-Droid: самообновление отключено.
 * Причина: F-Droid не разрешает приложению скачивать и устанавливать APK самостоятельно.
 */
@Composable
fun FdroidNotice() {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.errorContainer)
            .border(2.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        Text(
            trNow("Обновления отключены", "Updates are disabled"),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
        Text(
            trNow(
                "Эта сборка установлена из F-Droid. Приложение не скачивает и не устанавливает APK само: это запрещено правилами F-Droid. Новые версии приходят через приложение F-Droid: откройте его и обновите LocalBypass там.",
                "This build was installed from F-Droid. The app does not download or install APK files by itself, as F-Droid rules require. New versions come through the F-Droid app: open it and update LocalBypass there."
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}
