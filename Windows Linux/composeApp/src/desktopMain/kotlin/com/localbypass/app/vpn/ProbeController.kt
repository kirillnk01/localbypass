package com.localbypass.app.vpn

import android.content.Context
import com.localbypass.app.core.ByeDpiArgs
import com.localbypass.app.core.DopRuntime
import com.localbypass.app.core.Ports
import com.localbypass.app.core.Services

/**
 * Runs a candidate ByeDPI configuration for the autopick probe on a dedicated
 * local port, then stops it. The probe port is separate from the live Aether
 * port, so testing never touches the running service.
 */
object ProbeController {

    @Volatile
    var port: Int = 1081
        private set

    @Volatile
    private var process: Process? = null

    @Volatile
    private var claimedPort: Int? = null

    fun processRunning(context: Context): Boolean = process?.isAlive == true

    fun start(context: Context, args: String): Boolean {
        stop(context)
        val binary = DopRuntime.byeDpiBinary(Services.settings.dopPath.value) ?: return false
        val chosenPort = runCatching { Ports.allocate(1081) }.getOrElse { return false }
        val fullArgs = ByeDpiArgs.build(args, "127.0.0.1", chosenPort, debug = false) ?: run {
            Ports.release(chosenPort)
            return false
        }
        return try {
            // ciadpi writes a line per connection even at debug level 1. Nobody reads
            // the probe output, so the pipe would fill up and the process would block
            // in the middle of the check. Discard it instead.
            val started = ProcessBuilder(listOf(binary.absolutePath) + fullArgs)
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .start()
            process = started
            claimedPort = chosenPort
            port = chosenPort
            true
        } catch (_: Throwable) {
            Ports.release(chosenPort)
            false
        }
    }

    fun stop(context: Context) {
        val current = process
        process = null
        runCatching {
            current?.destroy()
            if (current?.waitFor(1, java.util.concurrent.TimeUnit.SECONDS) != true) current?.destroyForcibly()
        }
        Ports.release(claimedPort)
        claimedPort = null
    }
}
