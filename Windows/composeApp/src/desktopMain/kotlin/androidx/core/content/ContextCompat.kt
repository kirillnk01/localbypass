package androidx.core.content

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.io.File

object ContextCompat {
    fun checkSelfPermission(context: Context, permission: String): Int = 0

    fun startActivity(context: Context, intent: Intent) {
        context.startActivity(intent)
    }
}

/** Files are directly reachable on desktop, so no content-provider dance is needed. */
object FileProvider {
    fun getUriForFile(context: Context, authority: String, file: File): Uri = Uri.fromFile(file)
}
