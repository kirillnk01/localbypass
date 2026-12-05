package com.localbypass.app.util

import com.localbypass.app.state.trNow
import android.os.Build
import com.localbypass.app.state.AppLog
import com.localbypass.app.state.AppState

/** Текст для поддержки. Секрет Vanta и ссылки туда не попадают. */
object Diagnostics {
    val APP_VERSION: String = com.localbypass.app.BuildConfig.VERSION_NAME

    fun build(): String = buildString {
        appendLine("LocalBypass $APP_VERSION")
        appendLine("Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        appendLine(trNow("Устройство: ${Build.MANUFACTURER} ${Build.MODEL}", "Device: ${Build.MANUFACTURER} ${Build.MODEL}"))
        appendLine("Aether: ${AppState.aether.value}, конфигурация: ${AppState.activeConfig().title}")
        appendLine(trNow("Аргументы ByeDPI: ${AppState.activeConfig().args}", "ByeDPI arguments: ${AppState.activeConfig().args}"))
        appendLine("DNS: ${AppState.dns.value}; исключено приложений: ${AppState.bypassApps.value.size}")
        appendLine("Vanta: ${AppState.vanta.value}, порт ${AppState.vantaPort.value}")
        appendLine("Vanta DC: ${AppState.vantaDcIpOverrides.value}")
        appendLine(
            "Vanta CF: TLS ${if (AppState.vantaCfDisableTls.value) "off" else "on"}, " +
                "worker ${AppState.vantaCfWorkerDomain.value.ifEmpty { "auto" }}, " +
                "direct WS ${AppState.vantaPreferDirectWs.value}"
        )
        appendLine("Последний замер: ${AppState.lastProbeMs.value?.let { if (it < 0) "не удалось" else "$it мс" } ?: "нет"}")
        appendLine(trNow("--- последние строки журнала ---", "--- latest log lines ---"))
        AppLog.readLines(40).forEach { appendLine(it) }
    }
}
