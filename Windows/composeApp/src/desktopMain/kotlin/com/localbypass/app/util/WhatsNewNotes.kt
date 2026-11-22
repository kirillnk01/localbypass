package com.localbypass.app.util

import com.localbypass.app.state.trNow

/** Короткие заметки о версии. Показываются один раз после обновления. */
object WhatsNew {
    fun notesFor(version: String): String = when (version) {
        "1.9.0" -> trNow("Тема по расписанию, пресеты DNS, сегодняшняя статистика, уведомление об ошибке запуска, сброс настроек и исправления: версия теперь показывается правильно, диалог обновления не перекрывает знакомство.", "Theme by schedule, DNS presets, today's statistics, a notification when startup fails, settings reset and fixes: the version is shown correctly and the update dialog no longer covers the introduction.")
        "1.8.0" -> trNow("Автообновление с GitLab, бета-версии по кнопке, пасхалки и сохранение таймера после выхода из приложения.", "Auto-update from GitLab, beta versions on demand, easter eggs and the timer kept after leaving the app.")
        else -> trNow("Улучшения и исправления.", "Improvements and fixes.")
    }
}
