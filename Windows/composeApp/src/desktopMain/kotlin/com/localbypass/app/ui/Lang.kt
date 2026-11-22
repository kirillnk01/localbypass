package com.localbypass.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.localbypass.app.state.AppState
import com.localbypass.app.state.useEnglish
import java.util.Locale

/** Текст на текущем языке. Переключается сразу при смене языка. */
@Composable
fun tr(ru: String, en: String): String {
    val mode by AppState.language.collectAsState()
    return if (useEnglish(mode)) en else ru
}

