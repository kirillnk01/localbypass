package com.localbypass.app.ui

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.localbypass.app.ui.theme.LocalCompact

/** Форм-фактор: телефон, планшет или большой экран ТВ. Доступен всем экранам. */
enum class FormFactor { PHONE, TABLET, TV }

val LocalFormFactor = compositionLocalOf { FormFactor.PHONE }

/** ТВ: по наличию системной функции Android TV / Leanback. */
fun isTelevision(context: Context): Boolean {
    val pm = context.packageManager
    return pm.hasSystemFeature(PackageManager.FEATURE_TELEVISION) || pm.hasSystemFeature("android.software.leanback")
}

/** Множитель текста для ТВ: на расстоянии текст должен быть крупнее. */
@Composable
fun tvTextBoost(): Float = if (isTelevision(LocalContext.current)) 1.25f else 1f

/**
 * Адаптация под размер экрана и ориентацию:
 * телефон (узкий экран или портрет) — на всю ширину;
 * планшет и широкий экран, горизонталь — контент по центру, не длиннее 760 dp;
 * ТВ — то же, но с крупным текстом (см. tvTextBoost).
 */
@Composable
fun AdaptiveRoot(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val tv = isTelevision(context)
    // Только определяем форм-фактор. Фон с фигурами остаётся на весь экран (см. Backdrop)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 720.dp || maxWidth > maxHeight
        val form = when {
            tv -> FormFactor.TV
            wide -> FormFactor.TABLET
            else -> FormFactor.PHONE
        }
        // Низкий экран (горизонталь телефона): компактные отступы, чтобы всё помещалось
        val compact = LocalCompact.current || maxHeight < 500.dp
        CompositionLocalProvider(LocalFormFactor provides form, LocalCompact provides compact) {
            content()
        }
    }
}
