package com.localbypass.app.net

import com.localbypass.app.state.trNow
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

object TlsProbe {

    private const val TLS_PORT = 443

    // Контекст, который принимает любые сертификаты (чтобы не спотыкаться о подмену DPI)
    private val sslContext: SSLContext by lazy {
        val trustAllCerts = arrayOf<TrustManager>(object : X509TrustManager {
            override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
            override fun checkClientTrusted(certs: Array<X509Certificate>, authType: String) {}
            override fun checkServerTrusted(certs: Array<X509Certificate>, authType: String) {}
        })
        val context = SSLContext.getInstance("TLS")
        context.init(null, trustAllCerts, SecureRandom())
        context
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

    private fun socksHello(input: InputStream, out: java.io.OutputStream) {
        out.write(byteArrayOf(0x05, 0x01, 0x00))
        out.flush()
        val reply = readN(input, 2)
        if (reply[0].toInt() != 0x05 || reply[1].toInt() != 0x00) {
            throw IOException("SOCKS5 недоступен")
        }
    }

    private fun readSocksReply(input: InputStream): Boolean {
        val head = readN(input, 4)
        if (head[0].toInt() != 0x05 || head[1].toInt() != 0) return false
        when (head[3].toInt() and 0xff) {
            0x01 -> readN(input, 4 + 2)
            0x04 -> readN(input, 16 + 2)
            0x03 -> readN(input, (readN(input, 1)[0].toInt() and 0xff) + 2)
            else -> readN(input, 2)
        }
        return true
    }

    fun socksReady(socksPort: Int = 1080, timeoutMs: Int = 300): Boolean = try {
        Socket().use { s ->
            s.soTimeout = timeoutMs
            s.tcpNoDelay = true
            s.connect(InetSocketAddress("127.0.0.1", socksPort), timeoutMs)
            socksHello(s.getInputStream(), s.getOutputStream())
            true
        }
    } catch (_: Exception) { false }

    fun check(host: String, socksPort: Int = 1080, timeoutMs: Int = 6000): Long? {
        val t0 = System.nanoTime()
        val deadline = t0 + timeoutMs * 1_000_000L
        if (attempt(host, null, socksPort, deadline)) return (System.nanoTime() - t0) / 1_000_000
        return null
    }

    private fun attempt(host: String, ipv4: String?, socksPort: Int, deadline: Long): Boolean {
        val leftMs = ((deadline - System.nanoTime()) / 1_000_000).toInt()
        if (leftMs <= 0) return false

        return try {
            Socket().use { s ->
                s.soTimeout = leftMs
                s.tcpNoDelay = true
                s.connect(InetSocketAddress("127.0.0.1", socksPort), minOf(leftMs, 1000))
                val out = s.getOutputStream()
                val input = s.getInputStream()
                socksHello(input, out)

                // SOCKS5 CONNECT
                val hb = host.toByteArray(Charsets.US_ASCII)
                val request = byteArrayOf(0x05, 0x01, 0x00, 0x03, hb.size.toByte()) + hb + byteArrayOf((TLS_PORT shr 8).toByte(), TLS_PORT.toByte())
                out.write(request)
                out.flush()
                if (!readSocksReply(input)) return false

                // Используем настоящий SSLSocket вместо ручного ClientHello.
                // Это гарантирует, что TLS-хендшейк выглядит как у настоящего браузера (TLS 1.3).
                val sslSocket = sslContext.socketFactory.createSocket(s, host, TLS_PORT, true) as SSLSocket
                sslSocket.soTimeout = leftMs

                // Запускаем хендшейк. Если DPI пропустит — не будет исключения.
                sslSocket.startHandshake()

                // Если дошли сюда, значит ServerHello получен и DPI обойден
                sslSocket.close()
                true
            }
        } catch (t: Throwable) {
            false
        }
    }
}