package com.localbypass.app.state

import java.util.Locale

/** Английский или русский: при «auto» — по языку системы (не русский → английский). */
fun useEnglish(mode: String): Boolean = when (mode) {
    "en" -> true
    "ru" -> false
    else -> Locale.getDefault().language != "ru"
}

/** Текст на текущем языке для мест вне композиции: тосты, уведомления, описания данных. */
fun trNow(ru: String, en: String): String = if (useEnglish(AppState.language.value)) en else ru
