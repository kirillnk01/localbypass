package com.localbypass.app.core

import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Locates a usable system Python (3.9+) for the TGWSproxy project.
 *
 * TGWSproxy in `dop/` is a Python project, so the app never ships a Python
 * interpreter. If Python is missing the user gets an explicit install hint in
 * the UI. `LOCALBYPASS_PYTHON` can point to a custom interpreter.
 */
object PythonRuntime {

    fun find(): List<String>? {
        val override = System.getenv("LOCALBYPASS_PYTHON")?.trim().orEmpty()
        if (override.isNotEmpty()) {
            val command = override.split(' ').filter { it.isNotBlank() }
            if (command.isNotEmpty() && isValid(command)) return command
        }

        val candidates = if (DopRuntime.isWindows) {
            listOf(
                listOf("python.exe"),
                listOf("python"),
                listOf("py", "-3"),
            )
        } else {
            listOf(
                listOf("python3"),
                listOf("python"),
            )
        }
        return candidates.firstOrNull { isValid(it) }
    }

    fun checkDependencies(python: List<String>, project: File): String? {
        val result = run(python + listOf("-c", "import cryptography, httpx"), project, 20_000)
            ?: return "Python не отвечает на запросы (таймаут 20 с)."
        if (result.first == 0) return null
        val hint = python.joinToString(" ")
        return buildString {
            append("Не установлены зависимости TGWSproxy (cryptography, httpx[http2]).\n")
            append("Выполните:\n")
            append(hint)
            append(" -m pip install cryptography \"httpx[http2]\"\n\n")
            append(result.second.takeLast(500).trim())
        }
    }

    private fun isValid(command: List<String>): Boolean {
        val result = run(command + "--version", null, 5_000) ?: return false
        if (result.first != 0) return false
        val match = Regex("""(\d+)\.(\d+)""").find(result.second) ?: return false
        val major = match.groupValues[1].toIntOrNull() ?: return false
        val minor = match.groupValues[2].toIntOrNull() ?: return false
        return major > 3 || (major == 3 && minor >= 9)
    }

    private fun run(command: List<String>, dir: File?, timeoutMs: Long): Pair<Int, String>? = try {
        val builder = ProcessBuilder(command)
        dir?.let { builder.directory(it) }
        builder.redirectErrorStream(true)
        val process = builder.start()
        if (!process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) {
            process.destroyForcibly()
            null
        } else {
            val text = runCatching { process.inputStream.bufferedReader().readText() }.getOrDefault("")
            process.exitValue() to text
        }
    } catch (_: Throwable) {
        null
    }
}
