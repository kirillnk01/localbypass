package com.localbypass.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.localbypass.app.core.AndroidAppContext
import com.localbypass.app.core.AppController
import com.localbypass.app.core.SettingsRepository
import com.localbypass.app.core.createByeDpiController
import com.localbypass.app.core.createKeyValueStore
import com.localbypass.app.core.createTgWsProxyController
import com.localbypass.app.ui.LocalBypassApp

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AndroidAppContext.install(applicationContext)

        setContent {
            val settings = remember { SettingsRepository(createKeyValueStore()) }
            val scope = rememberCoroutineScope()
            val controller = remember {
                AppController(
                    settings = settings,
                    byeDpi = createByeDpiController(scope, settings),
                    tgWs = createTgWsProxyController(scope, settings),
                    scope = scope,
                )
            }

            DisposableEffect(Unit) {
                onDispose { controller.dispose() }
            }

            LocalBypassApp(controller, trayAvailable = false)
        }
    }
}
