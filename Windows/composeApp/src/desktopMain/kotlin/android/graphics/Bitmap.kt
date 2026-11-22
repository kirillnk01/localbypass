package android.graphics

/** Simple ARGB bitmap used by the QR-code helpers. */
class Bitmap(val width: Int, val height: Int, val pixels: IntArray) {

    enum class Config { ARGB_8888 }

    fun getPixel(x: Int, y: Int): Int = pixels[y * width + x]

    companion object {
        @JvmStatic
        fun createBitmap(colors: IntArray, width: Int, height: Int, config: Config): Bitmap =
            Bitmap(width, height, colors)

        @JvmStatic
        fun createBitmap(width: Int, height: Int, config: Config): Bitmap =
            Bitmap(width, height, IntArray(width * height))
    }
}

object Color {
    const val BLACK = 0xFF000000.toInt()
    const val WHITE = 0xFFFFFFFF.toInt()
    const val TRANSPARENT = 0

    fun parseColor(color: String): Int {
        val value = color.trim()
        return when {
            value.startsWith("#") -> value.removePrefix("#").toLong(16).let { raw ->
                if (raw <= 0xFFFFFF) (0xFF000000L or raw).toInt() else raw.toInt()
            }
            else -> BLACK
        }
    }

    fun red(color: Int): Int = (color shr 16) and 0xFF
    fun green(color: Int): Int = (color shr 8) and 0xFF
    fun blue(color: Int): Int = color and 0xFF
    fun alpha(color: Int): Int = (color ushr 24) and 0xFF
    fun rgb(red: Int, green: Int, blue: Int): Int = (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
    fun argb(alpha: Int, red: Int, green: Int, blue: Int): Int = (alpha shl 24) or (red shl 16) or (green shl 8) or blue
}
