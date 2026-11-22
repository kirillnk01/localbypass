package com.localbypass.app.core

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.awt.SystemTray
import java.awt.TrayIcon
import com.localbypass.app.state.AppLog
import java.io.ByteArrayInputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.security.SecureRandom
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import java.util.prefs.Preferences
import javax.imageio.ImageIO
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.swing.JFileChooser
import javax.swing.SwingUtilities
import javax.swing.filechooser.FileNameExtensionFilter

// ---------------------------------------------------------------------------
// Storage
// ---------------------------------------------------------------------------

private val preferencesStore: KeyValueStore by lazy { PreferencesStore() }

actual fun createKeyValueStore(): KeyValueStore = preferencesStore

private class PreferencesStore : KeyValueStore {

    private val prefs: Preferences = runCatching {
        Preferences.userRoot().node("com/localbypass/app")
    }.getOrElse {
        Preferences.userRoot().node("localbypass/fallback")
    }

    private val flushPending = AtomicBoolean(false)
    private val flusher = Executors.newSingleThreadExecutor { r ->
        Thread(r, "prefs-flush").apply { isDaemon = true }
    }

    init {
        // Preferences writes are in-memory first; flushing on every put was
        // making window resize / settings changes touch the disk many times.
        Runtime.getRuntime().addShutdownHook(Thread { runCatching { prefs.flush() } })
    }

    override fun get(key: String): String? = runCatching { prefs.get(key, null) }.getOrNull()

    override fun put(key: String, value: String?) {
        runCatching {
            if (value == null) prefs.remove(key) else prefs.put(key, value)
        }
        scheduleFlush()
    }

    private fun scheduleFlush() {
        if (!flushPending.compareAndSet(false, true)) return
        flusher.execute {
            try {
                Thread.sleep(400)
            } catch (_: InterruptedException) {
                return@execute
            }
            flushPending.set(false)
            runCatching { prefs.flush() }
        }
    }
}

// ---------------------------------------------------------------------------
// Platform information
// ---------------------------------------------------------------------------

actual fun platformOs(): DesktopOs {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    return when {
        os.contains("win") -> DesktopOs.WINDOWS
        os.contains("mac") -> DesktopOs.MACOS
        os.contains("linux") -> DesktopOs.LINUX
        else -> DesktopOs.OTHER
    }
}

actual fun platformName(): String {
    val os = System.getProperty("os.name") ?: "Unknown"
    val version = System.getProperty("os.version") ?: ""
    val arch = System.getProperty("os.arch") ?: ""
    return listOf(os, version, arch).filter { it.isNotBlank() }.joinToString(" ")
}

actual fun appDataDir(): String {
    val home = System.getProperty("user.home") ?: "."
    val os = platformOs()
    val dir = when (os) {
        DesktopOs.WINDOWS -> {
            val local = System.getenv("LOCALAPPDATA")
            if (!local.isNullOrBlank()) File(local, "LocalBypass") else File(home, "AppData/Local/LocalBypass")
        }
        DesktopOs.MACOS -> File(home, "Library/Application Support/LocalBypass")
        else -> {
            val xdg = System.getenv("XDG_DATA_HOME")
            if (!xdg.isNullOrBlank()) File(xdg, "LocalBypass") else File(home, ".local/share/LocalBypass")
        }
    }
    dir.mkdirs()
    return dir.absolutePath
}

// ---------------------------------------------------------------------------
// Resources and presets
// ---------------------------------------------------------------------------

actual fun readBundledText(path: String): String? =
    DopRuntime.readResource(path)?.let(DopRuntime::decodeText)

actual fun loadByeDpiConfigs(dopPath: String): List<ByeDpiConfig> {
    fun parseFile(file: File): List<ByeDpiConfig>? = runCatching {
        PresetParser.parse(DopRuntime.decodeText(file.readBytes()))
    }.getOrNull()?.takeIf { it.isNotEmpty() }

    val explicit = dopPath.trim()
    if (explicit.isNotEmpty()) {
        val target = File(explicit)
        val file = if (target.isDirectory) File(target, "presets.js") else target
        parseFile(file)?.let { return it }
    }

    DopRuntime.readResource("dop/presets.js")?.let { bytes ->
        val parsed = runCatching { PresetParser.parse(DopRuntime.decodeText(bytes)) }.getOrNull()
        if (!parsed.isNullOrEmpty()) return parsed
    }

    DopRuntime.devDopDir()?.let { dir ->
        parseFile(File(dir, "presets.js"))?.let { return it }
    }

    parseFile(File("dop/presets.js"))?.let { return it }
    return emptyList()
}

