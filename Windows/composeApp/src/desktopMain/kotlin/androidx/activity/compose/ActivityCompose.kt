package androidx.activity.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.activity.result.contract.ActivityResultContract

/** Escape/Back handling shared with the desktop window. */
object BackDispatcher {
    private val handlers = mutableListOf<() -> Unit>()

    fun add(handler: () -> Unit) {
        synchronized(handlers) { handlers += handler }
    }

    fun remove(handler: () -> Unit) {
        synchronized(handlers) { handlers.remove(handler) }
    }

    fun dispatch(): Boolean {
        val handler = synchronized(handlers) { handlers.lastOrNull() } ?: return false
        handler()
        return true
    }
}

/**
 * Back navigation on desktop: the newest enabled handler is invoked when the
 * user presses Escape or the window requests a close.
 */
@Composable
fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    val current by rememberUpdatedState(onBack)
    DisposableEffect(enabled) {
        if (!enabled) return@DisposableEffect onDispose { }
        val handler: () -> Unit = { current() }
        BackDispatcher.add(handler)
        onDispose { BackDispatcher.remove(handler) }
    }
}

class ManagedActivityResultLauncher<I, O> internal constructor(
    private val execute: (I) -> Unit,
) {
    fun launch(input: I) = execute(input)
}

@Composable
fun <I, O> rememberLauncherForActivityResult(
    contract: ActivityResultContract<I, O>,
    onResult: (O) -> Unit,
): ManagedActivityResultLauncher<I, O> {
    val callback by rememberUpdatedState(onResult)
    return remember(contract) {
        ManagedActivityResultLauncher<I, O> { input ->
            contract.execute(input)?.let { callback(it) }
        }
    }
}
