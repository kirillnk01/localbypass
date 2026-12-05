package com.localbypass.app.util

import com.localbypass.app.BuildConfig
import com.localbypass.app.state.trNow

import com.localbypass.app.state.trNow
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.localbypass.app.state.AppLog
import com.localbypass.app.state.AppState
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** GitHub: репозиторий. В флейворе lite не используется: обновления только из GitLab. */
val UPDATE_REPO: String get() = if (BuildConfig.LITE) "" else "kirillnk01/localbypass"
val UPDATE_GITLAB: String get() = BuildConfig.UPDATE_PROJECT

data class ReleaseInfo(
    val tag: String,
    val version: String,
    val prerelease: Boolean,
    val apkUrl: String,
    val notes: String,
    val localPath: String? = null,
    val source: String = "github",
)

/** Результат поиска релиза. */
sealed class CheckResult {
    data class Found(val release: ReleaseInfo) : CheckResult()
    data class None(val message: String) : CheckResult()
    data class Failed(val message: String) : CheckResult()
}

object Updater {
    private const val TAG = "Update"
    private const val CHECK_INTERVAL_MS = 12L * 60 * 60 * 1000

    fun currentVersion(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"

    private fun listUrl(source: String): String =
        if (source == "gitlab") {
            "https://gitlab.com/api/v4/projects/${URLEncoder.encode(UPDATE_GITLAB, "UTF-8")}/releases?per_page=20"
        } else {
            "https://api.github.com/repos/$UPDATE_REPO/releases?per_page=30"
        }

    /** Список релизов из источника. Ответ GitLab приводится к форме GitHub. */
    private fun fetchList(source: String): List<JSONObject> {
        if (source != "gitlab" && BuildConfig.LITE) return emptyList()
        val arr = JSONArray(get(listUrl(source)))
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            if (source == "gitlab") fromGitlab(o) else o
        }
    }

    private fun fromGitlab(o: JSONObject): JSONObject {
        val links = o.optJSONObject("assets")?.optJSONArray("links") ?: JSONArray()
        val assets = JSONArray()
        for (i in 0 until links.length()) {
            val l = links.getJSONObject(i)
            val url = l.optString("direct_asset_url").ifEmpty { l.optString("url") }
            assets.put(JSONObject().put("name", l.optString("name")).put("browser_download_url", url))
        }
        val tag = o.optString("tag_name")
        return JSONObject()
            .put("tag_name", tag)
            .put("draft", false)
            .put("prerelease", tag.replace(Regex("^v", RegexOption.IGNORE_CASE), "").contains("-"))
            .put("body", o.optString("description"))
            .put("assets", assets)
    }

