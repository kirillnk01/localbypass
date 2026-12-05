package androidx.compose.ui.platform

import android.content.res.Configuration
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import com.localbypass.app.core.DesktopHost

/**
 * Desktop counterparts of the Android composition locals the ported UI uses.
 * They are provided by `AppRoot` (window size) and default to host values.
 */
val LocalContext = staticCompositionLocalOf { DesktopHost.context }

val LocalView = staticCompositionLocalOf { DesktopHost.view }

val LocalConfiguration = compositionLocalOf { Configuration() }
