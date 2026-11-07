package com.localbypass.app.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import com.localbypass.app.state.AppState
import com.localbypass.app.state.Status

/** Управляет флагом «экран не гаснет» у текущего окна: включён, только если настройка включена и Aether работает. */
@Composable
fun KeepScreenOn() {
    val view = LocalView.current
    val keep by AppState.keepScreenOn.collectAsState()
    val aether by AppState.aether.collectAsState()
    val active = keep && aether == Status.ON
    DisposableEffect(active) {
        view.keepScreenOn = active
        onDispose { view.keepScreenOn = false }
    }
}
