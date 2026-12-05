package com.localbypass.app.ui

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState
import com.localbypass.app.ui.theme.LocalCompact

/** Форм-фактор: телефон, планшет или большой экран ТВ. Доступен всем экранам. */
enum class FormFactor { PHONE, TABLET, TV }

val LocalFormFactor = compositionLocalOf { FormFactor.PHONE }

/** Максимальная ширина контента: на телефоне — на всю ширину, на планшете и ТВ — читаемая колонка. */
val FormFactor.contentMaxWidth: Dp
    get() = when (this) {
        FormFactor.PHONE -> Dp.Infinity
        FormFactor.TABLET -> 640.dp
        FormFactor.TV -> 760.dp
    }

/** Боковые поля, чтобы контент не прилипал к краям на широких экранах. */
val FormFactor.sideGap: Dp
    get() = if (this == FormFactor.PHONE) 0.dp else 16.dp

/** ТВ: по наличию системной функции Android TV / Leanback. */
fun isTelevision(context: Context): Boolean {
    val pm = context.packageManager
    return pm.hasSystemFeature(PackageManager.FEATURE_TELEVISION) || pm.hasSystemFeature("android.software.leanback")
}

/** Множитель текста для ТВ: на расстоянии текст должен быть крупнее. */
@Composable
fun tvTextBoost(): Float = if (isTelevision(LocalContext.current)) 1.25f else 1f

/**
 * Единая адаптация под размер экрана:
 * телефон (узкий экран или портрет) — на всю ширину;
 * планшет и широкий экран, горизонталь — контент по центру, не длиннее 640 dp;
 * ТВ — колонка до 760 dp и крупный текст (см. tvTextBoost).
 * Здесь же решается компактный режим, чтобы не дублировать логику в MainActivity.
 */
@Composable
fun AdaptiveRoot(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val tv = isTelevision(context)
    val compactMode by AppState.compactMode.collectAsState()
    // Только определяем форм-фактор. Фон с фигурами остаётся на весь экран (см. Backdrop)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 720.dp || maxWidth > maxHeight
        val form = when {
            tv -> FormFactor.TV
            wide -> FormFactor.TABLET
            else -> FormFactor.PHONE
        }
        // Маленький экран или горизонталь телефона: компактные отступы, чтобы всё помещалось
        val auto = maxHeight < 700.dp || maxWidth < 360.dp
        val compact = when (compactMode) {
            "always" -> true
            "never" -> false
            else -> auto
        }
        CompositionLocalProvider(LocalFormFactor provides form, LocalCompact provides compact) {
            content()
        }
    }
}
