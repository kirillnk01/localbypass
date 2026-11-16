package com.localbypass.app.net

import com.localbypass.app.state.trNow
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket

/** Замеры задержки. Возвращают миллисекунды или null, если соединение не удалось. */
object Probe {

    /** TCP-подключение напрямую (для Vanta: до датацентра Telegram). */
    fun direct(host: String, port: Int, timeoutMs: Int = 4000): Long? = measure {
        Socket().use { it.connect(InetSocketAddress(host, port), timeoutMs) }
    }

    /** SOCKS5 CONNECT через локальный ByeDPI на 127.0.0.1:1080 (для Aether). */
    fun viaSocks(targetHost: String, targetPort: Int, socksPort: Int = 1080, timeoutMs: Int = 8000): Long? = measure {
        Socket().use { s ->
            s.soTimeout = timeoutMs
            s.connect(InetSocketAddress("127.0.0.1", socksPort), timeoutMs)
            val out = s.getOutputStream()
            val input = s.getInputStream()

            out.write(byteArrayOf(0x05, 0x01, 0x00))
            out.flush()
            val greeting = ByteArray(2)
            readFully(input, greeting)
            check(greeting[1].toInt() == 0) { trNow("SOCKS: метод не принят", "SOCKS: method not accepted") }

            val host = targetHost.toByteArray(Charsets.US_ASCII)
            val req = ByteArrayOutputStream()
            req.write(byteArrayOf(0x05, 0x01, 0x00, 0x03, host.size.toByte()))
            req.write(host)
            req.write(byteArrayOf((targetPort shr 8).toByte(), (targetPort and 0xFF).toByte()))
            out.write(req.toByteArray())
            out.flush()
            val reply = ByteArray(4)
            readFully(input, reply)
            check(reply[1].toInt() == 0) { trNow("SOCKS: код ответа ${reply[1]}", "SOCKS: response code ${reply[1]}") }
        }
    }

    private inline fun measure(block: () -> Unit): Long? = try {
        val start = System.nanoTime()
        block()
        (System.nanoTime() - start) / 1_000_000
    } catch (_: Exception) {
        null
    }

    private fun readFully(input: InputStream, buffer: ByteArray) {
        var offset = 0
        while (offset < buffer.size) {
            val n = input.read(buffer, offset, buffer.size - offset)
            check(n >= 0) { trNow("SOCKS: соединение закрыто", "SOCKS: connection closed") }
            offset += n
        }
    }
}
