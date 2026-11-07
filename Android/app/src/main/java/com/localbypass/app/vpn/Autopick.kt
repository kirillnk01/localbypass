package com.localbypass.app.vpn

import com.localbypass.app.state.trNow
import android.content.Context
import com.localbypass.app.net.TlsProbe
import com.localbypass.app.state.AppState
import com.localbypass.app.state.Status
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Автоподбор рабочей конфигурации. Каждую конфигурацию запускаем через Aether, проверяем сайты с TLS
 * и выключаем. Побеждает та, через которую открылось больше всего сайтов, при равенстве — самая быстрая.
 * Текущая конфигурация пользователя восстанавливается, если подбор не дошёл до конца.
 */
object Autopick {
    /** Сайты, которые часто блокируют. Конфигурация должна открывать их все, чтобы считаться лучшей. */
    val HOSTS = listOf("www.youtube.com", "www.instagram.com", "discord.com")
    private const val PENALTY_MS = 6000L
    private const val START_TIMEOUT_MS = 15_000L
    private const val STOP_TIMEOUT_MS = 8_000L

    data class Row(val id: String, val title: String, val okHosts: Int, val totalMs: Long)
    data class Result(val best: Row?, val rows: List<Row>, val error: String?)

    suspend fun run(context: Context, onProgress: (Int, Int, String) -> Unit): Result {
        if (!AetherController.isVpnPrepared(context)) {
            return Result(null, emptyList(), trNow("Сначала включите Aether один раз: Android спросит разрешение на VPN.", "Turn on Aether once first: Android will ask for VPN permission."))
        }
        val now = AppState.aether.value
        if (now != Status.OFF && now != Status.ERROR) {
            return Result(null, emptyList(), trNow("Сначала выключите Aether.", "Turn off Aether first."))
        }
        val original = AppState.aetherPreset.value
        val presets = AetherPresets.builtin
        val rows = mutableListOf<Row>()
        try {
            presets.forEachIndexed { i, p ->
                onProgress(i + 1, presets.size, p.name)
                AppState.setPreset(p.id)
                AetherController.start(context)
                if (waitFor(Status.ON, START_TIMEOUT_MS)) {
                    var ok = 0
                    var total = 0L
                    for (host in HOSTS) {
                        val ms = withContext(Dispatchers.IO) { TlsProbe.check(host, 1080, 6000) }
                        if (ms != null) {
                            ok++
                            total += ms
                        } else {
                            total += PENALTY_MS
                        }
                    }
                    rows += Row(p.id, p.name, ok, total)
                }
                AetherController.stop(context)
                waitFor(Status.OFF, STOP_TIMEOUT_MS)
            }
        } finally {
            if (AppState.aether.value != Status.OFF) AetherController.stop(context)
            AppState.setPreset(original)
        }
        val best = rows
            .sortedWith(compareByDescending<Row> { it.okHosts }.thenBy { it.totalMs })
            .firstOrNull()
            ?.takeIf { it.okHosts > 0 }
        if (best != null) AppState.setPreset(best.id)
        return Result(best, rows, if (best == null) trNow("Ни одна конфигурация не открыла сайты.", "No configuration opened the sites.") else null)
    }

    private suspend fun waitFor(target: Status, timeoutMs: Long): Boolean {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            val s = AppState.aether.value
            if (s == target) return true
            if (target == Status.ON && s == Status.ERROR) return false
            delay(200)
        }
        return AppState.aether.value == target
    }
}
