package android.provider

import android.content.ContentResolver

/** The Android settings screens used by the ported UI do not exist on desktop. */
object Settings {
    const val ACTION_SETTINGS = "android.settings.SETTINGS"
    const val ACTION_APP_NOTIFICATION_SETTINGS = "android.settings.APP_NOTIFICATION_SETTINGS"
    const val ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS = "android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS"
    const val ACTION_MANAGE_UNKNOWN_APP_SOURCES = "android.settings.MANAGE_UNKNOWN_APP_SOURCES"
    const val ACTION_VPN_SETTINGS = "android.settings.VPN_SETTINGS"
    const val EXTRA_APP_PACKAGE = "android.provider.extra.APP_PACKAGE"

    object Global {
        fun getString(resolver: ContentResolver?, name: String): String? = null
    }

    object Secure {
        fun getString(resolver: ContentResolver?, name: String): String? = null
    }
}
