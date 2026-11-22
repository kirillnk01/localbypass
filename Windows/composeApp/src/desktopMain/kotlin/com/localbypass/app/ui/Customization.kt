package com.localbypass.app.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState
import com.localbypass.app.ui.lite.liteButtonShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Bitmap as SkBitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.Image as SkImage
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Работа с фото и гифками: копия в папку приложения и декодирование с уменьшением. */
object Photos {
    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif")

    /** Расширение файла по типу содержимого: важно для гифок и анимированных WebP. */
    fun extensionFor(context: Context, uri: Uri): String {
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        val fromMime = when {
            mime == null -> null
            mime.contains("gif", ignoreCase = true) -> "gif"
            mime.contains("webp", ignoreCase = true) -> "webp"
            mime.contains("png", ignoreCase = true) -> "png"
            mime.contains("jpeg", ignoreCase = true) || mime.contains("jpg", ignoreCase = true) -> "jpg"
            else -> null
        }
        if (fromMime != null) return ".$fromMime"
        // Не все провайдеры отдают MIME: пробуем угадать по имени файла.
        val raw = (uri.lastPathSegment ?: "").substringAfterLast('.', "").lowercase()
        val guessed = imageExtensions.firstOrNull { it == raw }
            ?: if (raw == "jpeg") "jpg" else null
        return if (guessed != null) ".$guessed" else ".jpg"
    }

