package android.content.pm

import android.content.Intent
import com.localbypass.app.BuildConfig
import com.localbypass.app.core.DesktopHost

class ApplicationInfo(
    val packageName: String = "com.localbypass.app",
    val sourceDir: String = DesktopHost.installerOrInstallPath(),
    val dataDir: String = DesktopHost.context.filesDir.parentFile?.absolutePath ?: "",
    val nativeLibraryDir: String = DesktopHost.context.filesDir.absolutePath,
)

class PackageInfo(
    val packageName: String,
    val versionName: String?,
    val versionCode: Long,
    val firstInstallTime: Long,
    val lastUpdateTime: Long,
)

class ActivityInfo(val packageName: String)

class ResolveInfo(val activityInfo: ActivityInfo, private val label: String) {
    fun loadLabel(pm: PackageManager): CharSequence = label
}

/**
 * Desktop application "package manager".
 *
 * There is no installed-app list comparable to Android; the few calls the UI
 * makes are answered with sane desktop values.
 */
class PackageManager private constructor() {

    fun hasSystemFeature(name: String): Boolean = false

    fun queryIntentActivities(intent: Intent, flags: Int): List<ResolveInfo> = emptyList()

    fun getPackageInfo(packageName: String, flags: Int): PackageInfo = PackageInfo(
        packageName = BuildConfig.APPLICATION_ID,
        versionName = BuildConfig.VERSION_NAME,
        versionCode = BuildConfig.VERSION_CODE.toLong(),
        firstInstallTime = DesktopHost.firstInstallTime(),
        lastUpdateTime = DesktopHost.lastLaunchTime(),
    )

    fun getPackageArchiveInfo(path: String, flags: Int): PackageInfo? = null

    fun canRequestPackageInstalls(): Boolean = true

    fun getInstalledPackages(flags: Int): List<PackageInfo> = listOf(getPackageInfo(BuildConfig.APPLICATION_ID, 0))

    companion object {
        const val PERMISSION_GRANTED = 0
        const val PERMISSION_DENIED = -1
        const val FEATURE_TELEVISION = "android.hardware.type.television"
        const val FEATURE_LEANBACK = "android.software.leanback"
        const val GET_META_DATA = 128

        private val instance = PackageManager()

        fun get(): PackageManager = instance
    }
}