// ---------------------------------------------------------------------------
// External integration
// ---------------------------------------------------------------------------

actual fun openExternalUrl(url: String): Boolean {
    if (openWithDesktopBrowse(url)) return true
    return try {
        val command = when (platformOs()) {
            DesktopOs.WINDOWS -> listOf("rundll32", "url.dll,FileProtocolHandler", url)
            DesktopOs.MACOS -> listOf("open", url)
            else -> listOf("xdg-open", url)
        }
        ProcessBuilder(command).start().waitFor() == 0
    } catch (_: Throwable) {
        false
    }
}

private fun openWithDesktopBrowse(url: String): Boolean = try {
    if (Desktop.isDesktopSupported()) {
        val desktop = Desktop.getDesktop()
        if (desktop.isSupported(Desktop.Action.BROWSE)) {
            desktop.browse(URI(url))
            true
        } else {
            false
        }
    } else {
        false
    }
} catch (_: Throwable) {
    false
}

actual fun openInFileManager(path: String): Boolean {
    val requested = File(path)
    val file = if (requested.exists()) requested else requested.parentFile ?: requested
    if (!file.exists()) return false
    return try {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            Desktop.getDesktop().open(file)
            true
        } else {
            val command = when (platformOs()) {
                DesktopOs.WINDOWS -> listOf("explorer", file.absolutePath)
                DesktopOs.MACOS -> listOf("open", file.absolutePath)
                else -> listOf("xdg-open", file.absolutePath)
            }
            ProcessBuilder(command).start()
            true
        }
    } catch (_: Throwable) {
        false
    }
}

actual fun pickFile(title: String, extensions: List<String>): String? = onSwing {
    val chooser = JFileChooser().apply {
        dialogTitle = title
        fileSelectionMode = JFileChooser.FILES_ONLY
        if (extensions.isNotEmpty()) {
            fileFilter = FileNameExtensionFilter(extensions.joinToString(", "), *extensions.toTypedArray())
        }
    }
    if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
        chooser.selectedFile?.absolutePath
    } else {
        null
    }
}

actual fun pickDirectory(title: String): String? = onSwing {
    val chooser = JFileChooser().apply {
        dialogTitle = title
        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        isAcceptAllFileFilterUsed = false
    }
    if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
        chooser.selectedFile?.absolutePath
    } else {
        null
    }
}

private fun <T> onSwing(block: () -> T): T? {
    return try {
        if (SwingUtilities.isEventDispatchThread()) {
            block()
        } else {
            val result = AtomicReference<T>()
            val failure = AtomicReference<Throwable>()
            SwingUtilities.invokeAndWait {
                try {
                    result.set(block())
                } catch (t: Throwable) {
                    failure.set(t)
                }
            }
            failure.get()?.let { throw it }
            result.get()
        }
    } catch (_: Throwable) {
        null
    }
}

actual fun showNotification(title: String, body: String) {
    if (!SystemTray.isSupported()) return
    runCatching {
        val image = loadNotificationImage() ?: return
        val tray = SystemTray.getSystemTray()
        val icon = TrayIcon(image, "LocalBypass").apply { isImageAutoSize = true }
        tray.add(icon)
        icon.displayMessage(title, body, TrayIcon.MessageType.INFO)
        Thread {
            runCatching { Thread.sleep(6_000) }
            runCatching { tray.remove(icon) }
        }.apply { isDaemon = true }.start()
    }
}

private fun loadNotificationImage(): java.awt.Image? = runCatching {
    val bytes = DopRuntime.readResource("icon.png") ?: return null
    ImageIO.read(ByteArrayInputStream(bytes))
}.getOrNull()

// ---------------------------------------------------------------------------
// Time, random
// ---------------------------------------------------------------------------

private val secureRandom = SecureRandom()
private val clockFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

actual fun randomHex(bytes: Int): String {
    val data = ByteArray(bytes.coerceIn(1, 64))
    secureRandom.nextBytes(data)
    return buildString(data.size * 2) {
        data.forEach { byte ->
            val value = byte.toInt() and 0xFF
            append("0123456789abcdef"[value ushr 4])
            append("0123456789abcdef"[value and 0x0F])
        }
    }
}

actual fun nowMillis(): Long = System.currentTimeMillis()

actual fun formatClock(epochMillis: Long): String =
    clockFormatter.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))

// ---------------------------------------------------------------------------
// SOCKS probe
// ---------------------------------------------------------------------------

