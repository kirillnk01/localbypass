package com.localbypass.app.core

import com.localbypass.app.state.AppLog
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Small loopback HTTP proxy that tunnels every request through the ciadpi SOCKS5
 * endpoint.
 *
 * Why it exists: ciadpi speaks SOCKS5 only, while the Windows system proxy is an
 * HTTP proxy setting. Chromium (Chrome, Edge, Discord, …) maps the `socks=` scheme
 * from the registry to SOCKS4, so pointing Windows directly at ciadpi makes every
 * browser request fail with "no internet". This bridge accepts a normal HTTP proxy
 * connection (CONNECT for HTTPS, absolute-form for plain HTTP), opens a SOCKS5
 * tunnel to ciadpi and pipes the bytes through.
 */
object LocalProxyBridge {

    private const val HEADER_LIMIT = 64 * 1024
    private const val HANDSHAKE_TIMEOUT_MS = 15_000

    @Volatile private var server: ServerSocket? = null
    @Volatile private var socksPort: Int = 0
    @Volatile private var running = false

    private val clients = ConcurrentHashMap.newKeySet<Socket>()
    private val pool = Executors.newCachedThreadPool { runnable ->
        Thread(runnable, "localbypass-proxy").apply { isDaemon = true }
    }

    val port: Int
        get() = server?.localPort ?: 0

