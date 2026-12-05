package com.localbypass.app.core

import kotlinx.coroutines.CoroutineScope

/**
 * ByeDPI (`dop/ciadpi` or `dop/ciadpi.exe`) as a managed child process.
 *
 * The strategy arguments are always taken from the parsed `dop/presets.js`
 * configuration; only the listen endpoint is appended by the app.
 */
class ByeDpiManager(
    scope: CoroutineScope,
    settings: SettingsRepository,
) : DesktopServiceBase(scope, settings), ByeDpiController {

    @Volatile
    private var config: ByeDpiConfig? = null

    override val label: String = "ByeDPI"

    override fun start(config: ByeDpiConfig, preferredPort: Int) {
        this.config = config
        launchStart(preferredPort)
    }

    override fun stop() {
        launchStop()
    }

    override fun restart(config: ByeDpiConfig, preferredPort: Int) {
        this.config = config
        launchRestart(preferredPort)
    }

    override fun prepare(port: Int): Prepared {
        val chosen = config ?: throw IllegalStateException("Конфигурация ByeDPI не выбрана")
        val binary = DopRuntime.byeDpiBinary(settings.dopPath.value)
            ?: throw IllegalStateException(
                "Не найден ciadpi. Положите ciadpi.exe в dop/ или укажите папку dop в настройках."
            )
        // Неподдерживаемые флаги (например, -S) отбрасывает ByeDpiArgs.build —
        // ровно так же, как это делает автоподбор. Один и тот же конфиг
        // проверяется и запускается одинаково.
        val args = ByeDpiArgs.build(chosen.args, "127.0.0.1", port)
            ?: throw IllegalStateException("Некорректные аргументы конфигурации: ${chosen.args}")

        return Prepared(
            command = listOf(binary.absolutePath) + args,
            configId = chosen.id,
            binary = binary.absolutePath,
        )
    }
}
