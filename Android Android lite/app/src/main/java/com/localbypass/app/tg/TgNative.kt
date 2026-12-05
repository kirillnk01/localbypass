package com.localbypass.app.tg

import android.content.Context
import com.sun.jna.Library
import com.sun.jna.Native
import java.io.File

/** Экспорты libtgwsproxy.so (src/lib.rs в tg-ws-proxy-android). */
interface TgLib : Library {
    fun SetCfProxyCacheDir(dir: String)
    fun SetCfProxyConfig(enabled: Int, priority: Int, userDomain: String)
    fun SetCfWorkerDomains(domains: String)
    fun SetDisableSecure(v: Int)
    fun SetForceTestDc(v: Int)
    fun SetProxyProtocol(v: Int)
    fun SetPoolSize(size: Int)
    fun StartProxy(host: String, port: Int, dcIps: String, secret: String, verbose: Int): Int
    fun StopProxy(): Int
}

object TgNative {
    const val RESULT_ALREADY_RUNNING = -1
    const val RESULT_BIND_FAILED = -3
    const val RESULT_NO_LIBRARY = -100
    private const val LIB = "libtgwsproxy.so"

    @Volatile private var nativeDir: String? = null

    /** Подробности последней неудачной загрузки. Показываются в карточке ошибки и в журнале. */
    @Volatile var lastError: String = ""
        private set

    fun init(context: Context) {
        nativeDir = context.applicationInfo.nativeLibraryDir
    }

    @Volatile private var lib: TgLib? = null

    /** Ленивая загрузка с повтором: после неудачи следующая попытка снова пробует загрузить библиотеку. */
    private fun library(): TgLib? {
        lib?.let { return it }
        synchronized(this) {
            lib?.let { return it }
            lib = load()
            return lib
        }
    }

    private fun load(): TgLib? {
        val problems = mutableListOf<String>()
        // 1. Обычная загрузка по имени, как в оригинальном проекте
        try {
            System.loadLibrary("tgwsproxy")
        } catch (e: Throwable) {
            problems += "loadLibrary: ${e.message}"
        }
        // 2. JNA по имени
        try {
            return Native.load("tgwsproxy", TgLib::class.java)
        } catch (e: Throwable) {
            problems += "JNA по имени: ${e.message}"
        }
        // 3. JNA по полному пути к файлу в папке нативных библиотек
        val dir = nativeDir
        if (dir != null) {
            val file = File(dir, LIB)
            if (file.exists()) {
                try {
                    return Native.load(file.absolutePath, TgLib::class.java)
                } catch (e: Throwable) {
                    problems += "JNA по пути: ${e.message}"
                }
            } else {
                problems += "нет файла $LIB в $dir (содержимое: ${File(dir).list()?.joinToString().orEmpty()})"
            }
        }
        lastError = problems.joinToString(" | ")
        return null
    }

    /**
     * Возвращает 0 при успехе, иначе код ошибки RESULT_*.
     *
     * Настройки применяются до StartProxy: ядро читает их один раз при старте.
     * Прямые IP передаются строкой `2:ip,3:ip,...` (тот же формат, что `--dc-ip`).
     */
    fun start(cacheDir: String, port: Int, secret: String, config: VantaConfig): Int {
        val l = library() ?: return RESULT_NO_LIBRARY
        val dcIps = VantaArgs.effectiveDcOverrides(config.dcIpOverrides).joinToString(",")
        val worker = VantaArgs.normalizeDomain(config.cfWorkerDomain)

        l.SetCfProxyCacheDir(cacheDir)
        // CF-фолбэк оставляем включённым: он нужен как резерв, когда прямое WS
        // к конкретному DC недоступно. Приоритет всегда у прямого WS.
        l.SetCfProxyConfig(1, 0, "")
        l.SetCfWorkerDomains(if (VantaArgs.isValidDomain(worker)) worker else "")
        l.SetDisableSecure(if (config.cfDisableTls) 1 else 0)
        l.SetForceTestDc(0)
        l.SetProxyProtocol(0)
        l.SetPoolSize(if (config.preferDirectWs) 4 else 0)

        return l.StartProxy("127.0.0.1", port, dcIps, secret, 0)
    }

    fun stop(): Int = library()?.StopProxy() ?: RESULT_NO_LIBRARY
}
