package com.localbypass.app.util

import com.localbypass.app.BuildConfig

import java.net.HttpURLConnection
import java.net.URL

/**
 * Объявление из Google-документа (доступ «все, у кого есть ссылка», читатель).
 * Пустой текст или любая ошибка означают, что объявления нет.
 */
object Announce {
    const val DOC_ID = "1OrQoWEDtJKn8kzjxrVfH7_Hv_TjIN-dWZGRX1AXlaTU"
    private const val EXPORT = "https://docs.google.com/document/d/$DOC_ID/export?format=txt"
    private const val MAX_LEN = 800

    fun parse(text: String?): String? {
        val t = text?.replace("\r", "")?.trim().orEmpty()
        if (t.isEmpty()) return null
        return if (t.length > MAX_LEN) t.take(MAX_LEN) + "…" else t
    }

    private var cached: String? = null
    private var cachedAt = 0L
    private const val CACHE_MS = 2 * 60_000L

    /** Загрузка текста. Любая ошибка — null. Вызывать вне главного потока. */
    @Synchronized
    fun fetch(): String? {
        val now = System.currentTimeMillis()
        cached?.let { if (now - cachedAt < CACHE_MS) return it }
        return fetchNetwork()?.also {
            cached = it
            cachedAt = now
        }
    }

    private fun fetchNetwork(): String? = if (BuildConfig.FDROID) null else try {
        val conn = (URL(EXPORT).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "LocalBypass")
        }
        try {
            if (conn.responseCode != 200) null else parse(conn.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
    } catch (_: Exception) {
        null
    }
}
