package com.localbypass.app.core

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.View
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.awt.Desktop
import java.io.File

/**
 * Single desktop process host: the application context, clipboard, window view,
 * install timestamps and the snackbar channel used by `Toast`.
 */
object DesktopHost {

    val context: Context by lazy { Context() }
    val view: View by lazy { View() }
    val clipboard: ClipboardManager by lazy { ClipboardManager() }

    private val toastFlow = MutableStateFlow<String?>(null)
    val toasts: StateFlow<String?> = toastFlow.asStateFlow()

    fun toast(message: String) {
        toastFlow.value = message
    }

    fun consumeToast() {
        toastFlow.value = null
    }

    private val prefs by lazy { context.getSharedPreferences("desktop_host", Context.MODE_PRIVATE) }

    fun markLaunch() {
        val now = System.currentTimeMillis()
        val editor = prefs.edit()
        if (!prefs.contains("install.first")) editor.putLong("install.first", now)
        editor.putLong("install.last", now).apply()
    }

    fun firstInstallTime(): Long = prefs.getLong("install.first", System.currentTimeMillis())

    fun lastLaunchTime(): Long = prefs.getLong("install.last", System.currentTimeMillis())

    fun installPath(): String = runCatching {
        File(DesktopHost::class.java.protectionDomain.codeSource.location.toURI()).absolutePath
    }.getOrDefault(System.getProperty("user.dir") ?: ".")

    /** Installer distributed next to the app (MSI/EXE), or the install folder otherwise. */
    fun installerOrInstallPath(): String {
        val location = File(installPath())
        val dir = if (location.isDirectory) location else location.parentFile
        val installer = dir?.listFiles()?.firstOrNull {
            it.isFile && (it.name.endsWith(".msi", true) || it.name.endsWith(".exe", true)) &&
                it.name.contains("LocalBypass", ignoreCase = true)
        }
        return installer?.absolutePath ?: location.absolutePath
    }

    /** Executes an `Intent` with desktop semantics. */
    fun startIntent(intent: Intent) {
        when (intent.getAction()) {
            Intent.ACTION_VIEW -> {
                val uri = intent.getData() ?: return
                if (!openUri(uri.raw)) throw ActivityNotFoundException(uri.raw)
            }

            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (text != null) {
                    clipboard.setPrimaryClip(ClipData.newPlainText("LocalBypass", text))
                    toast(text)
                }
            }

            Intent.ACTION_CHOOSER -> {
                // A chooser is a wrapper: run the intent it carries.
                val target = intent.getIntentExtra("android.intent.extra.INTENT") ?: return
                startIntent(target)
            }

            else -> Unit
        }
    }

    private fun openUri(raw: String): Boolean {
        val scheme = raw.substringBefore(':', "").lowercase()
        return when (scheme) {
            "http", "https" -> openExternalUrl(raw)
            "file" -> runCatching {
                val file = File(java.net.URI(raw))
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                    Desktop.getDesktop().open(file)
                    true
                } else {
                    false
                }
            }.getOrDefault(false)

            "tg" -> openTelegram(raw)
            "package" -> true
            else -> false
        }
    }

    private fun openTelegram(raw: String): Boolean {
        val registered = runCatching {
            val process = ProcessBuilder("reg", "query", "HKEY_CLASSES_ROOT\\tg").redirectErrorStream(true).start()
            process.inputStream.bufferedReader().use { it.readText() }
            process.waitFor() == 0
        }.getOrDefault(false)
        if (!registered) return false
        return runCatching {
            val command = if (DopRuntime.isWindows) {
                listOf("rundll32", "url.dll,FileProtocolHandler", raw)
            } else {
                listOf("xdg-open", raw)
            }
            ProcessBuilder(command).start().waitFor() == 0
        }.getOrDefault(false)
    }
}
