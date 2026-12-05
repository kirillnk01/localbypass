package androidx.core.app

import android.content.Context

/** The desktop application always shows its own windows and tray notifications. */
class NotificationManagerCompat private constructor(private val context: Context) {
    fun areNotificationsEnabled(): Boolean = true

    companion object {
        fun from(context: Context): NotificationManagerCompat = NotificationManagerCompat(context)
    }
}
