package android.widget

import android.content.Context
import com.localbypass.app.core.DesktopHost

/** Desktop toasts are shown by the Compose shell as a snackbar. */
class Toast private constructor(private val text: CharSequence) {

    fun show() {
        DesktopHost.toast(text.toString())
    }

    companion object {
        const val LENGTH_SHORT = 0
        const val LENGTH_LONG = 1

        fun makeText(context: Context?, text: CharSequence, duration: Int): Toast = Toast(text)
    }
}
