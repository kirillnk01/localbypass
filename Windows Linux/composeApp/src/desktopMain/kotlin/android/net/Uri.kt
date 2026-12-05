package android.net

import java.io.File

/**
 * Desktop stand-in for `android.net.Uri`.
 *
 * Picked files are plain local paths on desktop, so the URI keeps the `File`
 * next to the textual form. `file:` and `content:` strings still parse.
 */
class Uri private constructor(val raw: String, val file: File?) {

    val scheme: String? get() = raw.substringBefore(':', "").takeIf { it.isNotEmpty() }
    val authority: String? get() = raw.substringAfter("://", "").substringBefore('/').takeIf { it.isNotEmpty() }
    val path: String? get() = file?.absolutePath ?: raw.substringAfter("://", "").substringAfter('/', "").ifEmpty { null }
    val lastPathSegment: String? get() = file?.name ?: raw.substringAfterLast('/').substringBefore('?').ifEmpty { null }

    override fun toString(): String = raw
    override fun equals(other: Any?): Boolean = other is Uri && other.raw == raw
    override fun hashCode(): Int = raw.hashCode()

    companion object {
        fun parse(text: String): Uri {
            val file = when {
                text.startsWith("file:") -> runCatching { File(java.net.URI(text)) }.getOrNull()
                text.startsWith("content:") -> null
                text.startsWith("/") || Regex("^[A-Za-z]:[\\\\/].*").containsMatchIn(text) -> File(text)
                else -> null
            }
            return Uri(text, file)
        }

        fun fromFile(file: File): Uri = Uri(file.toURI().toString(), file)
    }
}

/**
 * Application traffic counters.
 *
 * Android exposes them per UID; on a desktop the closest equivalent is the
 * system-wide counter of the network interfaces.
 *
 * The first UI call starts a low-priority daemon thread that refreshes the
 * snapshot once per second. UI callers only read the cached value, so a
 * `netstat` process (Windows) or `/proc/net/dev` read (Linux) never blocks the
 * Compose frame. Background code that needs an exact reading can call
 * [sampleNow] from a worker thread.
 *
 * Counters are cumulative since boot. Callers that need "bytes used during a
 * session" subtract the value captured at the start (see `Services`).
 */
object TrafficStats {

    private data class Totals(val rx: Long, val tx: Long, val at: Long)

    @Volatile private var cached: Totals? = null
    @Volatile private var samplerStarted = false
    private val startLock = Any()

    /** Starts the background sampler. Safe to call from the UI thread. */
    fun start() {
        ensureSampler()
    }

    private fun ensureSampler() {
        if (samplerStarted) return
        synchronized(startLock) {
            if (samplerStarted) return
            samplerStarted = true
            Thread({
                while (true) {
                    sampleBlocking()
                    try {
                        Thread.sleep(1_000)
                    } catch (_: InterruptedException) {
                        return@Thread
                    }
                }
            }, "localbypass-traffic").apply {
                isDaemon = true
                priority = Thread.MIN_PRIORITY
            }.start()
        }
    }

    private fun sampleBlocking(): Totals {
        val fresh = try {
            sample()
        } catch (_: Throwable) {
            null
        }
        if (fresh != null) cached = fresh
        return fresh ?: cached ?: Totals(-1L, -1L, 0L)
    }

    private fun sample(): Totals? = try {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        val values = when {
            os.contains("win") -> sampleWindows()
            os.contains("linux") -> sampleProcNetDev()
            else -> null
        }
        values?.let { Totals(it[0], it[1], System.currentTimeMillis()) }
    } catch (_: Throwable) {
        null
    }

    /** Last known counters. Never blocks; `-1` means "not sampled yet". */
    fun getUidRxBytes(uid: Int): Long {
        ensureSampler()
        return cached?.rx ?: -1L
    }

    fun getUidTxBytes(uid: Int): Long {
        ensureSampler()
        return cached?.tx ?: -1L
    }

    /** Cached totals as `[rx, tx]`; `-1` when no sample is available yet. */
    fun totals(): LongArray {
        ensureSampler()
        val snapshot = cached ?: return longArrayOf(-1L, -1L)
        return longArrayOf(snapshot.rx, snapshot.tx)
    }