    /** Копирует выбранное фото или гифку в файлы приложения. Возвращает путь или null при ошибке. */
    fun copyFrom(context: Context, uri: Uri, baseName: String): String? {
        return try {
            val dest = File(context.filesDir, baseName + extensionFor(context, uri))
            val input = context.contentResolver.openInputStream(uri) ?: return null
            input.use { src -> dest.outputStream().use { src.copyTo(it) } }
            dest.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    /** Декодирует фото. На desktop изображение читает Skia: PNG, JPEG, WebP, BMP, HEIC/AVIF. */
    fun decode(path: String?, maxSide: Int = 1600): ImageBitmap? {
        if (path.isNullOrEmpty() || !File(path).exists()) return null
        return runCatching {
            val bytes = File(path).readBytes()
            SkImage.makeFromEncoded(bytes).toComposeImageBitmap()
        }.getOrNull()
    }

    /** Гифка или анимированный WebP? Проверяем подпись файла. */
    fun isAnimated(path: String?): Boolean {
        if (path.isNullOrEmpty()) return false
        val file = File(path)
        if (!file.exists() || file.length() < 6) return false
        return try {
            file.inputStream().use { input ->
                val head = ByteArray(12)
                val n = input.read(head)
                if (n >= 6) {
                    val sig = String(head, 0, 6, Charsets.US_ASCII)
                    if (sig == "GIF87a" || sig == "GIF89a") return true
                }
                if (n >= 12 &&
                    String(head, 0, 4, Charsets.US_ASCII) == "RIFF" &&
                    String(head, 8, 4, Charsets.US_ASCII) == "WEBP"
                ) {
                    return indexOfAscii(file.readBytes(), "ANIM") >= 0
                }
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    /** Декодирует анимацию в покадровый источник Skia. null, если кадр один или файл не читается. */
    fun decodeAnimation(path: String?): GifAnimation? {
        if (path.isNullOrEmpty() || !File(path).exists()) return null
        return runCatching {
            val codec = Codec.makeFromData(Data.makeFromBytes(File(path).readBytes()))
            val frames = codec.frameCount
            if (frames <= 1) {
                codec.close()
                return@runCatching null
            }
            val info = codec.imageInfo
            val bitmap = SkBitmap()
            if (!bitmap.allocN32Pixels(info.width, info.height)) {
                codec.close()
                return@runCatching null
            }
            val durations = IntArray(frames) { i -> codec.getFrameInfo(i).duration.coerceAtLeast(16) }
            GifAnimation(
                codec = codec,
                bitmap = bitmap,
                image = bitmap.asComposeImageBitmap(),
                width = info.width,
                height = info.height,
                durations = durations,
            )
        }.getOrNull()
    }

    fun delete(path: String?) {
        if (path.isNullOrEmpty()) return
        runCatching { File(path).delete() }
    }

    private fun indexOfAscii(data: ByteArray, needle: String): Int {
        val bytes = needle.toByteArray(Charsets.US_ASCII)
        if (bytes.isEmpty() || data.size < bytes.size) return -1
        outer@ for (i in 0..data.size - bytes.size) {
            for (j in bytes.indices) {
                if (data[i + j] != bytes[j]) continue@outer
            }
            return i
        }
        return -1
    }
}

/**
 * Покадровая анимация Skia.
 *
 * Кадры гифки зависят от предыдущих, поэтому они декодируются строго по порядку;
 * при переходе назад (зацикливание) декодер перезапускается с нулевого кадра.
 */
class GifAnimation internal constructor(
    private val codec: Codec,
    private val bitmap: SkBitmap,
    val image: ImageBitmap,
    val width: Int,
    val height: Int,
    private val durations: IntArray,
) {
    val duration: Int = durations.sum()

    private var decoded = -1

    @Synchronized
    fun seek(frame: Int) {
        val target = frame.coerceIn(0, durations.lastIndex)
        if (target == decoded) return
        if (target == 0 || target < decoded) {
            codec.readPixels(bitmap, 0)
            decoded = 0
        }
        while (decoded < target) {
            val next = decoded + 1
            codec.readPixels(bitmap, next, decoded)
            decoded = next
        }
    }

    fun frameAt(elapsedMs: Long): Int {
        if (duration <= 0) return 0
        var rest = (elapsedMs % duration).toInt()
        for (i in durations.indices) {
            if (rest < durations[i]) return i
            rest -= durations[i]
        }
        return durations.lastIndex
    }

    fun close() {
        runCatching { codec.close() }
    }
}

/** Источник картинки: обычное фото или анимированная гифка. */
sealed interface MediaSource {
    class Still(val bitmap: ImageBitmap) : MediaSource
    class Animated(val animation: GifAnimation) : MediaSource
}

private fun loadMedia(path: String?, maxSide: Int): MediaSource? {
    if (path.isNullOrEmpty() || !File(path).exists()) return null
    Photos.decodeAnimation(path)?.let { return MediaSource.Animated(it) }
    return Photos.decode(path, maxSide)?.let { MediaSource.Still(it) }
}

/** Картинка из файла, декодируется в фоновом потоке. null, если пути нет или файл не читается. */
@Composable
fun rememberImage(path: String?): ImageBitmap? {
    val image by produceState<ImageBitmap?>(initialValue = null, key1 = path) {
        value = withContext(Dispatchers.IO) { Photos.decode(path) }
    }
    return image
}

/** Медиа из файла: фото или гифка. */
@Composable
fun rememberMedia(path: String?, maxSide: Int = 1600): MediaSource? {
    val media by produceState<MediaSource?>(initialValue = null, key1 = path, key2 = maxSide) {
        val loaded = withContext(Dispatchers.IO) { loadMedia(path, maxSide) }
        value = loaded
        awaitDispose {
            (loaded as? MediaSource.Animated)?.animation?.close()
        }
    }
    return media
}

/**
 * Показывает фото или гифку в любом месте приложения. Гифки проигрываются на Canvas,
 * без сторонних библиотек: один декодер на файл, кадры обновляются по кадровому такту экрана.
 */
@Composable
fun MediaImage(
    path: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    alpha: Float = 1f,
    contentDescription: String? = null,
    maxSide: Int = 1600,
) {
    val media = rememberMedia(path, maxSide)
    when (val m = media) {
        is MediaSource.Still -> Image(
            bitmap = m.bitmap,
            contentDescription = contentDescription,
            contentScale = contentScale,
            alpha = alpha,
            modifier = modifier,
        )
        is MediaSource.Animated -> GifCanvas(m.animation, contentScale, alpha, modifier)
        null -> Unit
    }
}

/** Анимированная гифка на Canvas с центрированием и обрезкой как у ContentScale. */
@Composable
private fun GifCanvas(animation: GifAnimation, contentScale: ContentScale, alpha: Float, modifier: Modifier) {
    val reduce = effectiveReduceMotion()
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    // Запоминаем прозрачность в локальной переменной: внутри graphicsLayer имя alpha занято свойством слоя.
    val layerAlpha = alpha
    val duration = remember(animation) { animation.duration }
    var elapsed by remember(animation) { mutableLongStateOf(0L) }
    androidx.compose.runtime.LaunchedEffect(animation, reduce, windowFocused, duration) {
        if (reduce || !windowFocused || duration <= 0) {
            elapsed = 0L
            return@LaunchedEffect
        }
        val started = withFrameNanos { it }
        // Пока анимация нужна — идём по кадрам экрана. Гифка зацикливается через остаток времени.
        while (true) {
            withFrameNanos { now -> elapsed = (now - started) / 1_000_000L }
        }
    }
    Canvas(modifier.graphicsLayer { this.alpha = layerAlpha }) {
        val movieW = animation.width.toFloat()
        val movieH = animation.height.toFloat()
        if (movieW <= 0f || movieH <= 0f) return@Canvas
        val frame = if (duration > 0) animation.frameAt(elapsed) else 0
        animation.seek(frame)
        val scale = when (contentScale) {
            ContentScale.Fit -> min(size.width / movieW, size.height / movieH)
            ContentScale.FillBounds -> 1f
            else -> max(size.width / movieW, size.height / movieH)
        }
        val dstW = if (contentScale == ContentScale.FillBounds) size.width else movieW * scale
        val dstH = if (contentScale == ContentScale.FillBounds) size.height else movieH * scale
        val dx = (size.width - dstW) / 2f
        val dy = (size.height - dstH) / 2f
        drawImage(
            image = animation.image,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(animation.width, animation.height),
            dstOffset = IntOffset(dx.roundToInt(), dy.roundToInt()),
            dstSize = IntSize(dstW.roundToInt(), dstH.roundToInt()),
            filterQuality = FilterQuality.Medium,
        )
    }
}

/** Открывает галерею. Возвращает функцию запуска выбора. */
@Composable
fun rememberPhotoPicker(mime: String = "image/*", onPicked: (Uri) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onPicked(uri)
    }
    return { launcher.launch(mime) }
}

/** Строки настроек кастомизации: обои (фото или гифка) и подсказка про слои. */
@Composable
fun CustomizationRows() {
    val context = LocalContext.current
    val wall by AppState.wallpaperPath.collectAsState()
    val animated = remember(wall) { Photos.isAnimated(wall) }

    fun apply(uri: Uri) {
        val old = AppState.wallpaperPath.value
        val path = Photos.copyFrom(context, uri, "wallpaper_${System.currentTimeMillis()}")
        if (path != null) {
            AppState.setWallpaper(path)
            if (old.isNotEmpty() && old != path) Photos.delete(old)
        }
    }

    val pickPhoto = rememberPhotoPicker("image/*") { apply(it) }
    val pickGif = rememberPhotoPicker("image/gif") { apply(it) }

    Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(tr("Обои", "Wallpaper"), style = MaterialTheme.typography.titleSmall)
        if (wall.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(width = 96.dp, height = 128.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    MediaImage(
                        path = wall,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (animated) MediaBadge(tr("Гифка", "GIF"), Icons.Rounded.GifBox)
                    Text(
                        tr(
                            "Обои показываются на главном экране и в персонализации.",
                            "The wallpaper is shown on the home screen and in personalization."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = {
                        val old = AppState.wallpaperPath.value
                        AppState.setWallpaper("")
                        Photos.delete(old)
                    }) {
                        Text(tr("Убрать", "Remove"), maxLines = 1, softWrap = false)
                    }
                }
            }
        } else {
            Text(
                tr(
                    "Фото или .gif-анимация. Гифка проигрывается на главном экране.",
                    "A photo or .gif animation. GIFs play on the home screen."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(shape = liteButtonShape(), onClick = pickPhoto) {
                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(text = tr("Фото", "Photo"), maxLines = 1, softWrap = false)
            }
            OutlinedButton(shape = liteButtonShape(), onClick = pickGif) {
                Icon(Icons.Rounded.GifBox, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(text = tr(".gif анимация", ".gif animation"), maxLines = 1, softWrap = false)
            }
        }
    }
}

/** Небольшая плашка «GIF» или другая метка на карточке. */
@Composable
fun MediaBadge(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector? = null) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** Цвет для превью прозрачных изображений: не даёт гифке слиться с фоном. */
internal val MediaCheckerColor = Color(0x22000000)
