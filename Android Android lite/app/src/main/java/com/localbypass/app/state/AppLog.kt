package com.localbypass.app.state

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Журнал событий в файле. Пишут оба процесса, поэтому запись синхронизирована файлом-блокировкой по объекту. */
object AppLog {
    private const val MAX_BYTES = 300_000L
    @Volatile private var file: File? = null
    private val lock = Any()

    fun init(context: Context) {
        file = File(context.filesDir, "app.log")
    }

    fun i(tag: String, msg: String) = write("I", tag, msg)
    fun e(tag: String, msg: String) = write("E", tag, msg)

    private fun write(level: String, tag: String, msg: String) {
        val f = file ?: return
        synchronized(lock) {
            try {
                if (f.exists() && f.length() > MAX_BYTES) {
                    f.renameTo(File(f.parentFile, "app.log.1"))
                }
                val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
                f.appendText("$time $level/$tag: $msg\n")
            } catch (_: Exception) {
            }
        }
    }

    fun readLines(max: Int = 400): List<String> {
        val f = file ?: return emptyList()
        return try {
            if (f.exists()) f.readLines().takeLast(max) else emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clear() {
        synchronized(lock) { file?.delete() }
    }
}
