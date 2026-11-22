package com.localbypass.app.state

import android.content.Context
import android.content.Intent

/** Сервисы сообщают статус через broadcast: Aether работает в отдельном процессе. */
object StatusBus {
    const val ACTION = "com.localbypass.app.STATUS"
    const val EXTRA_KIND = "kind"
    const val EXTRA_STATUS = "status"
    const val EXTRA_ERROR = "error"
    const val EXTRA_SINCE = "since"
    const val EXTRA_RETRY = "retry"
    const val KIND_AETHER = "aether"
    const val KIND_VANTA = "vanta"

    fun send(
        context: Context,
        kind: String,
        status: Status,
        error: String? = null,
        since: Long = 0L,
        retryable: Boolean = false
    ) {
        context.sendBroadcast(
            Intent(ACTION)
                .setPackage(context.packageName)
                .putExtra(EXTRA_KIND, kind)
                .putExtra(EXTRA_STATUS, status.name)
                .putExtra(EXTRA_ERROR, error)
                .putExtra(EXTRA_SINCE, since)
                .putExtra(EXTRA_RETRY, retryable)
        )
    }
}
