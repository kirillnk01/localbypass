package com.localbypass.app.util

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Раздача по локальной сети (Wi-Fi): APK текущей версии и (по желанию) резервная копия.
 * Сервер работает, пока открыто окно раздачи. Считает полные скачивания APK.
 */
object LocalShare {
    const val PORT = 8765

    @Volatile private var server: ServerSocket? = null
    @Volatile private var apk: String? = null

    /** Путь к резервной копии для раздачи (null — не раздаём). */
    @Volatile var backup: String? = null

    private val counter = MutableStateFlow(0)

    /** Сколько раз начали скачивать APK (счётчик растёт в момент начала отдачи файла). */
    val downloads: StateFlow<Int> = counter.asStateFlow()

    /** IPv4-адрес телефона в локальной сети (Wi-Fi). */
    fun ipAddress(): String? {
        try {
            val ifs = NetworkInterface.getNetworkInterfaces() ?: return null
            while (ifs.hasMoreElements()) {
                val addrs = ifs.nextElement().inetAddresses
                while (addrs.hasMoreElements()) {
                    val a = addrs.nextElement()
                    if (!a.isLoopbackAddress && a is Inet4Address && a.isSiteLocalAddress) return a.hostAddress
                }
            }
        } catch (_: Exception) {
        }
        return null
    }

    /** Запускает раздачу. Возвращает базовый адрес вида http://IP:8765 или null, если нет сети или порт занят. */
    fun start(apkPath: String?): String? {
        stop()
        val ip = ipAddress() ?: return null
        val ss = try { ServerSocket(PORT) } catch (_: Exception) { return null }
        server = ss
        apk = apkPath
        counter.value = 0
        Thread({
            try {
                while (!ss.isClosed) {
                    val client = ss.accept()
                    Thread({ serve(client) }, "share-client").start()
                }
            } catch (_: Exception) {
            }
        }, "share-server").start()
        return "http://$ip:$PORT"
    }

    private fun serve(socket: Socket) {
        socket.use { s ->
            try {
                val reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.US_ASCII))
                val first = reader.readLine() ?: return
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                }
                val path = first.split(" ").getOrNull(1)?.substringBefore('?') ?: "/"
                val isBackup = path == "/backup.zip"
                val file: File? = if (isBackup) backup?.let { File(it) } else apk?.let { File(it) }
                val out = s.getOutputStream()
                if (file == null || !file.exists()) {
                    out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(Charsets.US_ASCII))
                    out.flush()
                    return
                }
                val type = if (isBackup) "application/zip" else when (file.extension.lowercase()) {
                    "msi" -> "application/x-msi"
                    "exe" -> "application/vnd.microsoft.portable-executable"
                    else -> "application/vnd.android.package-archive"
                }
                val name = if (isBackup) "LocalBypass-backup.zip" else when (file.extension.lowercase()) {
                    "msi", "exe" -> file.name
                    else -> "LocalBypass.apk"
                }
                val header = "HTTP/1.1 200 OK\r\n" +
                    "Content-Type: $type\r\n" +
                    "Content-Length: ${file.length()}\r\n" +
                    "Content-Disposition: attachment; filename=\"$name\"\r\n" +
                    "Connection: close\r\n\r\n"
                // Скачивание началось: сообщаем экрану раздачи сразу, не дожидаясь конца
                counter.value = counter.value + 1
                out.write(header.toByteArray(Charsets.US_ASCII))
                FileInputStream(file).use { it.copyTo(out) }
                out.flush()
            } catch (_: Exception) {
            }
        }
    }

    fun stop() {
        try { server?.close() } catch (_: Exception) {
        }
        server = null
    }

    /** QR-код с текстом (чёрный на белом). */
    fun qrBitmap(text: String, size: Int): Bitmap {
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                pixels[y * size + x] = if (matrix.get(x, y)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }
}