actual suspend fun probeSocks(
    host: String,
    targetPort: Int,
    socksPort: Int,
    timeoutMs: Int,
): Long? = withContext(Dispatchers.IO) {
    val started = System.nanoTime()
    try {
        Socket().use { socket ->
            socket.soTimeout = timeoutMs
            socket.tcpNoDelay = true
            socket.connect(InetSocketAddress("127.0.0.1", socksPort), timeoutMs)

            val out = socket.getOutputStream()
            val input = socket.getInputStream()

            // Greeting: SOCKS5, one method, "no authentication".
            out.write(byteArrayOf(0x05, 0x01, 0x00))
            out.flush()
            val greeting = ByteArray(2)
            readFully(input, greeting)
            if (greeting[0].toInt() != 0x05 || greeting[1].toInt() != 0x00) return@withContext null

            val hostBytes = host.toByteArray(Charsets.US_ASCII)
            val request = ByteArray(7 + hostBytes.size)
            request[0] = 0x05
            request[1] = 0x01
            request[2] = 0x00
            request[3] = 0x03
            request[4] = hostBytes.size.toByte()
            hostBytes.copyInto(request, 5)
            request[5 + hostBytes.size] = ((targetPort shr 8) and 0xFF).toByte()
            request[6 + hostBytes.size] = (targetPort and 0xFF).toByte()
            out.write(request)
            out.flush()

            val reply = ByteArray(4)
            readFully(input, reply)
            if (reply[0].toInt() != 0x05 || reply[1].toInt() != 0x00) return@withContext null

            when (reply[3].toInt()) {
                0x01 -> readFully(input, ByteArray(4 + 2))
                0x04 -> {
                    readFully(input, ByteArray(16))
                    readFully(input, ByteArray(2))
                }
                0x03 -> {
                    val length = ByteArray(1)
                    readFully(input, length)
                    readFully(input, ByteArray(length[0].toInt() + 2))
                }
                else -> return@withContext null
            }

            // A real TLS handshake proves that the tunnel actually carries traffic.
            val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
            val ssl = factory.createSocket(socket, host, targetPort, true) as SSLSocket
            ssl.soTimeout = timeoutMs
            val params = ssl.sslParameters
            params.serverNames = listOf(SNIHostName(host))
            params.endpointIdentificationAlgorithm = null
            ssl.sslParameters = params
            ssl.startHandshake()
            ssl.close()

            (System.nanoTime() - started) / 1_000_000
        }
    } catch (_: Throwable) {
        null
    }
}

private fun readFully(input: InputStream, buffer: ByteArray) {
    var offset = 0
    while (offset < buffer.size) {
        val read = input.read(buffer, offset, buffer.size - offset)
        if (read < 0) throw EOFException("Unexpected end of stream")
        offset += read
    }
}

// ---------------------------------------------------------------------------
// Desktop-only gestures and controllers
// ---------------------------------------------------------------------------

@OptIn(ExperimentalComposeUiApi::class)
actual fun Modifier.contextMenuGesture(onSecondaryClick: () -> Unit): Modifier =
    this.onPointerEvent(PointerEventType.Press) { event ->
        if (event.buttons.isSecondaryPressed) onSecondaryClick()
    }

actual fun createByeDpiController(
    scope: CoroutineScope,
    settings: SettingsRepository,
): ByeDpiController = ByeDpiManager(scope, settings)

actual fun createTgWsProxyController(
    scope: CoroutineScope,
    settings: SettingsRepository,
): TgWsProxyController = TgWsProxyManager(scope, settings)

/**
 * Enables the system-wide proxy for Aether.
 *
 * ciadpi is a SOCKS5-only server, while desktop system proxies expect HTTP
 * (Windows/Chromium even maps `socks=` to SOCKS4). Therefore the app starts a
 * local HTTP→SOCKS bridge and points the platform proxy at it instead of at
 * ciadpi itself: WinINET on Windows and `org.gnome.system.proxy` on Linux.
 */
actual fun setSystemProxy(enable: Boolean, port: Int) {
    if (DopRuntime.isWindows) {
        if (enable) {
            val httpPort = LocalProxyBridge.start(port)
            if (httpPort == null) {
                AppLog.e("SystemProxy", "HTTP-прокси не запустился, системный прокси не изменён")
                return
            }
            WindowsProxy.enable(httpPort)
        } else {
            WindowsProxy.disable()
            LocalProxyBridge.stop()
        }
        return
    }
    if (DopRuntime.isLinux) {
        if (enable) {
            val httpPort = LocalProxyBridge.start(port)
            if (httpPort == null) {
                AppLog.e("SystemProxy", "HTTP-прокси не запустился, системный прокси не изменён")
                return
            }
            LinuxProxy.enable(httpPort)
        } else {
            LinuxProxy.disable()
            LocalProxyBridge.stop()
        }
    }
}
