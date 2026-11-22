package android.util

object Base64 {
    const val DEFAULT = 0
    const val NO_WRAP = 2
    const val NO_PADDING = 1

    fun encodeToString(input: ByteArray, flags: Int): String {
        val encoded = java.util.Base64.getEncoder().encodeToString(input)
        return if (flags and NO_WRAP != 0) encoded else encoded
    }

    fun decode(text: String, flags: Int): ByteArray =
        java.util.Base64.getMimeDecoder().decode(text.trim())
}
