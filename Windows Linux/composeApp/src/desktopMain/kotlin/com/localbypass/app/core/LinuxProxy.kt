package com.localbypass.app.core

import com.localbypass.app.state.AppLog
import java.util.concurrent.TimeUnit

/**
 * GNOME/GSettings system proxy support for Linux.
 *
 * Windows already points WinINET at the local HTTP bridge while Aether is on.
 * Linux desktop environments use different mechanisms; the most common one
 * (GNOME, Unity, Cinnamon, MATE, Budgie) is `org.gnome.system.proxy` through
 * `gsettings`. The previous values are snapshotted and restored when Aether
 * stops, and a stale proxy left by a crash is cleaned up on the next start.
 *
 * On KDE or a system without `gsettings` this is a no-op: the UI still shows the
 * local SOCKS/HTTP endpoint, so the proxy can be configured manually.
 */
object LinuxProxy {

    private const val SCHEMA = "org.gnome.system.proxy"

    private const val OWNED = "linuxproxy.owned"

    private val keys = listOf(
        "mode",
        "autoconfig-url",
        "ignore-hosts",
        "http host",
        "http port",
        "https host",
        "https port",
    )

    private val store: KeyValueStore by lazy { createKeyValueStore() }

    @Synchronized
    fun enable(httpPort: Int) {
        if (!DopRuntime.isLinux || httpPort <= 0) return
        if (!available()) {
            AppLog.i("SystemProxy", "gsettings недоступен: системный прокси Linux не изменён")
            return
        }
        if (!isGnomeLike()) {
            AppLog.i(
                "SystemProxy",
                "Рабочий стол ${System.getenv("XDG_CURRENT_DESKTOP") ?: "?"}: " +
                    "автонастройка прокси поддерживается только в GNOME-совместимых средах"
            )
            return
        }
        if (store.get(OWNED) != "1") {
            for (key in keys) {
                store.put(prefKey(key), gsettings("get", schemaFor(key), keyName(key)))
            }
            store.put(OWNED, "1")
        }
        // gsettings expects GVariant literals: strings in single quotes.
        set("mode", "'manual'")
        set("http host", "'127.0.0.1'")
        set("http port", httpPort.toString())
        set("https host", "'127.0.0.1'")
        set("https port", httpPort.toString())
        set("ignore-hosts", "['localhost', '127.0.0.0/8', '::1']")
        AppLog.i("SystemProxy", "Системный прокси Linux включён: 127.0.0.1:$httpPort")
    }

    /** Restores the snapshot taken by [enable]. Does nothing when the proxy is not ours. */
    @Synchronized
    fun disable() {
        if (!DopRuntime.isLinux) return
        if (store.get(OWNED) != "1") return
        for (key in keys) {
            val saved = store.get(prefKey(key))
            if (saved == null) {
                gsettings("reset", schemaFor(key), keyName(key))
            } else {
                gsettings("set", schemaFor(key), keyName(key), saved)
            }
            store.put(prefKey(key), null)
        }
        store.put(OWNED, null)
        AppLog.i("SystemProxy", "Системный прокси Linux восстановлен")
    }

    /** Restores a proxy left behind by a previous run. */
    @Synchronized
    fun cleanupStale() {
        if (!DopRuntime.isLinux) return
        if (store.get(OWNED) == "1") {
            AppLog.i("SystemProxy", "Найден прокси прошлого запуска, восстанавливаю настройки Linux")
            disable()
        }
    }

    private fun available(): Boolean = runCatching {
        DopRuntime.isLinux && gsettings("--version") != null
    }.getOrDefault(false)

    private fun isGnomeLike(): Boolean {
        val desktop = listOf(
            System.getenv("XDG_CURRENT_DESKTOP"),
            System.getenv("XDG_SESSION_DESKTOP"),
            System.getenv("DESKTOP_SESSION"),
        ).joinToString(":").lowercase()
        if (desktop.isBlank()) return true // no info: try gsettings
        return listOf("gnome", "unity", "cinnamon", "mate", "budgie").any { desktop.contains(it) }
    }

    private fun set(key: String, value: String) {
        gsettings("set", schemaFor(key), keyName(key), value)
    }

    private fun schemaFor(key: String): String =
        if (key.contains(' ')) "$SCHEMA.${key.substringBefore(' ')}" else SCHEMA

    private fun keyName(key: String): String = key.substringAfter(' ', key)

    private fun prefKey(key: String): String = "linuxproxy.$key"

    private fun gsettings(vararg args: String): String? = runCatching {
        val process = ProcessBuilder(listOf("gsettings") + args)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
        if (!process.waitFor(5, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            return@runCatching null
        }
        if (process.exitValue() != 0) null else output
    }.getOrNull()
}
