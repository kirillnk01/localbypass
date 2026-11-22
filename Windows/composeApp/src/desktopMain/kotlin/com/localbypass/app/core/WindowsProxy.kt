package com.localbypass.app.core

import com.localbypass.app.state.AppLog
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Owns the Windows (WinINET) system proxy while Aether is running.
 *
 * The previous settings are snapshotted before the first change and restored when
 * Aether stops, so a user who already had a proxy configured gets it back. The
 * snapshot lives in the app preferences, which also lets the next launch clean up
 * after a crash: a proxy pointing at a dead loopback port is the reason "nothing
 * opens" after a forced shutdown.
 */
object WindowsProxy {

    private const val INTERNET_SETTINGS =
        "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Internet Settings"

    private const val OWNED = "sysproxy.owned"
    private const val PREV_ENABLE = "sysproxy.prev.enable"
    private const val PREV_SERVER = "sysproxy.prev.server"
    private const val PREV_OVERRIDE = "sysproxy.prev.override"
    private const val PREV_AUTOCONFIG = "sysproxy.prev.autoconfig"

    private const val RUN_ONCE = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\RunOnce"
    private const val RUN_ONCE_VALUE = "LocalBypassProxyCleanup"
    private const val RUN_ONCE_ARMED = "sysproxy.runonce"
    private const val CLEANUP_SCRIPT = "restore-proxy.cmd"

    private val store: KeyValueStore by lazy { createKeyValueStore() }

    @Volatile private var shuttingDown = false

    /**
     * Called by [Services.shutdown] before the final restore. The WinINET
     * broadcast is skipped because it starts PowerShell and can take seconds
     * while Windows is already shutting down; the registry change itself is
     * what matters.
     */
    fun prepareShutdown() {
        shuttingDown = true
    }

    /** Points the system proxy at the local HTTP bridge. No-op outside Windows. */
    @Synchronized
    fun enable(httpPort: Int) {
        if (!DopRuntime.isWindows || httpPort <= 0) return
        if (store.get(OWNED) != "1") {
            store.put(PREV_ENABLE, readValue("ProxyEnable"))
            store.put(PREV_SERVER, readValue("ProxyServer"))
            store.put(PREV_OVERRIDE, readValue("ProxyOverride"))
            store.put(PREV_AUTOCONFIG, readValue("AutoConfigURL"))
            store.put(OWNED, "1")
        }
        writeDword("ProxyEnable", "1")
        writeString("ProxyServer", "http=127.0.0.1:$httpPort;https=127.0.0.1:$httpPort")
        writeString("ProxyOverride", "<local>")
        // A PAC script has priority over the manual proxy, so it must be suspended
        // while Aether is active. The original value is restored in disable().
        deleteValue("AutoConfigURL")
        notifyWinInet()
        // A forced logoff/shutdown kills the JVM before shutdown hooks run.
        // RunOnce restores the snapshot at the next login, so the user never
        // starts a session with a proxy pointing at a dead loopback port.
        armCleanup()
        AppLog.i("SystemProxy", "Системный прокси включён: 127.0.0.1:$httpPort")
    }

    /** Restores the snapshot taken by [enable]. Does nothing when the proxy is not ours. */
    @Synchronized
    fun disable() {
        if (!DopRuntime.isWindows) return
        if (store.get(OWNED) != "1") {
            disarmCleanup()
            return
        }
        restore(PREV_ENABLE, "ProxyEnable")
        restore(PREV_SERVER, "ProxyServer")
        restore(PREV_OVERRIDE, "ProxyOverride")
        restore(PREV_AUTOCONFIG, "AutoConfigURL")
        store.put(OWNED, null)
        disarmCleanup()
        if (!shuttingDown) notifyWinInet()
        AppLog.i("SystemProxy", "Системный прокси восстановлен")
    }

    /**
     * Called once at startup. Restores a proxy left behind by a previous run and
     * removes the broken `127.0.0.1:1080` value older builds wrote (an HTTP proxy
     * pointing at the SOCKS5 port, which breaks all browsing).
     */
    @Synchronized
    fun cleanupStale() {
        if (!DopRuntime.isWindows) return
        if (store.get(OWNED) == "1") {
            AppLog.i("SystemProxy", "Найден прокси прошлого запуска, восстанавливаю настройки")
            disable()
            return
        }
        // No proxy is owned by us: drop a RunOnce entry left by an older build
        // or a previous crash. It would only restore settings that are already
        // in place.
        disarmCleanup()
        val enabled = readValue("ProxyEnable")?.let { !it.equals("0", true) && !it.equals("0x0", true) } == true
        if (!enabled) return
        val server = readValue("ProxyServer")?.trim().orEmpty()
        val legacy = server == "127.0.0.1:1080" ||
            server == "127.0.0.1:1081" ||
            server == "socks=127.0.0.1:1080" ||
            (server.startsWith("http=127.0.0.1:") && server.contains(";https=127.0.0.1:"))
        if (legacy) {
            writeDword("ProxyEnable", "0")
            notifyWinInet()
            AppLog.i("SystemProxy", "Убран зависший прокси $server")
        }
    }

    private fun restore(key: String, valueName: String) {
        val saved = store.get(key)
        if (saved == null) {
            deleteValue(valueName)
        } else {
            when (valueName) {
                "ProxyEnable" -> writeDword(valueName, saved)
                else -> writeString(valueName, saved)
            }
        }
        store.put(key, null)
    }

    // -----------------------------------------------------------------------
    // Forced-shutdown safety net
    // -----------------------------------------------------------------------

    private fun cleanupScript(): File = File(appDataDir(), CLEANUP_SCRIPT)