    /** When the cached snapshot was taken (epoch ms), or 0. */
    fun lastSampleAt(): Long = cached?.at ?: 0L

    /**
     * Fresh blocking sample for background/session accounting.
     * Must not be called from the Compose UI thread.
     */
    fun sampleNow(): LongArray {
        val totals = sampleBlocking()
        return longArrayOf(totals.rx, totals.tx)
    }

    /**
     * Windows: `netstat -e` prints a localized header, and the console code page
     * is not UTF-8 (for example cp866 on Russian Windows). Parsing the words
     * "Bytes"/"Байт" therefore failed and the counters were always unavailable.
     * The byte counters are the first row with two numbers, which is
     * language-independent, so only numbers are parsed.
     */
    internal fun parseWindowsNetstat(text: String): LongArray? {
        for (line in text.lineSequence()) {
            val numbers = digits(line)
            if (numbers.size >= 2) return longArrayOf(numbers[0], numbers[1])
        }
        return null
    }

    private fun digits(line: String): List<Long> =
        Regex("\\d+").findAll(line).mapNotNull { it.value.toLongOrNull() }.toList()

    /**
     * Linux: `/proc/net/dev` contains one row per interface. Loopback and
     * container bridges are skipped so the counters reflect real network
     * traffic instead of every internal packet being counted twice.
     */
    internal fun parseProcNetDev(text: String): LongArray? {
        var rx = 0L
        var tx = 0L
        var seen = false
        for (line in text.lineSequence()) {
            val colon = line.indexOf(':')
            if (colon <= 0) continue
            val name = line.substring(0, colon).trim()
            if (name.isEmpty() || name == "lo" ||
                name.startsWith("docker") || name.startsWith("veth") ||
                name.startsWith("br-") || name.startsWith("virbr") ||
                name.startsWith("vmnet") || name.startsWith("tunl") ||
                name.startsWith("tap")
            ) {
                continue
            }
            val parts = line.substring(colon + 1).trim().split(Regex("\\s+"))
            if (parts.size < 9) continue
            val rowRx = parts[0].toLongOrNull() ?: continue
            val rowTx = parts[8].toLongOrNull() ?: continue
            rx += rowRx
            tx += rowTx
            seen = true
        }
        return if (seen) longArrayOf(rx, tx) else null
    }

    private fun sampleWindows(): LongArray? {
        val process = ProcessBuilder("netstat", "-e").redirectErrorStream(true).start()
        // Read before waitFor() so a full pipe cannot deadlock the child.
        val bytes = process.inputStream.use { it.readBytes() }
        if (!process.waitFor(10, java.util.concurrent.TimeUnit.SECONDS)) {
            process.destroyForcibly()
            return null
        }
        // ISO-8859-1 keeps every byte as a char; only ASCII digits are parsed.
        return parseWindowsNetstat(String(bytes, Charsets.ISO_8859_1))
    }

    private fun sampleProcNetDev(): LongArray? {
        val file = File("/proc/net/dev")
        if (!file.isFile) return null
        return parseProcNetDev(file.readText())
    }
}

class ConnectivityManager {
    val activeNetwork: Any get() = this
    fun getNetworkCapabilities(network: Any?): NetworkCapabilities = NetworkCapabilities()
    @Suppress("DEPRECATION")
    val activeNetworkInfo: NetworkInfo get() = NetworkInfo(true)
    val defaultProxy: Any? get() = null

    companion object {
        const val TYPE_VPN = 17
        const val TYPE_WIFI = 1
        const val TYPE_MOBILE = 0
    }
}

class NetworkCapabilities {
    fun hasCapability(capability: Int): Boolean = true
    fun hasTransport(transport: Int): Boolean = false

    companion object {
        const val NET_CAPABILITY_INTERNET = 12
        const val TRANSPORT_VPN = 4
        const val TRANSPORT_WIFI = 1
    }
}

class NetworkInfo(val isConnected: Boolean)

object VpnService {
    /** On desktop there is no system VPN permission to request. */
    fun prepare(context: android.content.Context): android.content.Intent? = null
}
