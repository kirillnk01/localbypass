package com.localbypass.app.util

import com.localbypass.app.BuildConfig
import com.localbypass.app.state.trNow

/**
 * Разбор списка изменений из Google-документа.
 * Строки, начинающиеся с «-», становятся пунктами с иконкой раздела.
 */
object Changelog {

    data class Entry(
        val text: String,
        val icon: String,
        val heading: Boolean = false,
    )

    private val VERSION = Regex("""(\d+)\.(\d+)(?:\.(\d+))?""")

    /** Версия из текста документа: первое число вида 1.14.6. */
    fun versionOf(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val head = text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: return null
        return VERSION.find(head)?.value
    }

    /** Сравнение версий по числам: 1.14.6 новее 1.14.5, 1.15 новее 1.14.9. */
    fun isNewer(candidate: String?, current: String): Boolean {
        if (candidate.isNullOrBlank()) return false
        fun parts(v: String): List<Int> {
            val numbers = VERSION.find(v)?.value
                ?.split('.')
                ?.mapNotNull { it.toIntOrNull() }
                ?: return emptyList()
            return numbers + List(3 - numbers.size) { 0 }
        }
        val a = parts(candidate)
        val b = parts(current)
        if (a.isEmpty() || b.isEmpty()) return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun iconFor(text: String): String {
        val lower = text.lowercase()
        return when {
            listOf("исправ", "ошиб", "fix", "bug", "почин", "краш", "crash").any { it in lower } -> "🐛"
            listOf("нов", "добав", "new", "add", "появил", "представ").any { it in lower } -> "✨"
            else -> "🚀"
        }
    }

    /** Строки документа: заголовки и пункты. Пустые строки пропускаются. */
    fun parse(text: String?): List<Entry> {
        if (text.isNullOrBlank()) return emptyList()
        val entries = mutableListOf<Entry>()
        var sectionIcon = "🚀"
        var firstLine = true
        text.replace("\r", "").lines().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty()) return@forEach
            // Первая строка документа — версия и кодовое имя: она уже показана заголовком экрана.
            if (firstLine) {
                firstLine = false
                if (line.length <= 64 && VERSION.containsMatchIn(line)) return@forEach
            }
            when {
                line.startsWith("-") || line.startsWith("•") || line.startsWith("*") -> {
                    val body = line.drop(1).trim()
                    if (body.isNotEmpty()) {
                        val own = iconFor(body)
                        entries += Entry(body, if (own == "🚀") sectionIcon else own)
                    }
                }
                line.endsWith(":") || line.length <= 48 -> {
                    // Короткая строка без маркера — заголовок раздела
                    sectionIcon = iconFor(line)
                    entries += Entry(line.trimEnd(':'), sectionIcon, heading = true)
                }
                else -> entries += Entry(line, "🚀")
            }
        }
        return entries
    }

    /** Загрузка документа. В F-Droid и без сети — null, тогда используется текст релиза. */
    fun fetch(): String? = if (BuildConfig.FDROID) null else WhatsNewDoc.fetchText()

    /** Заголовок экрана: версия и кодовое имя, если документ их содержит. */
    fun title(text: String?, fallbackVersion: String): String {
        val first = text?.replace("\r", "")?.lineSequence()?.map { it.trim() }?.firstOrNull { it.isNotEmpty() }
        return if (first != null && VERSION.containsMatchIn(first) && first.length <= 64) first else fallbackVersion
    }

    fun empty(): Entry = Entry(
        trNow("Улучшения и исправления.", "Improvements and fixes."),
        "✨"
    )
}
