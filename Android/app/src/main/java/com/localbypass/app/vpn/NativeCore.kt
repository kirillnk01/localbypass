package com.localbypass.app.vpn

/**
 * JNI-мост к libbyedpi.so: ByeDPI (ciadpi) и hev-socks5-tunnel.
 * Имена методов должны совпадать с Java_com_localbypass_app_vpn_NativeCore_* в cpp/.
 */
object NativeCore {
    init {
        System.loadLibrary("byedpi")
    }

    /** Блокирующий вызов: выполняйте в отдельном потоке. args[0] обязан быть именем программы. */
    external fun jniStartProxy(args: Array<String>): Int

    external fun jniStopProxy(): Int

    /** Блокирующий вызов: выполняйте в отдельном потоке. */
    external fun startTunnel(config: String, fd: Int): Int

    external fun stopTunnel()
}
