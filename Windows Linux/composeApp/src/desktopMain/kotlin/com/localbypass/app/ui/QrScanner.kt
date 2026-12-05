package com.localbypass.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.common.HybridBinarizer
import com.localbypass.app.state.trNow
import com.localbypass.app.ui.lite.liteButtonShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * Desktop replacement for the Android camera scanner.
 *
 * There is no camera in the Compose desktop window, so the QR code is read from
 * a screenshot/picture: the rest of the flow (address, download, import) is the
 * same as on the phone.
 */
@Composable
fun QrScannerView(onResult: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val file = uri.file
        if (file == null || !file.isFile) {
            message = trNow("Не удалось открыть изображение.", "Could not open the image.")
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            message = null
            val text = withContext(Dispatchers.IO) { readQr(file) }
            if (text != null) onResult(text) else {
                message = trNow(
                    "QR-код не найден. Выберите снимок экрана целиком.",
                    "No QR code found. Pick a full screenshot."
                )
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.QrCode2,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp),
            )
        }
        Text(
            trNow(
                "На компьютере камера недоступна: выберите картинку с QR-кодом — например, снимок экрана второго телефона.",
                "There is no camera on desktop: pick an image with the QR code — for example a screenshot from the other phone."
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        message?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(2.dp))
        OutlinedButton(
            onClick = { pick.launch("image/*") },
            shape = liteButtonShape(),
        ) {
            Text(trNow("Выбрать изображение", "Choose an image"), maxLines = 1, softWrap = false)
        }
    }
}

/** Decodes the first QR code found in the image, or null. */
private fun readQr(file: File): String? = try {
    val image = ImageIO.read(file) ?: return null
    val source = BufferedImageLumaSource(image)
    MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source))).text
} catch (_: Throwable) {
    null
}

/** Minimal zxing luminance source over a Java image (zxing-core only is bundled). */
private class BufferedImageLumaSource(private val image: BufferedImage) :
    com.google.zxing.LuminanceSource(image.width, image.height) {

    override fun getRow(y: Int, row: ByteArray?): ByteArray {
        val w = width
        val out = row?.takeIf { it.size >= w } ?: ByteArray(w)
        val pixels = IntArray(w)
        image.getRGB(0, y, w, 1, pixels, 0, w)
        for (x in 0 until w) {
            val c = pixels[x]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            out[x] = ((r * 299 + g * 587 + b * 114) / 1000).toByte()
        }
        return out
    }

    override fun getMatrix(): ByteArray {
        val w = width
        val h = height
        val out = ByteArray(w * h)
        var offset = 0
        for (y in 0 until h) {
            getRow(y, null).copyInto(out, offset)
            offset += w
        }
        return out
    }
}
