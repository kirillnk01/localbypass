package com.localbypass.app.util

import android.content.Context
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.net.URI

fun copyToClipboard(context: Context, text: String) {
    runCatching {
        val clipboard = Toolkit.getDefaultToolkit().systemClipboard
        clipboard.setContents(StringSelection(text), null)
    }
}

fun clipboardText(context: Context): String? = runCatching {
    val clipboard = Toolkit.getDefaultToolkit().systemClipboard
    if (clipboard.isDataFlavorAvailable(DataFlavor.stringFlavor)) {
        clipboard.getData(DataFlavor.stringFlavor) as? String
    } else {
        null
    }
}.getOrNull()

/** Открывает Telegram с прокси. Возвращает false, если не удалось открыть ссылку. */
fun openTelegramLink(context: Context, link: String): Boolean = try {
    if (Desktop.isDesktopSupported()) {
        Desktop.getDesktop().browse(URI(link))
        true
    } else {
        false
    }
} catch (_: Exception) {
    false
}

/** На ПК системного «Поделиться» нет: текст просто попадает в буфер обмена. */
fun shareText(context: Context, text: String, title: String) {
    copyToClipboard(context, text)
    com.localbypass.app.core.DesktopHost.toast(
        com.localbypass.app.state.trNow("Скопировано в буфер обмена", "Copied to clipboard")
    )
}
