package com.localbypass.app.util

import com.localbypass.app.BuildConfig

import com.localbypass.app.state.trNow
import com.localbypass.app.state.AppState
import java.net.HttpURLConnection
import java.net.URL

/** «Что нового» из Google-документа. Если документ недоступен — заметки релиза, иначе общая фраза. */
object WhatsNewDoc {
    const val DOC_ID = "14MFNqJIzh00csFN5F9tPuYMVXjlFbdIPY9GDwiyn2NE"
    private const val EXPORT = "https://docs.google.com/document/d/$DOC_ID/export?format=txt"

    private fun fetchDoc(): String? = if (BuildConfig.FDROID) null else try {
        val conn = (URL(EXPORT).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "LocalBypass")
        }
        try {
            if (conn.responseCode != 200) null else conn.inputStream.bufferedReader().use { it.readText() }.trim().takeIf { it.isNotEmpty() }
        } finally {
            conn.disconnect()
        }
    } catch (_: Exception) {
        null
    }

    /** Сохраняет текст «что нового» для версии. Вызывать в фоновом потоке. */
    fun save(version: String, releaseNotes: String) {
        val text = fetchDoc() ?: releaseNotes.trim().ifEmpty { trNow("Улучшения и исправления.", "Improvements and fixes.") }
        AppState.setWhatsNew(version, text)
    }

    private var cached: String? = null
    private var cachedAt = 0L
    private const val CACHE_MS = 10 * 60_000L

    /** Публичное чтение документа для экрана обновления и баннера в настройках. */
    @Synchronized
    fun fetchText(): String? {
        val now = System.currentTimeMillis()
        cached?.let { if (now - cachedAt < CACHE_MS) return it }
        return fetchDoc()?.also {
            cached = it
            cachedAt = now
        }
    }
}
