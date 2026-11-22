package androidx.compose.ui.graphics

import android.graphics.Bitmap
import java.awt.image.BufferedImage

/** Converts the desktop QR/pixel bitmap into a Compose image. */
fun Bitmap.asImageBitmap(): ImageBitmap {
    val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    image.setRGB(0, 0, width, height, pixels, 0, width)
    return image.toComposeImageBitmap()
}
