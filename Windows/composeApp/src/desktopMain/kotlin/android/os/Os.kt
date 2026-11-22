package android.os

/** Desktop device information exposed through the same fields the UI reads. */
object Build {

    object VERSION {
        const val SDK_INT: Int = 34
        const val RELEASE: String = "Desktop"
        const val CODENAME: String = "REL"
        const val INCREMENTAL: String = "1"
    }

    object VERSION_CODES {
        const val M: Int = 23
        const val N: Int = 24
        const val O: Int = 26
        const val P: Int = 28
        const val Q: Int = 29
        const val R: Int = 30
        const val S: Int = 31
        const val T: Int = 33
    }

    @JvmField val MANUFACTURER: String = System.getProperty("os.name") ?: "PC"
    @JvmField val MODEL: String = System.getProperty("os.arch") ?: "Desktop"
    @JvmField val DEVICE: String = "desktop"
    @JvmField val BRAND: String = "LocalBypass"
    @JvmField val PRODUCT: String = "LocalBypass"
    @JvmField val HARDWARE: String = "desktop"
    @JvmField val FINGERPRINT: String = "localbypass/desktop"
    @JvmField val SUPPORTED_ABIS: Array<String> = arrayOf(System.getProperty("os.arch") ?: "x86_64")
}

object Process {
    fun myUid(): Int = 1000
    fun myPid(): Int = ProcessHandle.current().pid().toInt()
}

/** Desktop has no battery optimisation; the app is always allowed to work. */
class PowerManager {
    fun isIgnoringBatteryOptimizations(packageName: String): Boolean = true

    @Suppress("unused")
    fun newWakeLock(levelAndFlags: Int, tag: String): WakeLock = WakeLock()

    class WakeLock {
        @Volatile private var held = false
        val isHeld: Boolean get() = held
        fun setReferenceCounted(value: Boolean) {}
        fun acquire(timeout: Long) { held = true }
        fun release() { held = false }
    }

    companion object {
        const val PARTIAL_WAKE_LOCK = 1
    }
}

class BatteryManager {
    fun getIntProperty(id: Int): Int = if (id == BATTERY_PROPERTY_CAPACITY) 100 else 0

    companion object {
        const val BATTERY_PROPERTY_CAPACITY = 4
    }
}
