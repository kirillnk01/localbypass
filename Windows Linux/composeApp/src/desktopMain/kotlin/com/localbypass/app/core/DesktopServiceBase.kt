package com.localbypass.app.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit

/**
 * Shared lifecycle for an external process managed by the application:
 * start -> wait for the listening port -> stream logs -> watchdog with auto-restart.
 *
 * Subclasses only describe how a process is launched ([prepare]); everything
 * else (ports, state, logs, restart policy, shutdown) is handled here.
 */
abstract class DesktopServiceBase(
    protected val scope: CoroutineScope,
    protected val settings: SettingsRepository,
) : ServiceController {

    protected val _state = MutableStateFlow(ServiceState())
    override val state: StateFlow<ServiceState> = _state.asStateFlow()

    protected val _logs = MutableStateFlow<List<LogLine>>(emptyList())
    override val logs: StateFlow<List<LogLine>> = _logs.asStateFlow()

    private val mutex = Mutex()
    @Volatile
    private var process: Process? = null
    private var pumpJob: Job? = null
    private var watchJob: Job? = null
    @Volatile
    private var stopRequested = false
    private var restarts = 0
    private var activePort: Int? = null
    private var activePreferredPort = 0

    protected data class Prepared(
        val command: List<String>,
        val workDir: File? = null,
        val env: Map<String, String> = emptyMap(),
        val configId: String? = null,
        val binary: String? = null,
    )

    /** Builds the process command for the actual (already reserved) port. */
    protected abstract fun prepare(port: Int): Prepared

    protected abstract val label: String

    override fun clearLogs() {
        _logs.value = emptyList()
    }

    protected fun launchStart(preferredPort: Int) {
        scope.launch { mutex.withLock { doStart(preferredPort) } }
    }

    protected fun launchRestart(preferredPort: Int) {
        stopRequested = true
        scope.launch { mutex.withLock { doStop(); doStart(preferredPort) } }
    }

    protected fun launchStop() {
        stopRequested = true
        scope.launch { mutex.withLock { doStop() } }
    }

    override fun close() {
        stopRequested = true
        runCatching { watchJob?.cancel() }
        runCatching { pumpJob?.cancel() }
        val proc = process
        process = null
        runCatching {
            proc?.destroy()
            if (proc?.waitFor(1, TimeUnit.SECONDS) != true) proc?.destroyForcibly()
        }
        Ports.release(activePort)
        activePort = null
        _state.value = ServiceState(status = Status.OFF)
    }

    private suspend fun doStart(preferredPort: Int) = withContext(Dispatchers.IO) {
        if (process?.isAlive == true) return@withContext
        stopRequested = false
        watchJob?.cancel()
        watchJob = null
        pumpJob?.cancel()
        pumpJob = null

        activePreferredPort = preferredPort
        Ports.release(activePort)
        activePort = null
        _state.value = _state.value.copy(status = Status.STARTING, error = null, port = null, since = 0)

        val port = try {
            Ports.allocate(preferredPort)
        } catch (t: Throwable) {
            fail(t.message ?: "Не удалось подобрать свободный порт")
            return@withContext
        }
        activePort = port

        val prepared = try {
            prepare(port)
        } catch (t: Throwable) {
            Ports.release(port)
            activePort = null
            fail(t.message ?: t.toString())
            return@withContext
        }

        // Секрет прокси не должен попадать в журнал: печатаем команду с ***.
        appendLog("[${label}] ${VantaArgs.describe(prepared.command)}", LogLevel.INFO)

        val proc = try {
            val builder = ProcessBuilder(prepared.command)
            prepared.workDir?.let { builder.directory(it) }
            if (prepared.env.isNotEmpty()) builder.environment().putAll(prepared.env)
            builder.redirectErrorStream(true)
            builder.start()
        } catch (t: Throwable) {
            Ports.release(port)
            activePort = null
            fail("Не удалось запустить $label: ${t.message ?: t}")
            return@withContext
        }

        process = proc
        _state.value = ServiceState(
            status = Status.STARTING,
            port = port,
            pid = runCatching { proc.pid() }.getOrNull(),
            since = 0,
            restarts = restarts,
            configId = prepared.configId,
            binary = prepared.binary,
        )

        pumpJob = scope.launch(Dispatchers.IO) { pump(proc) }

        val ready = awaitPort(port, 20_000) { proc.isAlive && !stopRequested }
        if (stopRequested) return@withContext

        when {
            ready -> {
                _state.value = _state.value.copy(status = Status.ON, since = nowMillis(), error = null)
                appendLog("[$label] готов: 127.0.0.1:$port", LogLevel.INFO)
                watchJob = scope.launch(Dispatchers.IO) { watch(proc) }
            }

            !proc.isAlive -> {
                val code = runCatching { proc.exitValue() }.getOrNull()
                process = null
                Ports.release(port)
                activePort = null
                fail("$label завершился при запуске (код ${code ?: "?"}). Проверьте настройки и зависимости.")
            }

            else -> {
                runCatching { proc.destroyForcibly() }
                process = null
                Ports.release(port)
                activePort = null
                fail("$label не открыл порт 127.0.0.1:$port за 20 секунд.")
            }
        }
    }

    private suspend fun doStop() = withContext(Dispatchers.IO) {
        stopRequested = true
        watchJob?.cancel()
        watchJob = null
        pumpJob?.cancel()
        pumpJob = null

        val proc = process
        process = null
        Ports.release(activePort)
        activePort = null

        if (proc == null) {
            _state.value = ServiceState(status = Status.OFF)
            return@withContext
        }

        _state.value = _state.value.copy(status = Status.STOPPING)
        runCatching {
            proc.destroy()
            if (!proc.waitFor(5, TimeUnit.SECONDS)) {
                proc.destroyForcibly()
                proc.waitFor(3, TimeUnit.SECONDS)
            }
        }
        restarts = 0
        _state.value = ServiceState(status = Status.OFF)
        appendLog("[$label] остановлен", LogLevel.INFO)
    }

    private suspend fun watch(proc: Process) {
        val code = runCatching { proc.waitFor() }.getOrElse { -1 }
        if (stopRequested || process !== proc) return

        process = null
        Ports.release(activePort)
        activePort = null
        appendLog("[$label] процесс завершился (код $code)", LogLevel.WARN)

        val canRestart = settings.autoRestart.value && restarts < 5
        if (!canRestart) {
            _state.value = _state.value.copy(
                status = Status.ERROR,
                since = 0,
                error = "Процесс $label завершился (код $code). Автоперезапуск недоступен.",
            )
            return
        }

        restarts += 1
        _state.value = _state.value.copy(
            status = Status.STARTING,
            since = 0,
            restarts = restarts,
            error = "Автоперезапуск $label ($restarts/5)…",
        )
        delay(1_500)
        if (stopRequested) return
        mutex.withLock {
            if (!stopRequested && process == null) doStart(activePreferredPort)
        }
    }

    private fun pump(proc: Process) {
        runCatching {
            proc.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isNotBlank()) appendLog(redactLog(line), levelOf(line))
                }
            }
        }
    }

    /** Хук для вымарывания секретов из потока stdout дочернего процесса. */
    protected open fun redactLog(text: String): String = text

    protected fun appendLog(text: String, level: LogLevel = LogLevel.INFO) {
        val line = LogLine(nowMillis(), level, text)
        _logs.update { current -> (current + line).takeLast(1_000) }
    }

    private fun fail(message: String) {
        _state.value = ServiceState(status = Status.ERROR, error = message, restarts = restarts)
        appendLog(message, LogLevel.ERROR)
    }

    private fun awaitPort(port: Int, timeoutMs: Long, alive: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (!alive()) return false
            if (canConnect(port)) return true
            try {
                Thread.sleep(150)
            } catch (_: InterruptedException) {
                return false
            }
        }
        return false
    }

    private fun canConnect(port: Int): Boolean = try {
        Socket().use { it.connect(InetSocketAddress("127.0.0.1", port), 300) }
        true
    } catch (_: Throwable) {
        false
    }

    private fun levelOf(text: String): LogLevel {
        val lower = text.lowercase()
        return when {
            lower.contains("traceback") ||
                lower.contains("error") ||
                lower.contains("failed") ||
                lower.contains("exception") -> LogLevel.ERROR
            lower.contains("warn") -> LogLevel.WARN
            lower.contains("debug") -> LogLevel.DEBUG
            else -> LogLevel.INFO
        }
    }
}
