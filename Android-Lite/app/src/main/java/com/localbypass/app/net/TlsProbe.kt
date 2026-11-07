package com.localbypass.app.net

import com.localbypass.app.state.trNow
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom

/**
 * Проверка сайта через ByeDPI (SOCKS5 на 127.0.0.1) с TLS ClientHello и именем сервера (SNI).
 * Блокировка DPI срабатывает именно на этом этапе, поэтому обычного TCP-подключения мало.
 * Структура ClientHello проверена на настоящем TLS-сервере: он отвечает ServerHello.
 */
object TlsProbe {

    private fun bytes(vararg v: Int): ByteArray = ByteArray(v.size) { v[it].toByte() }
    private fun u16(v: Int): ByteArray = byteArrayOf((v shr 8).toByte(), v.toByte())
    private fun u24(v: Int): ByteArray = byteArrayOf((v shr 16).toByte(), (v shr 8).toByte(), v.toByte())

    /** ClientHello (TLS 1.2) с SNI, supported_groups, signature_algorithms и ec_point_formats. */
    fun clientHello(host: String): ByteArray {
        val name = host.toByteArray(Charsets.US_ASCII)
        val n = name.size
        val sni = ByteArrayOutputStream().apply {
            write(u16(0x0000)); write(u16(n + 5))
            write(u16(n + 3)); write(0x00)
            write(u16(n)); write(name)
        }.toByteArray()
        val sigalgs = bytes(0x00, 0x0d, 0x00, 0x08, 0x00, 0x06, 0x08, 0x04, 0x04, 0x01, 0x04, 0x03)
        val groups = bytes(0x00, 0x0a, 0x00, 0x06, 0x00, 0x04, 0x00, 0x17, 0x00, 0x1d)
        val ecpf = bytes(0x00, 0x0b, 0x00, 0x02, 0x01, 0x00)
        val exts = sni + sigalgs + groups + ecpf
        val random = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val body = ByteArrayOutputStream().apply {
            write(bytes(0x03, 0x03))
            write(random)
            write(0x00)                    // длина session id
            write(bytes(0x00, 0x02, 0xc0, 0x2f))  // ECDHE-RSA-AES128-GCM-SHA256
            write(bytes(0x01, 0x00))       // сжатие: без сжатия
            write(u16(exts.size))
            write(exts)
        }.toByteArray()
        val hs = byteArrayOf(0x01) + u24(body.size) + body
        return byteArrayOf(0x16, 0x03, 0x01) + u16(hs.size) + hs
    }

    private fun readN(input: InputStream, n: Int): ByteArray {
        val buf = ByteArray(n)
        var off = 0
        while (off < n) {
            val r = input.read(buf, off, n - off)
            if (r < 0) throw IOException(trNow("соединение оборвано", "connection dropped"))
            off += r
        }
        return buf
    }

    /** Ответ SOCKS5 на CONNECT: читаем полностью, включая адрес, иначе TLS-ответ сдвинется. */
    private fun readSocksReply(input: InputStream): Boolean {
        val head = readN(input, 4)
        if (head[1].toInt() != 0) return false
        when (head[3].toInt()) {
            0x01 -> readN(input, 4 + 2)
            0x04 -> readN(input, 16 + 2)
            0x03 -> readN(input, (readN(input, 1)[0].toInt() and 0xff) + 2)
            else -> readN(input, 2)
        }
        return true
    }

    /** Открылся ли сайт через ByeDPI на порту socksPort: миллисекунды или null. Вызывать вне главного потока. */
    fun check(host: String, socksPort: Int = 1080, timeoutMs: Int = 6000): Long? {
        return try {
            val t0 = System.nanoTime()
            val ok = Socket().use { s ->
                s.soTimeout = timeoutMs
                s.connect(InetSocketAddress("127.0.0.1", socksPort), timeoutMs)
                val out = s.getOutputStream()
                val input = s.getInputStream()
                out.write(bytes(0x05, 0x01, 0x00))
                out.flush()
                if (readN(input, 2)[1].toInt() != 0) return@use false
                val hb = host.toByteArray(Charsets.US_ASCII)
                out.write(bytes(0x05, 0x01, 0x00, 0x03) + byteArrayOf(hb.size.toByte()) + hb + u16(443))
                out.flush()
                if (!readSocksReply(input)) return@use false
                out.write(clientHello(host))
                out.flush()
                readN(input, 5)[0].toInt() == 0x16
            }
            if (ok) (System.nanoTime() - t0) / 1_000_000 else null
        } catch (_: Exception) {
            null
        }
    }
}
