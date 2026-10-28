package com.localbypass.app.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

object Links {
    const val CHANNEL = "https://t.me/localbypassfuckrkn"
    /** Всегда ведёт на самый новый стабильный релиз: файл называется одинаково в каждой версии. */
    const val WINDOWS = "https://github.com/kirillnk01/localbypass/releases/latest/download/LocalBypass-Windows-Setup.exe"
}

/** Открывает адрес во внешнем приложении. Возвращает false, если подходящего приложения нет. */
fun openUrl(context: Context, url: String): Boolean = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    true
} catch (_: ActivityNotFoundException) {
    false
}
