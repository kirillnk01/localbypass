package com.localbypass.app.core

import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope

interface KeyValueStore {
    fun get(key: String): String?
    fun put(key: String, value: String?)
}

expect fun createKeyValueStore(): KeyValueStore

expect fun platformOs(): DesktopOs

expect fun platformName(): String

expect fun appDataDir(): String

/** Reads a classpath/asset resource. Returns null when the resource is absent. */
expect fun readBundledText(path: String): String?

/** Loads ByeDPI presets from an explicit dop directory, or from bundled/dev dop. */
expect fun loadByeDpiConfigs(dopPath: String): List<ByeDpiConfig>

expect fun openExternalUrl(url: String): Boolean

expect fun openInFileManager(path: String): Boolean

expect fun pickFile(title: String, extensions: List<String>): String?

expect fun pickDirectory(title: String): String?

expect fun showNotification(title: String, body: String)

expect fun randomHex(bytes: Int): String

expect fun nowMillis(): Long

expect fun formatClock(epochMillis: Long): String

expect suspend fun probeSocks(
    host: String,
    targetPort: Int,
    socksPort: Int,
    timeoutMs: Int = 8000,
): Long?

/** Desktop right-click; a no-op on touch-only platforms. */
expect fun Modifier.contextMenuGesture(onSecondaryClick: () -> Unit): Modifier

/** Enables/disables the system-wide HTTP/SOCKS proxy that points at the local Aether endpoint. */
expect fun setSystemProxy(enable: Boolean, port: Int)

expect fun createByeDpiController(
    scope: CoroutineScope,
    settings: SettingsRepository,
): ByeDpiController

expect fun createTgWsProxyController(
    scope: CoroutineScope,
    settings: SettingsRepository,
): TgWsProxyController
