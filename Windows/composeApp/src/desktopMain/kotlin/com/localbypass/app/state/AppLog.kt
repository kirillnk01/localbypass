package com.localbypass.app.state

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Журнал событий в файле. Пишут оба процесса, поэтому запись синхронизирована файлом-блокировкой по объекту. */
object AppLog {
    private const val MAX_BYTES = 300_000L
    private const val FLUSH_BYTES = 8 * 1024
    private const val FLUSH_INTERVAL_MS = 700L

    @Volatile private var file: File? = null
    private val lock = Any()
    private val buffer = StringBuilder()
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
    @Volatile private var flusherStarted = false
    @Volatile private var hookInstalled = false

    fun init(context: Context) {
        file = File(context.filesDir, "app.log")
        startFlusher()
        if (!hookInstalled) {
            hookInstalled = true
            Runtime.getRuntime().addShutdownHook(Thread { flush() })
        }
    }

    fun i(tag: String, msg: String) = write("I", tag, msg)
    fun e(tag: String, msg: String) = write("E", tag, msg)

    /**
     * Lines are buffered and flushed in batches. Opening the file for every
     * line was the main source of disk churn while the services were logging.
     */
    private fun write(level: String, tag: String, msg: String) {
        if (file == null) return
        synchronized(lock) {
            val time = timeFormat.format(Date())
            buffer.append(time).append(' ').append(level).append('/').append(tag).append(": ").append(msg).append('\n')
            if (buffer.length >= FLUSH_BYTES) flushLocked()
        }
    }

    private fun startFlusher() {
        if (flusherStarted) return
        synchronized(lock) {
            if (flusherStarted) return
            flusherStarted = true
            Thread({
                while (true) {
                    try {
                        Thread.sleep(FLUSH_INTERVAL_MS)
                    } catch (_: InterruptedException) {
                        return@Thread
                    }
                    flush()
                }
            }, "localbypass-applog").apply { isDaemon = true }.start()
        }
    }

    /** Writes buffered lines to disk. Safe to call from any thread. */
    fun flush() {
        synchronized(lock) { flushLocked() }
    }

    private fun flushLocked() {
        val f = file ?: return
        if (buffer.isEmpty()) return
        try {
            if (f.exists() && f.length() > MAX_BYTES) {
                f.renameTo(File(f.parentFile, "app.log.1"))
            }
            f.appendText(buffer.toString())
            buffer.setLength(0)
        } catch (_: Exception) {
        }
    }

    fun readLines(max: Int = 400): List<String> {
        flush()
        val f = file ?: return emptyList()
        return try {
            if (f.exists()) f.readLines().takeLast(max) else emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clear() {
        synchronized(lock) {
            buffer.setLength(0)
            file?.delete()
        }
    }
}
