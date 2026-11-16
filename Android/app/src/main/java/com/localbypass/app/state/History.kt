package com.localbypass.app.state

import android.content.Context
import java.io.File

/** История сеансов Aether. Пишется только из основного процесса. */
object History {
    data class Session(val kind: String, val start: Long, val end: Long, val rx: Long = 0L, val tx: Long = 0L) {
        val durationSec: Long get() = ((end - start) / 1000).coerceAtLeast(0L)
    }

    @Volatile private var file: File? = null

    fun init(context: Context) {
        file = File(context.filesDir, "sessions.txt")
    }

    fun append(kind: String, start: Long, end: Long, rx: Long, tx: Long) {
        try {
            file?.appendText("$kind\t$start\t$end\t$rx\t$tx\n")
        } catch (_: Exception) {
        }
    }

    fun recent(max: Int = 20): List<Session> {
        val f = file ?: return emptyList()
        return try {
            if (!f.exists()) return emptyList()
            f.readLines().mapNotNull { line ->
                val p = line.split("\t")
                if (p.size < 3) return@mapNotNull null
                val s = p[1].toLongOrNull() ?: return@mapNotNull null
                val e = p[2].toLongOrNull() ?: return@mapNotNull null
                val rx = p.getOrNull(3)?.toLongOrNull() ?: 0L
                val tx = p.getOrNull(4)?.toLongOrNull() ?: 0L
                Session(p[0], s, e, rx, tx)
            }.sortedByDescending { it.start }.take(max)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun all(): List<Session> = recent(Int.MAX_VALUE)

    fun clear() {
        file?.delete()
    }
}
