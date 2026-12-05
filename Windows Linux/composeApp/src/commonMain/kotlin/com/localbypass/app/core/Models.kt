package com.localbypass.app.core

import kotlinx.coroutines.flow.StateFlow

enum class Status { OFF, STARTING, ON, STOPPING, ERROR }

enum class DesktopOs { WINDOWS, LINUX, MACOS, ANDROID, OTHER }

enum class LogLevel { DEBUG, INFO, WARN, ERROR }

data class LogLine(
    val time: Long,
    val level: LogLevel,
    val text: String,
)

data class ServiceState(
    val status: Status = Status.OFF,
    val port: Int? = null,
    val pid: Long? = null,
    val error: String? = null,
    val since: Long = 0L,
    val restarts: Int = 0,
    val configId: String? = null,
    val binary: String? = null,
)

data class ByeDpiConfig(
    val id: String,
    val name: String,
    val description: String,
    val args: String,
    val platforms: List<String>,
) {
    fun supports(os: DesktopOs): Boolean {
        val wanted = when (os) {
            DesktopOs.WINDOWS -> "win32"
            DesktopOs.LINUX -> "linux"
            DesktopOs.MACOS -> "darwin"
            else -> return false
        }
        return platforms.any { it.equals(wanted, ignoreCase = true) }
    }

    val tags: Set<String> get() = PresetParser.tagsOf(args)
}

interface ServiceController {
    val state: StateFlow<ServiceState>
    val logs: StateFlow<List<LogLine>>
    fun clearLogs()
    fun close()
}

interface ByeDpiController : ServiceController {
    fun start(config: ByeDpiConfig, preferredPort: Int = 1080)
    fun stop()
    fun restart(config: ByeDpiConfig, preferredPort: Int = 1080)
}

interface TgWsProxyController : ServiceController {
    val secret: StateFlow<String?>
    fun start(preferredPort: Int = 1443)
    fun stop()
    fun restart(preferredPort: Int = 1443)
}
