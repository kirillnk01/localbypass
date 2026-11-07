package com.localbypass.app.ui

import com.localbypass.app.ui.lite.liteButtonShape
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Работа с фото: копия в папку приложения и декодирование с уменьшением. */
object Photos {
    /** Копирует выбранное фото в файлы приложения. Возвращает путь или null при ошибке. */
    fun copyFrom(context: Context, uri: Uri, name: String): String? {
        return try {
            val dest = File(context.filesDir, name)
            val input = context.contentResolver.openInputStream(uri) ?: return null
            input.use { src -> dest.outputStream().use { src.copyTo(it) } }
            dest.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    /** Декодирует фото так, чтобы большая сторона была не больше maxSide (экономия памяти). */
    fun decode(path: String?, maxSide: Int = 1200): ImageBitmap? {
        if (path == null || !File(path).exists()) return null
        val probe = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, probe)
        var sample = 1
        while (probe.outWidth / sample > maxSide || probe.outHeight / sample > maxSide) sample *= 2
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
    }
}

/** Картинка из файла, декодируется в фоновом потоке. null, если пути нет или файл не читается. */
@Composable
fun rememberImage(path: String?): ImageBitmap? {
    val image by produceState<ImageBitmap?>(initialValue = null, key1 = path) {
        value = withContext(Dispatchers.IO) { Photos.decode(path) }
    }
    return image
}

/** Открывает галерею. Возвращает функцию запуска выбора. */
@Composable
fun rememberPhotoPicker(onPicked: (Uri) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onPicked(uri)
    }
    return { launcher.launch("image/*") }
}

/** Строки настроек кастомизации: обои и стикер из фото. */
@Composable
fun CustomizationRows() {
    val context = LocalContext.current
    val wall by AppState.wallpaperPath.collectAsState()
    val pickWall = rememberPhotoPicker { uri ->
        Photos.copyFrom(context, uri, "wallpaper.jpg")?.let { AppState.setWallpaper(it) }
    }

    Column(Modifier.padding(top = 8.dp)) {
        Text(tr("Обои", "Wallpaper"), style = MaterialTheme.typography.titleSmall)
        Row {
            OutlinedButton(shape = liteButtonShape(), onClick = pickWall) { Text(text = tr("Выбрать фото", "Choose photo"), maxLines = 1, softWrap = false) }
            if (wall.isNotEmpty()) TextButton(onClick = { AppState.setWallpaper("") }) { Text(text = tr("Убрать", "Remove"), maxLines = 1, softWrap = false) }
        }
    }
}
