package com.localbypass.app.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.EOFException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/** Holds the application context; installed by MainActivity before the UI starts. */
object AndroidAppContext {

    @Volatile
    private var application: Context? = null

    fun install(context: Context) {
        application = context.applicationContext
    }

    val context: Context
        get() = application
            ?: throw IllegalStateException("AndroidAppContext.install() must be called first")
}

actual fun createKeyValueStore(): KeyValueStore =
    SharedPreferencesStore(AndroidAppContext.context.getSharedPreferences("localbypass", Context.MODE_PRIVATE))

private class SharedPreferencesStore(private val prefs: android.content.SharedPreferences) : KeyValueStore {
    override fun get(key: String): String? = prefs.getString(key, null)

    override fun put(key: String, value: String?) {
        prefs.edit().apply {
            if (value == null) remove(key) else putString(key, value)
        }.apply()
    }
}

actual fun platformOs(): DesktopOs = DesktopOs.ANDROID

actual fun platformName(): String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"

actual fun appDataDir(): String = AndroidAppContext.context.filesDir.absolutePath

actual fun readBundledText(path: String): String? = runCatching {
    AndroidAppContext.context.assets.open(path.removePrefix("/")).use { it.readBytes() }
        .toString(Charsets.UTF_8)
}.getOrNull()

actual fun loadByeDpiConfigs(dopPath: String): List<ByeDpiConfig> {
    val text = readBundledText("dop/presets.js") ?: return emptyList()
    return runCatching { PresetParser.parse(text) }.getOrDefault(emptyList())
}

actual fun openExternalUrl(url: String): Boolean = runCatching {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    AndroidAppContext.context.startActivity(intent)
    true
}.getOrDefault(false)

actual fun openInFileManager(path: String): Boolean = false

actual fun pickFile(title: String, extensions: List<String>): String? = null

actual fun pickDirectory(title: String): String? = null

actual fun showNotification(title: String, body: String) {
    // Notifications on Android are delivered by the original VPN application;
    // the desktop build owns the tray integration.
}

private val secureRandom = SecureRandom()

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
    SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(epochMillis))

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
            socket.connect(InetSocketAddress("127.0.0.1", socksPort), timeoutMs)
            val out = socket.getOutputStream()
            val input = socket.getInputStream()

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
                0x01 -> readFully(input, ByteArray(6))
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

actual fun Modifier.contextMenuGesture(onSecondaryClick: () -> Unit): Modifier = this

actual fun createByeDpiController(
    scope: CoroutineScope,
    settings: SettingsRepository,
): ByeDpiController = AndroidByeDpiController()

actual fun createTgWsProxyController(
    scope: CoroutineScope,
    settings: SettingsRepository,
): TgWsProxyController = AndroidTgWsProxyController(settings)

private class AndroidByeDpiController : ByeDpiController {
    private val _state = MutableStateFlow(ServiceState(status = Status.OFF))
    override val state: StateFlow<ServiceState> = _state
    private val _logs = MutableStateFlow<List<LogLine>>(emptyList())
    override val logs: StateFlow<List<LogLine>> = _logs

    override fun clearLogs() {
        _logs.value = emptyList()
    }

    override fun close() = Unit

    override fun start(config: ByeDpiConfig, preferredPort: Int) {
        _state.value = ServiceState(
            status = Status.ERROR,
            error = "На Android десктопный запуск ciadpi недоступен. Используйте VPN-версию.",
        )
    }

    override fun stop() {
        _state.value = ServiceState(status = Status.OFF)
    }

    override fun restart(config: ByeDpiConfig, preferredPort: Int) = start(config, preferredPort)
}

private class AndroidTgWsProxyController(
    private val settings: SettingsRepository,
) : TgWsProxyController {
    private val _state = MutableStateFlow(ServiceState(status = Status.OFF))
    override val state: StateFlow<ServiceState> = _state
    private val _logs = MutableStateFlow<List<LogLine>>(emptyList())
    override val logs: StateFlow<List<LogLine>> = _logs
    override val secret: StateFlow<String?> get() = settings.tgSecret

    override fun clearLogs() {
        _logs.value = emptyList()
    }

    override fun close() = Unit

    override fun start(preferredPort: Int) {
        // Аргументы собираются тем же общим генератором, что и на Desktop:
        // строка ниже попадает в журнал без секрета и показывает, с какими
        // флагами стартовало бы ядро (в KMP-сборке Android нативный модуль
        // tgwsproxy подключается отдельным APK-проектом).
        val args = VantaArgs.build(
            port = preferredPort,
            secret = settings.tgSecret.value,
            config = settings.vantaConfig(),
        )
        _logs.value = (_logs.value + LogLine(
            nowMillis(),
            LogLevel.INFO,
            "[TGWSproxy] ${VantaArgs.describe(args)}",
        )).takeLast(1_000)
        _state.value = ServiceState(
            status = Status.ERROR,
            error = "На Android десктопный запуск TGWSproxy недоступен. Используйте VPN-версию.",
        )
    }

    override fun stop() {
        _state.value = ServiceState(status = Status.OFF)
    }

    override fun restart(preferredPort: Int) = start(preferredPort)
}
