package android.content

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import com.localbypass.app.core.DesktopHost
import com.localbypass.app.core.DopRuntime
import java.io.File
import java.util.Properties
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Minimal desktop stand-in for `android.content.Context`.
 *
 * The Compose UI is ported from the Android application unchanged, so it keeps
 * asking for a `Context` to reach files, preferences, clipboard and the package
 * manager. Here that object is backed by the real desktop application: the
 * per-user data folder, properties files and AWT.
 */
open class Context {

    companion object {
        const val MODE_PRIVATE = 0
        const val MODE_APPEND = 0x8000
        const val CLIPBOARD_SERVICE = "clipboard"
        const val POWER_SERVICE = "power"
        const val BATTERY_SERVICE = "batterymanager"
        const val CONNECTIVITY_SERVICE = "connectivity"
        const val ACTIVITY_SERVICE = "activity"
        const val NOTIFICATION_SERVICE = "notification"
    }

    open val filesDir: File
        get() = File(DopRuntime.runtimeRoot(), "files").apply { mkdirs() }

    open val cacheDir: File
        get() = File(DopRuntime.runtimeRoot(), "cache").apply { mkdirs() }

    open val packageName: String
        get() = "com.localbypass.app"

    open val applicationContext: Context
        get() = this

    open val contentResolver: ContentResolver
        get() = ContentResolver()

    open val packageManager: PackageManager
        get() = PackageManager.get()

    open val applicationInfo: ApplicationInfo
        get() = ApplicationInfo()

    fun getSharedPreferences(name: String, mode: Int): SharedPreferences = SharedPrefs.of(name)

    open fun getExternalFilesDir(type: String?): File = filesDir

    fun getSystemService(name: String): Any? = when (name) {
        CLIPBOARD_SERVICE -> DesktopHost.clipboard
        POWER_SERVICE -> android.os.PowerManager()
        BATTERY_SERVICE -> android.os.BatteryManager()
        CONNECTIVITY_SERVICE -> android.net.ConnectivityManager()
        else -> null
    }

    fun startActivity(intent: Intent) = DesktopHost.startIntent(intent)

    fun sendBroadcast(intent: Intent) {
        // Status updates are delivered directly through AppState on desktop.
    }

    fun checkSelfPermission(permission: String): Int = PackageManager.PERMISSION_GRANTED
}

interface SharedPreferences {
    val all: Map<String, *>
    fun getString(key: String, defValue: String?): String?
    fun getStringSet(key: String, defValues: Set<String>?): Set<String>?
    fun getInt(key: String, defValue: Int): Int
    fun getLong(key: String, defValue: Long): Long
    fun getFloat(key: String, defValue: Float): Float
    fun getBoolean(key: String, defValue: Boolean): Boolean
    fun contains(key: String): Boolean
    fun edit(): Editor

    interface Editor {
        fun putString(key: String, value: String?): Editor
        fun putStringSet(key: String, values: Set<String>?): Editor
        fun putInt(key: String, value: Int): Editor
        fun putLong(key: String, value: Long): Editor
        fun putFloat(key: String, value: Float): Editor
        fun putBoolean(key: String, value: Boolean): Editor
        fun remove(key: String): Editor
        fun clear(): Editor
        fun apply()
        fun commit(): Boolean
    }
}

/** Preferences backed by `<data dir>/prefs/<name>.properties` with stored value types. */
class SharedPrefs private constructor(private val name: String) : SharedPreferences {

    private val lock = Any()
    private val values = LinkedHashMap<String, Any?>()
    private val file = File(File(DopRuntime.runtimeRoot(), "prefs").apply { mkdirs() }, "$name.properties")
    private val savePending = AtomicBoolean(false)
    private val saver = Executors.newSingleThreadExecutor { r ->
        Thread(r, "prefs-save-$name").apply { isDaemon = true }
    }

    init {
        load()
    }

    private fun load() {
        if (!file.isFile) return
        runCatching {
            val props = Properties()
            file.inputStream().use { props.load(it) }
            for (key in props.stringPropertyNames()) {
                decode(props.getProperty(key) ?: continue)?.let { values[key] = it }
            }
        }
    }

    private fun save() {
        runCatching {
            val props = Properties()
            for ((key, value) in values) props.setProperty(key, encode(value))
            file.outputStream().use { props.store(it, "LocalBypass") }
        }
    }

    private fun encode(value: Any?): String = when (value) {
        is String -> "s:$value"
        is Int -> "i:$value"
        is Long -> "l:$value"
        is Float -> "f:$value"
        is Boolean -> "b:$value"
        is Set<*> -> "t:" + value.joinToString("\u0001") { it.toString() }
        else -> "s:$value"
    }

    private fun decode(raw: String): Any? {
        if (raw.length < 2) return raw
        return when (raw[0]) {
            's' -> raw.substring(2)
            'i' -> raw.substring(2).toIntOrNull()
            'l' -> raw.substring(2).toLongOrNull()
            'f' -> raw.substring(2).toFloatOrNull()
            'b' -> raw.substring(2).toBooleanStrictOrNull()
            't' -> raw.substring(2).split('\u0001').filter { it.isNotEmpty() }.toSet()
            else -> raw
        }
    }

    override val all: Map<String, *> get() = synchronized(lock) { LinkedHashMap(values) }

