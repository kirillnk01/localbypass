package com.localbypass.app.ui

import com.localbypass.app.ui.lite.liteButtonShape
import com.localbypass.app.state.trNow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.localbypass.app.vpn.Autopick
import kotlinx.coroutines.launch

/** Кнопка автоподбора с подсказкой выключить сторонние VPN, прокси и Private DNS. */
@Composable
fun AutopickButton(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }

    Column(modifier.fillMaxWidth()) {
        Text(
            tr("Перед подбором выключите сторонние VPN, прокси и Private DNS. Подбор займёт несколько минут.", "Before picking, turn off third-party VPNs, proxies and Private DNS. Picking takes a few minutes."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(shape = liteButtonShape(), 
            enabled = !running,
            onClick = {
                running = true
                result = null
                scope.launch {
                    val r = Autopick.run(context) { i, n, name -> progress = trNow("$i из $n: $name", "$i of $n: $name") }
                    running = false
                    progress = ""
                    result = r.best?.let {
                        trNow("Выбрано: ${it.title}. Открылось сайтов: ${it.okHosts} из ${Autopick.HOSTS.size}.", "Chosen: ${it.title}. Sites opened: ${it.okHosts} of ${Autopick.HOSTS.size}.")
                    } ?: (r.error ?: trNow("Ни одна конфигурация не сработала.", "No configuration worked."))
                }
            },
        ) {
            Text(if (running) trNow("Подбираю…", "Picking…") else trNow("Подобрать рабочую", "Pick a working one"))
        }
        if (running && progress.isNotEmpty()) {
            Text(progress, style = MaterialTheme.typography.bodySmall)
        }
        result?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
}
