package com.localbypass.app.vpn

import android.content.Context
import com.localbypass.app.core.Services
import com.localbypass.app.state.AppLog
import com.localbypass.app.state.AppState
import com.localbypass.app.state.trNow
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Desktop replacement for the Android foreground service that ran autopick.
 * The selection algorithm itself is the ported Android one.
 */
object AutopickService {

    private const val TAG = "Autopick"

    @Volatile private var stopRequested = false
    private var job: Job? = null

    fun start(
        context: Context,
        groups: Set<Autopick.Group>,
        threshold: Int,
        fullScan: Boolean,
    ) {
        if (job?.isActive == true) return
        stopRequested = false
        AppState.autopickRunning.value = true
        AppState.autopickPercent.value = 0
        AppState.autopickProgress.value = trNow("Готовлю проверку…", "Preparing the check…")

        job = Services.scope.launch {
            AppLog.i(TAG, trNow("Автоподбор запущен", "Autopick started"))
            val result = runCatching {
                Autopick.run(
                    context = context,
                    groups = groups,
                    fullScan = fullScan,
                    minOkPercent = threshold,
                    isCancelled = { stopRequested },
                    onProgress = { progress ->
                        val percent = if (progress.total > 0) {
                            (progress.index * 100 / progress.total).coerceIn(0, 100)
                        } else {
                            0
                        }
                        val text = trNow(
                            "${progress.index} из ${progress.total}: ${progress.name}",
                            "${progress.index} of ${progress.total}: ${progress.name}"
                        )
                        AppState.autopickPercent.value = percent
                        AppState.autopickProgress.value = text
                    },
                )
            }.getOrElse { error ->
                AppLog.e(TAG, "Autopick: ${error.message}")
                Autopick.Result(null, emptyList(), error.message)
            }

            AppState.autopickRunning.value = false
            AppState.autopickProgress.value = ""
            AppState.autopickPercent.value = 0
            if (result.cancelled) {
                AppState.postMessage(trNow("Подбор остановлен", "Picking stopped"))
            } else if (result.best == null && result.error != null) {
                AppState.postMessage(result.error)
            }
            job = null
        }
    }

    fun stop(context: Context) {
        stopRequested = true
        job?.cancel()
        job = null
        AppState.autopickRunning.value = false
        AppState.autopickProgress.value = ""
        AppState.autopickPercent.value = 0
    }
}
