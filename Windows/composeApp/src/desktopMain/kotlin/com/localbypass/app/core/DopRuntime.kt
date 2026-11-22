package com.localbypass.app.core

import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.zip.ZipInputStream

/**
 * Resolves everything that comes from `dop/` and the packaged application resources.
 *
 * Priority order:
 *  1. an explicit `dop` folder picked by the user (Settings -> dop folder);
 *  2. the `dop/` folder next to the running sources (useful for `./gradlew run`);
 *  3. bundled classpath resources extracted once into the per-user data directory.
 *
 * Nothing is ever downloaded or compiled here.
 */
object DopRuntime {

    val isWindows: Boolean
        get() = System.getProperty("os.name").orEmpty().lowercase().contains("win")

    val isLinux: Boolean
        get() = System.getProperty("os.name").orEmpty().lowercase().contains("linux")

    fun runtimeRoot(): File = File(appDataDir()).apply { mkdirs() }

    fun decodeText(bytes: ByteArray): String {
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return runCatching { decoder.decode(ByteBuffer.wrap(bytes)).toString() }
            .getOrElse { String(bytes, Charset.forName("windows-1251")) }
    }

    fun readResource(name: String): ByteArray? {
        val normalized = name.removePrefix("/")
        val loaders = listOf(
            Thread.currentThread().contextClassLoader,
            DopRuntime::class.java.classLoader,
            ClassLoader.getSystemClassLoader(),
        )
        for (loader in loaders) {
            if (loader == null) continue
            val stream = runCatching { loader.getResourceAsStream(normalized) }.getOrNull() ?: continue
            return runCatching { stream.use { it.readBytes() } }.getOrNull()
        }
        val direct = File(normalized)
        return if (direct.isFile) runCatching { direct.readBytes() }.getOrNull() else null
    }

    fun byeDpiBinary(overrideDir: String): File? {
        val explicit = overrideDir.trim()
        if (explicit.isNotEmpty()) {
            byeCandidates(File(explicit)).firstOrNull { it.isFile }?.let {
                markExecutable(it)
                return it
            }
        }
        devDopDir()?.let { dir ->
            byeCandidates(dir).firstOrNull { it.isFile }?.let {
                markExecutable(it)
                return it
            }
        }
        val binDir = File(runtimeRoot(), "bin").apply { mkdirs() }
        for (name in byeNames()) {
            val target = File(binDir, name)
            if (extract("dop/$name", target)) {
                markExecutable(target)
                return target
            }
        }
        return null
    }

    fun tgWsBinary(overrideDir: String): File? {
        val explicit = overrideDir.trim()
        if (explicit.isNotEmpty()) {
            tgBinCandidates(File(explicit)).firstOrNull { it.isFile }?.let {
                markExecutable(it)
                return it
            }
        }
        devDopDir()?.let { dir ->
            tgBinCandidates(dir).firstOrNull { it.isFile }?.let {
                markExecutable(it)
                return it
            }
        }
        val binDir = File(runtimeRoot(), "bin").apply { mkdirs() }
        for (name in tgNames()) {
            val target = File(binDir, name)
            if (extract("dop/$name", target)) {
                markExecutable(target)
                return target
            }
        }
        return null
    }

    fun tgWsProject(overrideDir: String): File? {
        val explicit = overrideDir.trim()
        if (explicit.isNotEmpty()) {
            val dir = File(explicit)
            if (looksLikeTgProject(dir)) return dir
            val nested = File(dir, "tg-ws-proxy")
            if (looksLikeTgProject(nested)) return nested
        }
        devDopDir()?.let { dop ->
            if (looksLikeTgProject(dop)) return dop
            val nested = File(dop, "tg-ws-proxy")
            if (looksLikeTgProject(nested)) return nested
        }
        val root = File(runtimeRoot(), "tg-ws-proxy")
        if (looksLikeTgProject(root)) return root
        val zip = readResource("dop/tg-ws-proxy.zip")
        if (zip != null) {
            runCatching { extractZip(zip, runtimeRoot()) }
        }
        return root.takeIf { looksLikeTgProject(it) }
    }

    fun devDopDir(): File? {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        repeat(5) {
            val current = dir ?: return null
            val nested = File(current, "dop")
            if (File(nested, "presets.js").isFile) return nested
            if (File(current, "presets.js").isFile) return current
            dir = current.parentFile
        }
        return null
    }

    fun markExecutable(file: File) {
        if (isWindows) return
        runCatching { file.setExecutable(true, false) }
        runCatching { ProcessBuilder("chmod", "+x", file.absolutePath).start().waitFor() }
    }

    private fun byeNames(): List<String> =
        if (isWindows) listOf("ciadpi.exe", "ciadpi") else listOf("ciadpi", "ciadpi.exe")

    private fun tgNames(): List<String> =
        if (isWindows) listOf("tgwsproxy.exe", "tgwsproxy") else listOf("tgwsproxy", "tgwsproxy.exe")

    private fun byeCandidates(dir: File): List<File> =
        if (isWindows) listOf(File(dir, "ciadpi.exe"), File(dir, "ciadpi"))
        else listOf(File(dir, "ciadpi"), File(dir, "ciadpi.exe"))

    private fun tgBinCandidates(dir: File): List<File> =
        if (isWindows) listOf(File(dir, "tgwsproxy.exe"), File(dir, "tgwsproxy"))
        else listOf(File(dir, "tgwsproxy"), File(dir, "tgwsproxy.exe"))

    private fun looksLikeTgProject(dir: File): Boolean =
        File(dir, "proxy/tg_ws_proxy.py").isFile || File(dir, "proxy/__init__.py").isFile

    private fun extract(resource: String, target: File): Boolean {
        val bytes = readResource(resource) ?: return target.isFile
        if (target.isFile && target.length() == bytes.size.toLong()) return true
        return runCatching {
            target.parentFile?.mkdirs()
            target.writeBytes(bytes)
            true
        }.getOrDefault(false)
    }

    private fun extractZip(zipBytes: ByteArray, destRoot: File) {
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name.replace('\\', '/')
                if (name.contains("..")) continue
                val out = File(destRoot, name)
                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    runCatching { out.outputStream().use { zip.copyTo(it) } }
                }
            }
        }
    }
}
