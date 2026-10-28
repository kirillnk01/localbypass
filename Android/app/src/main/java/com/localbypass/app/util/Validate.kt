package com.localbypass.app.util

object Validate {
    private val ipv4 = Regex("""^((25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)\.){3}(25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)$""")

    fun isIpv4(value: String): Boolean = ipv4.matches(value.trim())

    fun isPort(value: String): Boolean = value.toIntOrNull()?.let { it in 1024..65535 } == true
}
