package com.localbypass.app.core

import com.localbypass.app.state.AppLog
import java.io.File

/**
 * Desktop replacement for the Android `BootReceiver`.
 *
 * The same "start Aether and Vanta on login" switch writes a per-user autostart
 * entry: a `.cmd` script in the Windows Startup folder or a `.desktop` file in
 * `~/.config/autostart`. Nothing is installed system-wide and no elevation is
 * required.
 */
object Autostart {

    private const val WINDOWS_FILE = "LocalBypass.cmd"
    private const val LINUX_FILE = "localbypass.desktop"

    @Volatile private var warned = false

    fun setEnabled(enabled: Boolean) {
        runCatching {
            if (DopRuntime.isWindows) windows(enabled) else linux(enabled)
        }.onFailure {
            AppLog.e("Autostart", "autostart($enabled): ${it.message}")
        }
    }

    /** Whether the per-user login entry currently exists. */
    fun isEnabled(): Boolean = runCatching {
        val target = if (DopRuntime.isWindows) File(startupDir(), WINDOWS_FILE)
        else File(System.getProperty("user.home"), ".config/autostart/$LINUX_FILE")
        target.isFile
    }.getOrDefault(false)

    /** The executable to launch on login, or null when the app runs from Gradle. */
    private fun launcher(): File? {
        val command = ProcessHandle.current().info().command().orElse(null)
        if (command != null) {
            val name = File(command).name.lowercase()
            if (!name.startsWith("java")) {
                val file = File(command)
                if (file.isFile && file.canExecute()) return file
            }
        }
        // Packaged image: <root>/bin/LocalBypass (Linux) or <root>/LocalBypass.exe (Windows).
        var dir: File? = File(DesktopHost.installPath()).let { if (it.isDirectory) it else it.parentFile }
        repeat(4) {
            val current = dir ?: return null
            val candidate = if (DopRuntime.isWindows) File(current, "LocalBypass.exe") else File(current, "bin/LocalBypass")
            if (candidate.isFile) return candidate
            dir = current.parentFile
        }
        return null
    }

    private fun startupDir(): File {
        val appData = System.getenv("APPDATA")
            ?: File(System.getProperty("user.home"), "AppData/Roaming").absolutePath
        return File(appData, "Microsoft/Windows/Start Menu/Programs/Startup")
    }

    private fun windows(enabled: Boolean) {
        val target = File(startupDir(), WINDOWS_FILE)
        if (!enabled) {
            target.delete()
            return
        }
        val exe = launcher()
        if (exe == null) {
            warnOnce()
            return
        }
        target.parentFile?.mkdirs()
        target.writeText(
            "@echo off\r\n" +
                "start \"\" \"${exe.absolutePath}\" --autostart\r\n"
        )
    }

    private fun linux(enabled: Boolean) {
        val target = File(System.getProperty("user.home"), ".config/autostart/$LINUX_FILE")
        if (!enabled) {
            target.delete()
            return
        }
        val exe = launcher()
        if (exe == null) {
            warnOnce()
            return
        }
        target.parentFile?.mkdirs()
        target.writeText(
            """
            [Desktop Entry]
            Type=Application
            Name=LocalBypass
            Comment=ByeDPI and TGWSproxy client
            Exec="${exe.absolutePath}" --autostart
            Terminal=false
            X-GNOME-Autostart-enabled=true
            """.trimIndent() + "\n"
        )
    }

    private fun warnOnce() {
        if (warned) return
        warned = true
        AppLog.i("Autostart", "Автозапуск доступен только для собранного приложения (не из Gradle)")
    }
}
