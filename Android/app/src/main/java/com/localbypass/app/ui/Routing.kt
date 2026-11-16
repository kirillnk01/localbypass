package com.localbypass.app.ui

import com.localbypass.app.state.trNow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import com.localbypass.app.state.AppState

/** Выбор языка интерфейса. */
@Composable
fun LanguageRow() {
    val lang by AppState.language.collectAsState()
    Column(Modifier.fillMaxWidth()) {
        Text(tr("Язык", "Language"), style = MaterialTheme.typography.titleSmall)
        ChoiceRow(
            listOf("auto" to tr("Авто", "Auto"), "ru" to trNow("Русский", "Russian"), "en" to "English"),
            lang,
        ) { AppState.setLanguage(it) }
    }
}
