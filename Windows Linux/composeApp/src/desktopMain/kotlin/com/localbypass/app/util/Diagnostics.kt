package com.localbypass.app.util

import com.localbypass.app.core.Services
import com.localbypass.app.state.trNow
import com.localbypass.app.state.AppLog
import com.localbypass.app.state.AppState

/** Текст для поддержки. Секрет Vanta и ссылки туда не попадают. */
object Diagnostics {
    val APP_VERSION: String = com.localbypass.app.BuildConfig.VERSION_NAME

    fun build(): String = buildString {
        val os = System.getProperty("os.name").orEmpty()
        val osVersion = System.getProperty("os.version").orEmpty()
        val arch = System.getProperty("os.arch").orEmpty()
        appendLine("LocalBypass $APP_VERSION")
        appendLine("$os $osVersion ($arch), Java ${System.getProperty("java.version")}")
        appendLine("Aether: ${AppState.aether.value}, конфигурация: ${AppState.activeConfig().title}")
        appendLine(trNow("Аргументы ByeDPI: ${AppState.activeConfig().args}", "ByeDPI arguments: ${AppState.activeConfig().args}"))
        appendLine("DNS: ${AppState.dns.value}")
        appendLine("Vanta: ${AppState.vanta.value}, порт ${AppState.vantaPort.value}")
        appendLine("Vanta DC: ${Services.settings.vantaDcIpOverrides.value}")
        appendLine(
            "Vanta CF: TLS ${if (Services.settings.vantaCfDisableTls.value) "off" else "on"}, " +
                "worker ${Services.settings.vantaCfWorkerDomain.value.ifEmpty { "auto" }}, " +
                "direct WS ${Services.settings.vantaPreferDirectWs.value}"
        )
        appendLine("Последний замер: ${AppState.lastProbeMs.value?.let { if (it < 0) "не удалось" else "$it мс" } ?: "нет"}")
        appendLine(trNow("--- последние строки журнала ---", "--- latest log lines ---"))
        AppLog.readLines(40).forEach { appendLine(it) }
    }
}
