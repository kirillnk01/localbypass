package androidx.compose.material3

import android.content.Context
import androidx.compose.runtime.Composable

/**
 * Material You dynamic colours do not exist on desktop. The real Android 12+
 * implementation is referenced by the shared theme code, so these two functions
 * keep the same signature and fall back to the regular schemes.
 */
@Composable
fun dynamicDarkColorScheme(context: Context): ColorScheme = darkColorScheme()

@Composable
fun dynamicLightColorScheme(context: Context): ColorScheme = lightColorScheme()