    /** Starts the bridge (or reuses it when the SOCKS port did not change). Returns the HTTP port. */
    @Synchronized
    fun start(targetSocksPort: Int): Int? {
        if (targetSocksPort <= 0) return null
        val current = server
        if (running && current != null && !current.isClosed && socksPort == targetSocksPort) {
            return current.localPort
        }
        stop()
        socksPort = targetSocksPort
        return try {
            val socket = ServerSocket()
            socket.reuseAddress = true
            socket.bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0))
            server = socket
            running = true
            Thread({ acceptLoop(socket) }, "localbypass-proxy-accept").apply { isDaemon = true }.start()
            AppLog.i(
                "ProxyBridge",
                "HTTP-прокси 127.0.0.1:${socket.localPort} → SOCKS5 127.0.0.1:$targetSocksPort"
            )
            socket.localPort
        } catch (t: Throwable) {
            running = false
            server = null
            AppLog.e("ProxyBridge", "Не удалось запустить HTTP-прокси: ${t.message}")
            null
        }
    }

    @Synchronized
    fun stop() {
        running = false
        runCatching { server?.close() }
        server = null
        socksPort = 0
        for (client in clients) runCatching { client.close() }
        clients.clear()
    }

    private fun acceptLoop(socket: ServerSocket) {
        while (running && !socket.isClosed) {
            val client = try {
                socket.accept()
            } catch (_: Throwable) {
                break
            }
            clients += client
            runCatching { pool.execute { handle(client) } }
        }
    }

    private fun handle(client: Socket) {
        var upstream: Socket? = null
        try {
            client.soTimeout = HANDSHAKE_TIMEOUT_MS
            client.tcpNoDelay = true
            val clientIn = client.getInputStream()
            val clientOut = client.getOutputStream()

            val headerBytes = readHeaders(clientIn) ?: return
            val headerText = String(headerBytes, Charsets.ISO_8859_1)
            val requestLine = headerText.substringBefore("\r\n").substringBefore("\n")
            val parts = requestLine.split(' ').filter { it.isNotEmpty() }
            if (parts.size < 2) {
                clientOut.write(simpleResponse("400 Bad Request"))
                return
            }
            val method = parts[0]
            val target = parts[1]
            val version = parts.getOrElse(2) { "HTTP/1.1" }
            val headers = parseHeaders(headerText)

            if (method.equals("CONNECT", ignoreCase = true)) {
                val (host, port) = splitHostPort(target, 443)
                if (host.isBlank()) {
                    clientOut.write(simpleResponse("400 Bad Request"))
                    return
                }
                upstream = openSocksTunnel(host, port)
                client.soTimeout = 0
                clientOut.write("HTTP/1.1 200 Connection established\r\n\r\n".toByteArray(Charsets.ISO_8859_1))
                clientOut.flush()
                pipe(client, upstream)
                return
            }

            // Plain HTTP: absolute-form (proxy request) or origin-form with a Host header.
            val url = if (target.startsWith("http://", ignoreCase = true)) {
                runCatching { java.net.URI(target) }.getOrNull()
            } else {
                null
            }
            val host: String
            val port: Int
            val path: String
            if (url != null && !url.host.isNullOrBlank()) {
                host = url.host
                port = if (url.port > 0) url.port else 80
                path = buildString {
                    append(url.rawPath.ifBlank { "/" })
                    url.rawQuery?.let { append('?').append(it) }
                }
            } else {
                val hostHeader = headers.firstOrNull { it.first.equals("Host", ignoreCase = true) }?.second
                if (hostHeader.isNullOrBlank()) {
                    clientOut.write(simpleResponse("400 Bad Request"))
                    return
                }
                val (h, p) = splitHostPort(hostHeader, 80)
                host = h
                port = p
                path = target.ifBlank { "/" }
            }
            if (host.isBlank()) {
                clientOut.write(simpleResponse("400 Bad Request"))
                return
            }

            upstream = openSocksTunnel(host, port)
            client.soTimeout = 0

            val rewritten = buildString {
                append(method).append(' ').append(path).append(' ').append(version).append("\r\n")
                for ((name, value) in headers) {
                    if (name.equals("Proxy-Connection", ignoreCase = true) ||
                        name.equals("Proxy-Authorization", ignoreCase = true) ||
                        name.equals("Connection", ignoreCase = true)
                    ) {
                        continue
                    }
                    append(name).append(": ").append(value).append("\r\n")
                }
                append("Connection: close\r\n\r\n")
            }
            val upstreamOut = upstream.getOutputStream()
            upstreamOut.write(rewritten.toByteArray(Charsets.ISO_8859_1))
            upstreamOut.flush()
            pipe(client, upstream)
        } catch (t: Throwable) {
            runCatching { client.getOutputStream().write(simpleResponse("502 Bad Gateway")) }
            if (t !is IOException) AppLog.e("ProxyBridge", "Ошибка туннеля: ${t.message}")
        } finally {
            runCatching { upstream?.close() }
            runCatching { client.close() }
            clients -= client
            upstream?.let { clients -= it }
        }
    }

    /** Reads request headers byte by byte so the body stays in the socket for piping. */
    private fun readHeaders(input: InputStream): ByteArray? {
        val buffer = ByteArrayOutputStream(2048)
        var tail = 0
        while (buffer.size() < HEADER_LIMIT) {
            val b = input.read()
            if (b < 0) return null
            buffer.write(b)
            tail = (tail shl 8) or (b and 0xFF)
            if (tail == 0x0D0A0D0A || (tail and 0xFFFF) == 0x0A0A) return buffer.toByteArray()
        }
        return null
    }

    private fun parseHeaders(text: String): List<Pair<String, String>> {
        val lines = text.split(Regex("\r?\n"))
        val out = ArrayList<Pair<String, String>>(lines.size)
        for (line in lines.drop(1)) {
            if (line.isBlank()) break
            val index = line.indexOf(':')
            if (index <= 0) continue
            out += line.substring(0, index).trim() to line.substring(index + 1).trim()
        }
        return out
    }

    private fun splitHostPort(value: String, defaultPort: Int): Pair<String, Int> {
        val trimmed = value.trim()
        if (trimmed.startsWith("[")) {
            val end = trimmed.indexOf(']')
            if (end > 0) {
                val host = trimmed.substring(1, end)
                val rest = trimmed.substring(end + 1)
                val port = rest.removePrefix(":").toIntOrNull() ?: defaultPort
                return host to port
            }
        }
        val colon = trimmed.lastIndexOf(':')
        if (colon > 0 && trimmed.indexOf(':') == colon) {
            val port = trimmed.substring(colon + 1).toIntOrNull()
            if (port != null) return trimmed.substring(0, colon) to port
        }
        return trimmed to defaultPort
    }

    private fun openSocksTunnel(host: String, port: Int): Socket {
        val socket = Socket()
        socket.tcpNoDelay = true
        socket.soTimeout = HANDSHAKE_TIMEOUT_MS
        socket.connect(InetSocketAddress("127.0.0.1", socksPort), HANDSHAKE_TIMEOUT_MS)
        val input = socket.getInputStream()
        val output = socket.getOutputStream()

        output.write(byteArrayOf(0x05, 0x01, 0x00))
        output.flush()
        val greeting = readN(input, 2)
        if (greeting[0].toInt() != 0x05 || greeting[1].toInt() != 0x00) {
            throw IOException("SOCKS5: метод авторизации отклонён")
        }

        val address = addressBytes(host)
        val request = ByteArrayOutputStream(7 + address.size)
        request.write(0x05)
        request.write(0x01)
        request.write(0x00)
        request.write(address[0].toInt())
        // addressBytes() already returns ATYP followed by the payload, and for a
        // domain that payload starts with its own length byte. Writing the length
        // again here made ciadpi receive a stray control byte before every host
        // name ("\u000ewww.google.com"), so nothing resolved.
        request.write(address, 1, address.size - 1)
        request.write((port shr 8) and 0xFF)
        request.write(port and 0xFF)
        output.write(request.toByteArray())
        output.flush()

        val reply = readN(input, 4)
        if (reply[0].toInt() != 0x05 || reply[1].toInt() != 0x00) {
            throw IOException("SOCKS5: соединение отклонено")
        }
        when (reply[3].toInt() and 0xFF) {
            0x01 -> readN(input, 4 + 2)
            0x04 -> readN(input, 16 + 2)
            0x03 -> readN(input, (readN(input, 1)[0].toInt() and 0xFF) + 2)
        }
        socket.soTimeout = 0
        return socket
    }

    /** SOCKS5 address: IPv4 literal, IPv6 literal or a domain name (ATYP 1/4/3). */
    private fun addressBytes(host: String): ByteArray {
        val ipv4 = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")
        return when {
            ipv4.matches(host) -> {
                val bytes = host.split('.').map { it.toInt().coerceIn(0, 255).toByte() }.toByteArray()
                byteArrayOf(0x01) + bytes
            }
            host.contains(':') -> {
                val bytes = runCatching { InetAddress.getByName(host).address }.getOrNull()
                if (bytes != null && bytes.size == 16) {
                    byteArrayOf(0x04) + bytes
                } else {
                    val name = host.toByteArray(Charsets.US_ASCII)
                    byteArrayOf(0x03, name.size.toByte()) + name
                }
            }
            else -> {
                val name = host.toByteArray(Charsets.US_ASCII)
                byteArrayOf(0x03, name.size.toByte()) + name
            }
        }
    }

    private fun readN(input: InputStream, count: Int): ByteArray {
        val data = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(data, offset, count - offset)
            if (read < 0) throw IOException("SOCKS5: поток закрыт")
            offset += read
        }
        return data
    }

    private fun pipe(client: Socket, upstream: Socket) {
        val forward = Thread {
            runCatching { copy(client.getInputStream(), upstream.getOutputStream()) }
            runCatching { upstream.shutdownOutput() }
        }.apply { isDaemon = true }
        forward.start()
        runCatching { copy(upstream.getInputStream(), client.getOutputStream()) }
        runCatching { client.shutdownOutput() }
        runCatching { forward.join(TimeUnit.SECONDS.toMillis(5)) }
    }

    private fun copy(input: InputStream, output: OutputStream) {
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) return
            output.write(buffer, 0, read)
            output.flush()
        }
    }

    private fun simpleResponse(status: String): ByteArray =
        "HTTP/1.1 $status\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
            .toByteArray(Charsets.ISO_8859_1)
}
