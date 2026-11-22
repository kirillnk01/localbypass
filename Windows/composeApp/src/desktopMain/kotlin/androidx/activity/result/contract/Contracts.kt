package androidx.activity.result.contract

import android.net.Uri
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

/**
 * Desktop implementations of the Android activity-result contracts used by the
 * ported UI. File pickers are real native dialogs; permissions are granted.
 */
abstract class ActivityResultContract<I, O> {
    abstract fun execute(input: I): O?
}

class ActivityResultContracts {

    class GetContent : ActivityResultContract<String, Uri?>() {
        override fun execute(input: String): Uri? = openFile(input)
    }

    class OpenDocument : ActivityResultContract<Array<String>, Uri?>() {
        override fun execute(input: Array<String>): Uri? = openFile(input.firstOrNull() ?: "*/*")
    }

    class CreateDocument(private val mime: String) : ActivityResultContract<String, Uri?>() {
        override fun execute(input: String): Uri? = saveFile(input)
    }

    class RequestPermission : ActivityResultContract<String, Boolean>() {
        override fun execute(input: String): Boolean = true
    }

    class StartActivityForResult : ActivityResultContract<android.content.Intent, Boolean>() {
        override fun execute(input: android.content.Intent): Boolean {
            com.localbypass.app.core.DesktopHost.startIntent(input)
            return true
        }
    }
}

private fun extensionsFor(mime: String): List<String> = when {
    mime.contains("gif") -> listOf("gif")
    mime.contains("image") -> listOf("png", "jpg", "jpeg", "webp", "gif", "bmp")
    mime.contains("json") -> listOf("json")
    mime.contains("zip") -> listOf("zip")
    else -> emptyList()
}

private fun openFile(mime: String): Uri? {
    val extensions = extensionsFor(mime)
    val chooser = JFileChooser().apply {
        dialogTitle = "Выберите файл"
        fileSelectionMode = JFileChooser.FILES_ONLY
        if (extensions.isNotEmpty()) {
            fileFilter = FileNameExtensionFilter(extensions.joinToString(", "), *extensions.toTypedArray())
        }
    }
    return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
        chooser.selectedFile?.let { Uri.fromFile(it) }
    } else {
        null
    }
}

private fun saveFile(name: String): Uri? {
    val suggested = java.io.File(name.ifBlank { "localbypass-backup.zip" })
    val chooser = JFileChooser().apply {
        dialogTitle = "Сохранить файл"
        selectedFile = if (suggested.isAbsolute) suggested
        else java.io.File(java.io.File(System.getProperty("user.home")), suggested.name)
    }
    return if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
        chooser.selectedFile?.let { Uri.fromFile(it) }
    } else {
        null
    }
}
