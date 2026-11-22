package com.localbypass.app.core

import java.net.InetSocketAddress
import java.net.ServerSocket
import kotlin.random.Random

/**
 * Process-wide port registry. Both managers go through it, therefore ByeDPI and
 * TGWSproxy can never claim the same port even when they start in parallel.
 */
object Ports {

    private val claimed = HashSet<Int>()
    private val random = Random(System.nanoTime())

    @Synchronized
    fun allocate(preferred: Int): Int {
        val wanted = preferred.coerceIn(1, 65535)
        if (wanted !in claimed && isFree(wanted)) {
            claimed += wanted
            return wanted
        }
        repeat(400) {
            val candidate = 20_000 + random.nextInt(40_000)
            if (candidate !in claimed && isFree(candidate)) {
                claimed += candidate
                return candidate
            }
        }
        throw IllegalStateException("Не удалось подобрать свободный порт")
    }

    @Synchronized
    fun release(port: Int?) {
        if (port != null) claimed -= port
    }

    @Synchronized
    fun isFree(port: Int): Boolean = try {
        ServerSocket().use { socket ->
            socket.reuseAddress = true
            socket.bind(InetSocketAddress("127.0.0.1", port))
        }
        true
    } catch (_: Throwable) {
        false
    }
}
