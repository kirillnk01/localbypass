package com.localbypass.app.ui

import android.hardware.Camera
import android.os.Handler
import android.os.Looper
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.zxing.BinaryBitmap
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader

/**
 * Камера для сканирования QR-кода (ZXing). Вызывает onResult один раз с текстом кода.
 * Работает на Android 5 и новее: использует камеру, доступную на всех версиях.
 */
@Composable
fun QrScannerView(onResult: (String) -> Unit) {
    val done = remember { BooleanArray(1) }
    AndroidView(
        modifier = Modifier.fillMaxWidth().height(320.dp),
        factory = { ctx ->
            SurfaceView(ctx).apply {
                val mainHandler = Handler(Looper.getMainLooper())
                holder.addCallback(object : SurfaceHolder.Callback {
                    private var camera: Camera? = null

                    override fun surfaceCreated(h: SurfaceHolder) {
                        try {
                            val c = Camera.open()
                            camera = c
                            c.setDisplayOrientation(90)
                            val params = c.parameters
                            val size = params.supportedPreviewSizes?.firstOrNull { it.width <= 800 } ?: params.previewSize
                            params.setPreviewSize(size.width, size.height)
                            c.parameters = params
                            c.setPreviewDisplay(h)
                            c.setPreviewCallback { data, _ ->
                                if (!done[0]) {
                                    val text = decodeQr(data, size.width, size.height)
                                    if (text != null) {
                                        done[0] = true
                                        mainHandler.post { onResult(text) }
                                    }
                                }
                            }
                            c.startPreview()
                        } catch (_: Exception) {
                        }
                    }

                    override fun surfaceChanged(h: SurfaceHolder, format: Int, width: Int, height: Int) {
                    }

                    override fun surfaceDestroyed(h: SurfaceHolder) {
                        try {
                            camera?.setPreviewCallback(null)
                            camera?.stopPreview()
                            camera?.release()
                        } catch (_: Exception) {
                        }
                        camera = null
                    }
                })
            }
        }
    )
}

/** Ищет QR-код в кадре NV21. Возвращает текст или null. */
private fun decodeQr(data: ByteArray, width: Int, height: Int): String? {
    return try {
        val source = PlanarYUVLuminanceSource(data, width, height, 0, 0, width, height, false)
        QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text
    } catch (_: Exception) {
        null
    }
}