    override fun getString(key: String, defValue: String?): String? =
        synchronized(lock) { values[key] as? String } ?: defValue

    override fun getStringSet(key: String, defValues: Set<String>?): Set<String>? =
        synchronized(lock) { (values[key] as? Set<*>)?.filterIsInstance<String>()?.toSet() } ?: defValues

    override fun getInt(key: String, defValue: Int): Int =
        synchronized(lock) { values[key] as? Int } ?: defValue

    override fun getLong(key: String, defValue: Long): Long =
        synchronized(lock) { values[key] as? Long } ?: defValue

    override fun getFloat(key: String, defValue: Float): Float =
        synchronized(lock) { values[key] as? Float } ?: defValue

    override fun getBoolean(key: String, defValue: Boolean): Boolean =
        synchronized(lock) { values[key] as? Boolean } ?: defValue

    override fun contains(key: String): Boolean = synchronized(lock) { values.containsKey(key) }

    override fun edit(): SharedPreferences.Editor = EditorImpl()

    private inner class EditorImpl : SharedPreferences.Editor {
        private val pending = LinkedHashMap<String, Any?>()
        private val removed = LinkedHashSet<String>()
        private var clearAll = false

        override fun putString(key: String, value: String?) = applyOp(key, value)
        override fun putStringSet(key: String, values: Set<String>?) = applyOp(key, values?.toSet())
        override fun putInt(key: String, value: Int) = applyOp(key, value)
        override fun putLong(key: String, value: Long) = applyOp(key, value)
        override fun putFloat(key: String, value: Float) = applyOp(key, value)
        override fun putBoolean(key: String, value: Boolean) = applyOp(key, value)

        private fun applyOp(key: String, value: Any?): SharedPreferences.Editor {
            pending[key] = value
            removed.remove(key)
            return this
        }

        override fun remove(key: String): SharedPreferences.Editor {
            pending.remove(key)
            removed.add(key)
            return this
        }

        override fun clear(): SharedPreferences.Editor {
            clearAll = true
            pending.clear()
            removed.clear()
            return this
        }

        override fun apply() {
            synchronized(lock) { merge() }
            scheduleSave()
        }

        override fun commit(): Boolean {
            synchronized(lock) {
                merge()
                save()
            }
            return true
        }

        private fun merge() {
            if (clearAll) values.clear()
            removed.forEach { values.remove(it) }
            for ((key, value) in pending) {
                if (value == null) values.remove(key) else values[key] = value
            }
        }
    }

    /**
     * `apply()` updates memory immediately and coalesces disk writes: a burst
     * of setting changes results in one background save instead of a
     * synchronous properties-file rewrite per change.
     */
    private fun scheduleSave() {
        if (!savePending.compareAndSet(false, true)) return
        saver.execute {
            try {
                Thread.sleep(200)
            } catch (_: InterruptedException) {
                return@execute
            }
            savePending.set(false)
            synchronized(lock) { save() }
        }
    }

    /** Forces pending `apply()` writes to disk. */
    fun flush() {
        synchronized(lock) { save() }
    }

    companion object {
        private val cache = HashMap<String, SharedPrefs>()

        fun of(name: String): SharedPrefs = synchronized(cache) {
            cache.getOrPut(name) { SharedPrefs(name) }
        }

        /** Flushes every cached preferences file (called on application exit). */
        fun flushAll() {
            val all = synchronized(cache) { cache.values.toList() }
            all.forEach { runCatching { it.flush() } }
        }
    }
}

class ContentResolver {

    fun openInputStream(uri: Uri): java.io.InputStream? = when {
        uri.file != null -> if (uri.file.isFile) uri.file.inputStream() else null
        uri.raw.startsWith("http://") || uri.raw.startsWith("https://") ->
            runCatching { java.net.URL(uri.raw).openStream() }.getOrNull()
        else -> null
    }

    fun openOutputStream(uri: Uri): java.io.OutputStream? = uri.file?.outputStream()

    fun getType(uri: Uri): String? {
        val name = uri.lastPathSegment ?: uri.raw
        return when (name.substringAfterLast('.', "").lowercase()) {
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "bmp" -> "image/bmp"
            "zip" -> "application/zip"
            "json" -> "application/json"
            else -> null
        }
    }
}

class ClipData private constructor(private val items: List<Item>) {
    class Item(val text: CharSequence?)

    val itemCount: Int get() = items.size
    fun getItemAt(index: Int): Item = items[index]

    companion object {
        fun newPlainText(label: CharSequence?, text: CharSequence?): ClipData =
            ClipData(listOf(Item(text)))
    }
}

class ClipboardManager {
    private val system = java.awt.Toolkit.getDefaultToolkit().systemClipboard

    fun setPrimaryClip(clip: ClipData) {
        val text = clip.getItemAt(0).text?.toString() ?: return
        runCatching {
            system.setContents(java.awt.datatransfer.StringSelection(text), null)
        }
    }

    fun getPrimaryClip(): ClipData? {
        val text = runCatching {
            val data = system.getData(java.awt.datatransfer.DataFlavor.stringFlavor)
            data as? String
        }.getOrNull() ?: return null
        return ClipData.newPlainText("LocalBypass", text)
    }
}

class ActivityNotFoundException(message: String? = null) : RuntimeException(message)
