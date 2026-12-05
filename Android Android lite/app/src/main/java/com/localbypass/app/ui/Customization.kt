package com.localbypass.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Movie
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState
import com.localbypass.app.ui.lite.liteButtonShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min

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

    /** Декодирует фото так, чтобы большая сторона была не больше maxSide (экономия памяти). */
    fun decode(path: String?, maxSide: Int = 1600): ImageBitmap? {
        if (path.isNullOrEmpty() || !File(path).exists()) return null
        val probe = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, probe)
        var sample = 1
        while (probe.outWidth / sample > maxSide || probe.outHeight / sample > maxSide) sample *= 2
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
    }

    /** Гифка? Проверяем подпись файла (GIF87a/GIF89a), имя трогать не обязательно. */
    fun isAnimated(path: String?): Boolean {
        if (path.isNullOrEmpty()) return false
        val file = File(path)
        if (!file.exists() || file.length() < 6) return false
        return try {
            val head = ByteArray(6)
            file.inputStream().use { it.read(head) }
            val sig = String(head, Charsets.US_ASCII)
            sig == "GIF87a" || sig == "GIF89a"
        } catch (_: Exception) {
            false
        }
    }

    /** Декодирует гифку в Movie. null, если это не гифка или файл не читается. */
    @Suppress("DEPRECATION")
    fun decodeMovie(path: String?): Movie? {
        if (!isAnimated(path)) return null
        return runCatching { Movie.decodeFile(path) }.getOrNull()?.takeIf { it.width() > 0 && it.height() > 0 }
    }

    fun delete(path: String?) {
        if (path.isNullOrEmpty()) return
        runCatching { File(path).delete() }
    }
}

/** Источник картинки: обычное фото или анимированная гифка. */
sealed interface MediaSource {
    class Still(val bitmap: ImageBitmap) : MediaSource
    class Animated(val movie: Movie) : MediaSource
}

private fun loadMedia(path: String?, maxSide: Int): MediaSource? {
    if (path.isNullOrEmpty() || !File(path).exists()) return null
    Photos.decodeMovie(path)?.let { return MediaSource.Animated(it) }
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
        value = withContext(Dispatchers.IO) { loadMedia(path, maxSide) }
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
        is MediaSource.Animated -> GifCanvas(m.movie, contentScale, alpha, modifier)
        null -> Unit
    }
}

/** Анимированная гифка на Canvas с центрированием и обрезкой как у ContentScale. */
@Suppress("DEPRECATION")
@Composable
private fun GifCanvas(movie: Movie, contentScale: ContentScale, alpha: Float, modifier: Modifier) {
    val reduce = effectiveReduceMotion()
    val duration = remember(movie) { movie.duration().coerceAtLeast(0) }
    var elapsed by remember(movie) { mutableLongStateOf(0L) }
    androidx.compose.runtime.LaunchedEffect(movie, reduce, duration) {
        if (reduce || duration <= 0) {
            elapsed = 0L
            return@LaunchedEffect
        }
        val started = withFrameNanos { it }
        // Пока анимация нужна — идём по кадрам экрана. Гифка зацикливается через остаток времени.
        while (true) {
            withFrameNanos { now -> elapsed = (now - started) / 1_000_000L }
        }
    }
    Canvas(modifier.graphicsLayer { this.alpha = alpha }) {
        val movieW = movie.width().toFloat()
        val movieH = movie.height().toFloat()
        if (movieW <= 0f || movieH <= 0f) return@Canvas
        val scale = when (contentScale) {
            ContentScale.Fit -> min(size.width / movieW, size.height / movieH)
            ContentScale.FillBounds -> 1f
            else -> max(size.width / movieW, size.height / movieH)
        }
        val dx = (size.width - movieW * scale) / 2f
        val dy = (size.height - movieH * scale) / 2f
        val frame = if (duration > 0) (elapsed % duration).toInt() else 0
        movie.setTime(frame)
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            val save = native.save()
            native.translate(dx, dy)
            if (contentScale == ContentScale.FillBounds) {
                native.scale(size.width / movieW, size.height / movieH)
            } else {
                native.scale(scale, scale)
            }
            movie.draw(native, 0f, 0f)
            native.restoreToCount(save)
        }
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
                    "Фото или гифка. Гифка проигрывается на главном экране.",
                    "A photo or GIF. GIFs play on the home screen."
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
                Text(text = tr("Гифка", "GIF"), maxLines = 1, softWrap = false)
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
