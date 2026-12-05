package com.localbypass.app.core

import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import java.awt.GraphicsEnvironment

/** Persists window size, position and placement between launches. */
class WindowStateStore(private val store: KeyValueStore) {

    data class Saved(
        val size: DpSize,
        val position: WindowPosition,
        val placement: WindowPlacement,
    )

    fun load(): Saved? {
        val width = store.get(KEY_WIDTH)?.toFloatOrNull() ?: return null
        val height = store.get(KEY_HEIGHT)?.toFloatOrNull() ?: return null
        if (width < 640f || height < 420f) return null

        val x = store.get(KEY_X)?.toFloatOrNull()
        val y = store.get(KEY_Y)?.toFloatOrNull()
        val position = if (x != null && y != null && isVisibleOnScreen(x, y)) {
            WindowPosition.Absolute(x.dp, y.dp)
        } else {
            WindowPosition(Alignment.Center)
        }

        val placement = store.get(KEY_PLACEMENT)
            ?.let { runCatching { WindowPlacement.valueOf(it) }.getOrNull() }
            ?: WindowPlacement.Floating

        return Saved(DpSize(width.dp, height.dp), position, placement)
    }

    fun save(state: WindowState) {
        store.put(KEY_WIDTH, state.size.width.value.toString())
        store.put(KEY_HEIGHT, state.size.height.value.toString())
        val position = state.position
        if (position is WindowPosition.Absolute) {
            store.put(KEY_X, position.x.value.toString())
            store.put(KEY_Y, position.y.value.toString())
        }
        // A minimized window is restored as a normal floating window on the next
        // launch: only the placement is persisted, while `isMinimized` lives on
        // the live WindowState and is never saved.
        store.put(KEY_PLACEMENT, state.placement.name)
    }

    private fun isVisibleOnScreen(x: Float, y: Float): Boolean = runCatching {
        val bounds = GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
        val onAnyScreen = GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.any { device ->
            val b = device.defaultConfiguration.bounds
            x + 160f > b.x && x < b.x + b.width - 160f &&
                y + 80f > b.y && y < b.y + b.height - 80f
        }
        onAnyScreen || (x > bounds.x - 400 && y > bounds.y - 400)
    }.getOrDefault(true)

    private companion object {
        const val KEY_WIDTH = "win.width"
        const val KEY_HEIGHT = "win.height"
        const val KEY_X = "win.x"
        const val KEY_Y = "win.y"
        const val KEY_PLACEMENT = "win.placement"
    }
}
