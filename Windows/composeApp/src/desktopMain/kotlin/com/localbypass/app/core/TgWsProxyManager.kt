package com.localbypass.app.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

/**
 * TGWSproxy as a managed child process.
 *
 * `dop/tg-ws-proxy` is a Python project, therefore the app runs it through the
 * system Python. If a native `dop/tgwsproxy` binary is present it is preferred.
 */
class TgWsProxyManager(
    scope: CoroutineScope,
    settings: SettingsRepository,
) : DesktopServiceBase(scope, settings), TgWsProxyController {

    override val label: String = "TGWSproxy"

    override val secret: StateFlow<String?>
        get() = settings.tgSecret

    override fun start(preferredPort: Int) {
        launchStart(preferredPort)
    }

    override fun stop() {
        launchStop()
    }

    override fun restart(preferredPort: Int) {
        launchRestart(preferredPort)
    }

    override fun prepare(port: Int): Prepared {
        val dopFolder = settings.dopPath.value
        val effectiveSecret = settings.tgSecret.value

        DopRuntime.tgWsBinary(dopFolder)?.let { binary ->
            return Prepared(
                command = listOf(
                    binary.absolutePath,
                    "--host", "127.0.0.1",
                    "--port", port.toString(),
                    "--secret", effectiveSecret,
                ),
                binary = binary.absolutePath,
            )
        }

        val project = DopRuntime.tgWsProject(dopFolder)
            ?: throw IllegalStateException(
                "Не найден TGWSproxy. Ожидается dop/tg-ws-proxy (Python) или dop/tgwsproxy."
            )

        val python = PythonRuntime.find()
            ?: throw IllegalStateException(
                "Не найден Python 3.9+.\n" +
                    "Установите Python и зависимости:\n" +
                    "python -m pip install cryptography \"httpx[http2]\""
            )

        PythonRuntime.checkDependencies(python, project)?.let { throw IllegalStateException(it) }

        return Prepared(
            command = python + listOf(
                "-m", "proxy.tg_ws_proxy",
                "--host", "127.0.0.1",
                "--port", port.toString(),
                "--secret", effectiveSecret,
            ),
            workDir = project,
            env = mapOf(
                "PYTHONPATH" to project.absolutePath,
                "PYTHONUNBUFFERED" to "1",
                "PYTHONIOENCODING" to "utf-8",
                "PYTHONDONTWRITEBYTECODE" to "1",
            ),
            binary = python.joinToString(" "),
        )
    }
}