    /** Имя и адрес APK из релиза (расширение .apk, без учёта регистра). */
    private fun apkOf(o: JSONObject): Pair<String, String>? {
        val assets = o.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            val name = a.optString("name")
            if (name.endsWith(".apk", ignoreCase = true)) return name to a.optString("browser_download_url")
        }
        return null
    }

    private fun parse(o: JSONObject, source: String): ReleaseInfo? {
        val tag = o.optString("tag_name")
        val apk = apkOf(o) ?: return null
        return ReleaseInfo(
            tag = tag,
            version = tag.replace(Regex("^v", RegexOption.IGNORE_CASE), ""),
            prerelease = o.optBoolean("prerelease", false),
            apkUrl = apk.second,
            notes = o.optString("body"),
            source = source,
        )
    }

    /** Ищет релиз: сначала GitHub, при ошибке GitLab. */
    fun findRelease(beta: Boolean): CheckResult {
        val errors = mutableListOf<String>()
        for (src in listOf("gitlab")) {
            try {
                val list = fetchList(src).filter { !it.optBoolean("draft", false) && apkOf(it) != null }
                val pick = (if (beta) list.firstOrNull() else list.firstOrNull { !it.optBoolean("prerelease", false) })
                    ?: return CheckResult.None(trNow("На $src нет релиза с APK.", "No release with an APK on $src."))
                val release = parse(pick, src) ?: return CheckResult.None(trNow("На $src нет релиза с APK.", "No release with an APK on $src."))
                if (!looksLikeVersion(release.version)) {
                    return CheckResult.Failed(trNow("Тег «${release.tag}» не похож на номер версии. Назовите тег vX.Y.Z.", "Tag “${release.tag}” does not look like a version number. Name the tag vX.Y.Z."))
                }
                return CheckResult.Found(release)
            } catch (e: Exception) {
                errors += "$src: ${e.message}"
                AppLog.e(TAG, "$src: ${e.message}")
            }
        }
        return CheckResult.Failed(trNow("Ни один источник не ответил: ${errors.joinToString("; ")}", "No source responded: ${errors.joinToString("; ")}"))
    }

    /** Версия remote новее local. Релиз новее своей беты. */
    fun isNewer(remote: String, local: String): Boolean {
        val (rBase, rPre) = splitVersion(remote)
        val (lBase, lPre) = splitVersion(local)
        val r = rBase.split('.').map { it.toIntOrNull() ?: 0 }
        val l = lBase.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(r.size, l.size)) {
            val a = r.getOrElse(i) { 0 }
            val b = l.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return rPre == null && lPre != null
    }

    fun looksLikeVersion(v: String): Boolean = Regex("""^\d+(\.\d+)*(-[0-9A-Za-z.]+)?$""").matches(v)

    private fun splitVersion(v: String): Pair<String, String?> {
        val clean = v.replace(Regex("^v", RegexOption.IGNORE_CASE), "").trim()
        val i = clean.indexOf('-')
        return if (i < 0) clean to null else clean.substring(0, i) to clean.substring(i + 1)
    }

    /** Скачивание с прогрессом (0..100, -1 если размер неизвестен). */
    fun download(url: String, dest: File, onProgress: (Int) -> Unit = {}) {
        dest.parentFile?.mkdirs()
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "LocalBypass")
        }
        try {
            if (conn.responseCode != 200) throw IOException(trNow("скачивание: код ${conn.responseCode}", "download: code ${conn.responseCode}"))
            val total = conn.contentLengthLong
            var received = 0L
            conn.inputStream.use { input ->
                dest.outputStream().use { out ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        received += n
                        onProgress(if (total > 0) (received * 100 / total).toInt() else -1)
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
        if (dest.length() < 1024) throw IOException(trNow("файл слишком маленький, похоже на ошибку", "file is too small, probably an error"))
    }

    /** Загрузка APK релиза. Если основной источник не отвечает, берётся APK того же тега из другого. */
    fun downloadFile(context: Context, release: ReleaseInfo, onProgress: (Int) -> Unit = {}): File {
        val file = File(context.cacheDir, "updates/LocalBypass-${release.version}.apk")
        try {
            download(release.apkUrl, file, onProgress)
        } catch (e: Exception) {
            val alt = findAlternate(release) ?: throw IOException(trNow("${e.message}; запасной источник недоступен", "${e.message}; fallback source unavailable"))
            download(alt, file, onProgress)
        }
        if (!verify(context, file, release)) {
            file.delete()
            throw IOException(trNow("файл не прошёл проверку", "file failed verification"))
        }
        WhatsNewDoc.save(release.version, release.notes)
        return file
    }

    private fun findAlternate(release: ReleaseInfo): String? {
        val other = if (release.source == "gitlab") "github" else "gitlab"
        return try {
            fetchList(other)
                .firstOrNull { it.optString("tag_name") == release.tag }
                ?.let { apkOf(it)?.second }
        } catch (_: Exception) {
            null
        }
    }

    /** Файл — это наше приложение нужной версии. Подпись Android проверит при установке. */
    fun verify(context: Context, file: File, release: ReleaseInfo): Boolean {
        val info = context.packageManager.getPackageArchiveInfo(file.absolutePath, 0) ?: return false
        return info.packageName == context.packageName && info.versionName == release.version
    }

    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /** Проверка обновлений. Фоновая (manual=false): стабильный релиз скачивается сам. */
    fun check(context: Context, beta: Boolean, manual: Boolean, onStatus: (String) -> Unit = {}) {
    if (BuildConfig.FDROID) { onStatus(trNow("Обновления приходят через F-Droid", "Updates come from F-Droid")); return }
        Thread({
            try {
                AppState.setLastUpdateCheck(System.currentTimeMillis())
                when (val r = findRelease(beta)) {
                    is CheckResult.Failed -> onStatus(r.message)
                    is CheckResult.None -> onStatus(r.message)
                    is CheckResult.Found -> {
                        val local = currentVersion(context)
                        val rel = r.release
                        if (!isNewer(rel.version, local)) {
                            onStatus(trNow("Установлена последняя версия ($local). На ${rel.source}: ${rel.tag}.", "Latest version installed ($local). On ${rel.source}: ${rel.tag}."))
                            return@Thread
                        }
                        if (!manual && AppState.dismissedUpdate.value == rel.version) return@Thread
                        if (!beta && !manual) {
                            val file = downloadFile(context, rel) { AppState.dlPercent.value = it }
                            AppState.setUpdate(rel.copy(localPath = file.absolutePath))
                            onStatus(trNow("Обновление ${rel.version} скачано", "Update ${rel.version} downloaded"))
                        } else {
                            AppState.setUpdate(rel)
                            onStatus(trNow("Доступна версия ${rel.version} (${rel.source})", "Version ${rel.version} is available (${rel.source})"))
                        }
                    }
                }
            } catch (e: Exception) {
                AppLog.e(TAG, "Проверка обновлений: ${e.message}")
                onStatus(trNow("Не удалось проверить обновления: ${e.message}", "Could not check for updates: ${e.message}"))
            }
        }, "update-check").start()
    }

    /** Ручное скачивание выбранного релиза с прогрессом в AppState.dlPercent. */
    fun downloadAndInstall(context: Context, release: ReleaseInfo, onStatus: (String) -> Unit = {}) {
    if (BuildConfig.FDROID) { onStatus(trNow("Обновления приходят через F-Droid", "Updates come from F-Droid")); return }
        Thread({
            try {
                AppState.dlPercent.value = 0
                val file = downloadFile(context, release) { AppState.dlPercent.value = it }
                AppState.setUpdate(release.copy(localPath = file.absolutePath))
                AppState.dlPercent.value = 100
                onStatus(trNow("Версия ${release.version} скачана. Нажмите «Установить».", "Version ${release.version} downloaded. Tap “Install”."))
            } catch (e: Exception) {
                AppState.dlPercent.value = -1
                onStatus(trNow("Не удалось скачать: ${e.message}", "Download failed: ${e.message}"))
            }
        }, "update-download").start()
    }

    /** Число скачиваний APK на GitHub (для статистики). */
    fun fetchDownloadCount(): Long {
        // Счётчик скачиваний с GitHub убран: внешние сайты для статистики не используются
        return 0L
        @Suppress("UNREACHABLE_CODE")
        val arr = JSONArray(get("https://api.github.com/repos/$UPDATE_REPO/releases?per_page=100"))
        var total = 0L
        for (i in 0 until arr.length()) {
            val assets = arr.getJSONObject(i).optJSONArray("assets") ?: continue
            for (j in 0 until assets.length()) total += assets.getJSONObject(j).optLong("download_count")
        }
        return total
    }

    /** Фоновая проверка не чаще раза в 12 часов. */
    fun checkInBackground(context: Context) {
    if (BuildConfig.FDROID) return
        if (!AppState.autoUpdate.value) return
        val intervalMs = AppState.updateIntervalHours.value * 60L * 60 * 1000
        if (System.currentTimeMillis() - AppState.lastUpdateCheck() < intervalMs) return
        check(context, beta = false, manual = false)
    }

    private fun get(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "LocalBypass")
        }
        try {
            if (conn.responseCode != 200) throw IOException(trNow("код ${conn.responseCode}", "code ${conn.responseCode}"))
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
