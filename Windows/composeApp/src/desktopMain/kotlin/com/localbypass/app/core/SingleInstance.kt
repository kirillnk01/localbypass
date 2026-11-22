package com.localbypass.app.core

import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import java.nio.file.StandardOpenOption
import javax.swing.SwingUtilities

/**
 * One application process per user session.
 *
 * The first launch takes a lock file and starts a tiny loopback listener. Any
 * later launch (desktop shortcut, autostart, etc.) connects to that listener,
 * asks the running instance to show its window and exits, so two copies are
 * never running at the same time.
 */
object SingleInstance {
    private const val LOCK_FILE = "instance.lock"
    private const val PORT_FILE = "instance.port"
    private const val SHOW_COMMAND = "show"

    private var lockChannel: FileChannel? = null
    private var lock: FileLock? = null
    private var server: ServerSocket? = null

    @Volatile private var showHandler: (() -> Unit)? = null
    @Volatile private var showPending = false

    /** Returns true when this process became the primary instance. */
    fun acquire(): Boolean {
        val dir = File(appDataDir()).apply { mkdirs() }
        val channel = runCatching {
            FileChannel.open(
                File(dir, LOCK_FILE).toPath(),
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE,
            )
        }.getOrNull() ?: return true

        val fileLock = try {
            channel.tryLock()
        } catch (_: OverlappingFileLockException) {
            null
        } catch (_: Exception) {
            // Locking is unavailable on this filesystem; keep working as before.
            runCatching { channel.close() }
            return true
        }
        if (fileLock == null) {
            runCatching { channel.close() }
            return false
        }

        lockChannel = channel
        lock = fileLock

        val socket = runCatching {
            ServerSocket(0, 4, InetAddress.getLoopbackAddress())
        }.getOrNull() ?: return true
        server = socket
        runCatching { File(dir, PORT_FILE).writeText(socket.localPort.toString()) }
        Thread({ acceptLoop(socket) }, "single-instance").apply {
            isDaemon = true
            start()
        }
        return true
    }

    /** Registers the callback that restores the main window from the tray. */
    fun setShowHandler(handler: () -> Unit) {
        showHandler = handler
        if (showPending) {
            showPending = false
            SwingUtilities.invokeLater(handler)
        }
    }

    /** Asks the running instance to show its window. False when it did not answer. */
    fun notifyExisting(): Boolean {
        val dir = File(appDataDir())
        repeat(50) {
            val port = runCatching {
                File(dir, PORT_FILE).readText().trim().toInt()
            }.getOrNull()
            if (port != null) {
                val sent = runCatching {
                    Socket().use { socket ->
                        socket.connect(InetSocketAddress(InetAddress.getLoopbackAddress(), port), 400)
                        socket.getOutputStream().apply {
                            write("$SHOW_COMMAND\n".toByteArray(Charsets.UTF_8))
                            flush()
                        }
                    }
                }.isSuccess
                if (sent) return true
            }
            runCatching { Thread.sleep(100) }
        }
        return false
    }

    /** Releases the lock and removes the port file when the primary instance exits. */
    fun release() {
        runCatching { server?.close() }
        server = null
        runCatching { lock?.release() }
        lock = null
        runCatching { lockChannel?.close() }
        lockChannel = null
        runCatching { File(File(appDataDir()), PORT_FILE).delete() }
    }

    private fun acceptLoop(socket: ServerSocket) {
        while (!socket.isClosed) {
            val command = runCatching {
                socket.accept().use { client ->
                    client.soTimeout = 1_000
                    client.getInputStream().bufferedReader().readLine()
                }
            }.getOrNull()
            if (command == SHOW_COMMAND) {
                val handler = showHandler
                if (handler == null) {
                    showPending = true
                } else {
                    SwingUtilities.invokeLater(handler)
                }
            }
        }
    }
}