    /**
     * Writes a tiny per-user RunOnce script that restores the proxy snapshot.
     * It is executed at the next logon only if LocalBypass is not running
     * (for example after a power loss or a forced logoff where shutdown hooks
     * never got a chance to run). It removes itself and the RunOnce entry.
     */
    private fun armCleanup() {
        runCatching {
            val script = cleanupScript()
            val prevEnable = store.get(PREV_ENABLE)?.trim().orEmpty().ifEmpty { "0" }
            val prevServer = store.get(PREV_SERVER)
            val prevOverride = store.get(PREV_OVERRIDE)
            val prevAutoConfig = store.get(PREV_AUTOCONFIG)
            script.writeText(
                buildString {
                    append("@echo off\r\n")
                    append("rem LocalBypass: restore the system proxy after a forced shutdown/logoff.\r\n")
                    append("reg delete \"$RUN_ONCE\" /v $RUN_ONCE_VALUE /f >NUL 2>&1\r\n")
                    append("tasklist /FI \"IMAGENAME eq LocalBypass.exe\" 2>NUL | find /I \"LocalBypass.exe\" >NUL\r\n")
                    append("if not errorlevel 1 ( del \"%~f0\" >NUL 2>&1 & exit /b 0 )\r\n")
                    append(restoreCommand("ProxyEnable", prevEnable, dword = true))
                    append(restoreCommand("ProxyServer", prevServer, dword = false))
                    append(restoreCommand("ProxyOverride", prevOverride, dword = false))
                    append(restoreCommand("AutoConfigURL", prevAutoConfig, dword = false))
                    append("del \"%~f0\" >NUL 2>&1\r\n")
                },
                Charsets.US_ASCII,
            )
            runReg(
                "add", RUN_ONCE,
                "/v", RUN_ONCE_VALUE,
                "/t", "REG_SZ",
                "/d", "cmd /c \"${script.absolutePath}\"",
                "/f",
            )
            store.put(RUN_ONCE_ARMED, "1")
        }.onFailure {
            AppLog.e("SystemProxy", "Не удалось подготовить восстановление прокси: ${it.message}")
        }
    }

    private fun disarmCleanup() {
        val armed = store.get(RUN_ONCE_ARMED) == "1"
        if (!armed && !cleanupScript().isFile) return
        runCatching {
            runReg("delete", RUN_ONCE, "/v", RUN_ONCE_VALUE, "/f")
            cleanupScript().delete()
            store.put(RUN_ONCE_ARMED, null)
        }
    }

    private fun restoreCommand(name: String, value: String?, dword: Boolean): String {
        if (value == null) {
            return "reg delete \"$INTERNET_SETTINGS\" /v $name /f >NUL 2>&1\r\n"
        }
        val type = if (dword) "REG_DWORD" else "REG_SZ"
        val data = if (dword) value else cmdEscape(value)
        return "reg add \"$INTERNET_SETTINGS\" /v $name /t $type /d \"$data\" /f >NUL 2>&1\r\n"
    }

    /** `%` is expanded even inside quotes by cmd.exe. */
    private fun cmdEscape(value: String): String =
        value.replace("%", "%%").replace("\"", "\\\"")

    private fun readValue(name: String): String? {
        val output = runReg("query", INTERNET_SETTINGS, "/v", name) ?: return null
        val line = output.lineSequence().firstOrNull { it.contains(name, ignoreCase = true) } ?: return null
        val match = Regex("""\bREG_[A-Z_]+\s+(.+)$""").find(line.trim()) ?: return null
        return match.groupValues[1].trim()
    }

    private fun writeString(name: String, value: String) {
        runReg("add", INTERNET_SETTINGS, "/v", name, "/t", "REG_SZ", "/d", value, "/f")
    }

    private fun writeDword(name: String, value: String) {
        runReg("add", INTERNET_SETTINGS, "/v", name, "/t", "REG_DWORD", "/d", value, "/f")
    }

    private fun deleteValue(name: String) {
        runReg("delete", INTERNET_SETTINGS, "/v", name, "/f")
    }

    private fun runReg(vararg args: String): String? = runCatching {
        val process = ProcessBuilder(listOf("reg") + args)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        if (!process.waitFor(10, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            return@runCatching null
        }
        output
    }.onFailure { AppLog.e("SystemProxy", "reg ${args.joinToString(" ")}: ${it.message}") }.getOrNull()

    /**
     * Tells WinINET that the proxy settings changed. Chromium polls the registry,
     * but classic WinINET applications only react to this notification.
     */
    private fun notifyWinInet() {
        runCatching {
            val script = buildString {
                append("Add-Type -Namespace LocalBypass -Name WinInet -MemberDefinition ")
                append("'[DllImport(\"wininet.dll\", SetLastError=true)] ")
                append("public static extern bool InternetSetOption(IntPtr h, int o, IntPtr b, int l);';")
                append("[void][LocalBypass.WinInet]::InternetSetOption([IntPtr]::Zero, 39, [IntPtr]::Zero, 0);")
                append("[void][LocalBypass.WinInet]::InternetSetOption([IntPtr]::Zero, 37, [IntPtr]::Zero, 0)")
            }
            val process = ProcessBuilder(
                "powershell", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-Command", script
            ).redirectErrorStream(true).start()
            process.inputStream.bufferedReader().use { it.readText() }
            if (!process.waitFor(8, TimeUnit.SECONDS)) process.destroyForcibly()
        }.onFailure { AppLog.e("SystemProxy", "Не удалось уведомить WinINET: ${it.message}") }
    }
}
