package com.localbypass.app.ui.theme

import com.localbypass.app.BuildConfig

import com.localbypass.app.ui.tvTextBoost
import com.localbypass.app.ui.AdaptiveRoot
import com.localbypass.app.state.trNow
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState

/** Набор цветов. Светлая версия задана явно, тёмная выводится из darkPrimary. */
data class Palette(
    val id: String,
    val name: String,
    val swatch: Color,
    val primary: Color,
    val primaryContainer: Color,
    val secondary: Color,
    val tertiary: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val onSurface: Color,
    val darkPrimary: Color
)

object Palettes {
    val all: List<Palette> get() = listOf(
        Palette("lavender", trNow("Лаванда", "Lavender"), Color(0xFFB57BFF),
            primary = Color(0xFF5B2BB8), primaryContainer = Color(0xFFC9ABFF),
            secondary = Color(0xFFFF8C8C), tertiary = Color(0xFFFFB3C7),
            background = Color(0xFFE9DEFF), surface = Color(0xFFF7F1FF), surfaceVariant = Color(0xFFD8C6FF),
            onSurface = Color(0xFF2A0A4A), darkPrimary = Color(0xFFCDB4FF)),
        Palette("coral", trNow("Коралл", "Coral"), Color(0xFFFF8C8C),
            primary = Color(0xFFC7364C), primaryContainer = Color(0xFFFFB3B3),
            secondary = Color(0xFF8E4FE0), tertiary = Color(0xFFFFD0D0),
            background = Color(0xFFFFE6E4), surface = Color(0xFFFFF5F4), surfaceVariant = Color(0xFFFFD0CC),
            onSurface = Color(0xFF3A0A10), darkPrimary = Color(0xFFFFB0AB)),
        Palette("mint", trNow("Мята", "Mint"), Color(0xFF6FE3C0),
            primary = Color(0xFF0F7A62), primaryContainer = Color(0xFFA8F0DA),
            secondary = Color(0xFF3F7CE0), tertiary = Color(0xFFBDF5E4),
            background = Color(0xFFE1F8F0), surface = Color(0xFFF4FCF9), surfaceVariant = Color(0xFFC6EFE0),
            onSurface = Color(0xFF062A22), darkPrimary = Color(0xFF8FE8CB)),
        Palette("ocean", trNow("Океан", "Ocean"), Color(0xFF6AA8FF),
            primary = Color(0xFF1F5FC9), primaryContainer = Color(0xFFB8D5FF),
            secondary = Color(0xFF00A3B5), tertiary = Color(0xFFC6E2FF),
            background = Color(0xFFE0ECFF), surface = Color(0xFFF5F9FF), surfaceVariant = Color(0xFFC4D9FF),
            onSurface = Color(0xFF0A1F3A), darkPrimary = Color(0xFFA7C8FF)),
        Palette("sunset", trNow("Закат", "Sunset"), Color(0xFFFFB06B),
            primary = Color(0xFFB3461E), primaryContainer = Color(0xFFFFCFA8),
            secondary = Color(0xFFE0609A), tertiary = Color(0xFFFFE0C2),
            background = Color(0xFFFFEBD9), surface = Color(0xFFFFF7F0), surfaceVariant = Color(0xFFFFD9B8),
            onSurface = Color(0xFF3A1A08), darkPrimary = Color(0xFFFFC08C)),
        Palette(
            id = "midnight", name = trNow("Полночь", "Midnight"), swatch = Color(0xFF2B1B6B),
            primary = Color(0xFF9C8CFF), primaryContainer = Color(0xFF33255E),
            secondary = Color(0xFF00E5FF), tertiary = Color(0xFFFF4FD8),
            background = Color(0xFF120C24), surface = Color(0xFF241A45), surfaceVariant = Color(0xFF33255E),
            onSurface = Color(0xFFEDE6FF), darkPrimary = Color(0xFF9C8CFF)
        ),
        Palette(
            id = "rose", name = trNow("Роза", "Rose"), swatch = Color(0xFFB3265A),
            primary = Color(0xFFB3265A), primaryContainer = Color(0xFFFFD9E2),
            secondary = Color(0xFF7D5260), tertiary = Color(0xFFEFB8C8),
            background = Color(0xFFFFF0F4), surface = Color(0xFFFFF8FA), surfaceVariant = Color(0xFFF2D5DE),
            onSurface = Color(0xFF3B0A1C), darkPrimary = Color(0xFFFFB1C8)
        ),
        Palette(
            id = "forest", name = trNow("Лес", "Forest"), swatch = Color(0xFF3B6B35),
            primary = Color(0xFF3B6B35), primaryContainer = Color(0xFFC2EDB4),
            secondary = Color(0xFF52634F), tertiary = Color(0xFFA8D6A0),
            background = Color(0xFFEEF8EA), surface = Color(0xFFF7FCF4), surfaceVariant = Color(0xFFD5E8CF),
            onSurface = Color(0xFF0E2A0A), darkPrimary = Color(0xFFA6D894)
        ),
        Palette(
            id = "sand", name = trNow("Песок", "Sand"), swatch = Color(0xFF7A5C1E),
            primary = Color(0xFF7A5C1E), primaryContainer = Color(0xFFFFDDB0),
            secondary = Color(0xFF6B5E47), tertiary = Color(0xFFD9C4A0),
            background = Color(0xFFFFF6E8), surface = Color(0xFFFFFBF4), surfaceVariant = Color(0xFFEEDCC0),
            onSurface = Color(0xFF2E1F05), darkPrimary = Color(0xFFEBC587)
        ),
        Palette(
            id = "aurora", name = trNow("Аврора", "Aurora"), swatch = Color(0xFF00897B),
            primary = Color(0xFF00897B), primaryContainer = Color(0xFFA7F3E6),
            secondary = Color(0xFF5C6BC0), tertiary = Color(0xFFB39DDB),
            background = Color(0xFFE8F6F4), surface = Color(0xFFF5FCFB), surfaceVariant = Color(0xFFC9EBE6),
            onSurface = Color(0xFF00302A), darkPrimary = Color(0xFF7FE3D2)
        ),
        Palette(
            id = "graphite", name = trNow("Графит", "Graphite"), swatch = Color(0xFF4A4F5C),
            primary = Color(0xFF4A4F5C), primaryContainer = Color(0xFFD9DEEA),
            secondary = Color(0xFF5E6472), tertiary = Color(0xFFB9C0CF),
            background = Color(0xFFEDEFF4), surface = Color(0xFFF8F9FC), surfaceVariant = Color(0xFFD3D8E3),
            onSurface = Color(0xFF171A22), darkPrimary = Color(0xFFC3CAD9)
        )
    )

    fun byId(id: String): Palette = all.firstOrNull { it.id == id } ?: all.first()
}

/** Радиус карточек и кнопок: 16, 28 или 40 dp, выбирается в настройках. */
val LocalCorner = compositionLocalOf { 28.dp }

/** Компактный режим для маленьких экранов: меньше отступов и кнопка питания меньше. */
val LocalCompact = compositionLocalOf { false }

/** Отключает бесконечные анимации (кнопка питания, вращение при запуске). */
val LocalReduceMotion = compositionLocalOf { false }

fun cornerDp(style: Int): Dp = when (style) {
    0 -> 16.dp
    2 -> 40.dp
    else -> 28.dp
}

private fun TextStyle.scaled(f: Float): TextStyle = copy(
    fontSize = if (fontSize.isSpecified) fontSize * f else fontSize,
    lineHeight = if (lineHeight.isSpecified) lineHeight * f else lineHeight
)

private fun scaledTypography(f: Float): Typography {
    val t = Typography()
    if (f == 1f) return t
    return Typography(
        displayLarge = t.displayLarge.scaled(f),
        displayMedium = t.displayMedium.scaled(f),
        displaySmall = t.displaySmall.scaled(f),
        headlineLarge = t.headlineLarge.scaled(f),
        headlineMedium = t.headlineMedium.scaled(f),
        headlineSmall = t.headlineSmall.scaled(f),
        titleLarge = t.titleLarge.scaled(f),
        titleMedium = t.titleMedium.scaled(f),
        titleSmall = t.titleSmall.scaled(f),
        bodyLarge = t.bodyLarge.scaled(f),
        bodyMedium = t.bodyMedium.scaled(f),
        bodySmall = t.bodySmall.scaled(f),
        labelLarge = t.labelLarge.scaled(f),
        labelMedium = t.labelMedium.scaled(f),
        labelSmall = t.labelSmall.scaled(f)
    )
}

/**
 * mode: "system" | "light" | "dark" | "amoled".
 * dynamic: цвета из обоев на Android 12 и новее.
 */
@Composable
fun LocalBypassTheme(
    mode: String,
    paletteId: String,
    dynamic: Boolean,
    cornerStyle: Int,
    textScale: Float,
    reduceMotion: Boolean,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val dark = when (mode) {
        "dark", "amoled" -> true
        "light" -> false
        "schedule" -> java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY).let { it >= 21 || it < 7 }
        else -> isSystemInDarkTheme()
    }
    val amoled = mode == "amoled" && dark
    // Lite (Android 5–8): светлая схема в стиле Material Design 1
    val lite = BuildConfig.LITE && !dark
    val liteBar = Color(0xFF00ACC1)
    val liteBarContainer = Color(0xFFB2EBF2)
    val liteAccent = Color(0xFFFF7043)
    val liteTeal = Color(0xFF26A69A)
    val liteBg = Color(0xFFF2F4F5)
    val liteCard = Color(0xFFFFFFFF)
    val liteText = Color(0xFF212121)
    val p = Palettes.byId(paletteId)
    // Контейнеры в тёмной теме: полупрозрачный цвет «просвечивал» фигурами и дождём насквозь,
    // поэтому смешиваем его с фоном и получаем непрозрачный оттенок.
    val darkSurface = if (amoled) Color(0xFF0C0C0C) else Color(0xFF1E1530)
    val darkContainer = p.darkPrimary.copy(alpha = 0.26f).compositeOver(darkSurface)

    val scheme = when {
        dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme(
            primary = p.darkPrimary,
            onPrimary = Color(0xFF2A0A4A),
            primaryContainer = darkContainer,
            onPrimaryContainer = Color(0xFFF2E9FF),
            secondary = p.secondary,
            onSecondary = Color(0xFF2A0A10),
            tertiary = p.tertiary,
            onTertiary = Color(0xFF2A0A10),
            background = if (amoled) Color.Black else Color(0xFF120C1C),
            onBackground = Color(0xFFEDE6FF),
            surface = if (amoled) Color(0xFF0C0C0C) else Color(0xFF1E1530),
            onSurface = Color(0xFFEDE6FF),
            surfaceVariant = if (amoled) Color(0xFF181818) else Color(0xFF2C2146),
            onSurfaceVariant = Color(0xFFB9AFD6),
            // Контуры в тон палитре: серый Material-овский outline выбивается из фиолетовой темы.
            outline = p.darkPrimary.copy(alpha = 0.72f),
            outlineVariant = p.darkPrimary.copy(alpha = 0.32f),
            secondaryContainer = darkContainer,
            onSecondaryContainer = Color(0xFFF2E9FF),
            surfaceContainerLowest = if (amoled) Color.Black else Color(0xFF120C1C),
            surfaceContainerLow = if (amoled) Color(0xFF0C0C0C) else Color(0xFF1A1228),
            surfaceContainer = if (amoled) Color(0xFF0C0C0C) else Color(0xFF1E1530),
            surfaceContainerHigh = if (amoled) Color(0xFF181818) else Color(0xFF2C2146),
            surfaceContainerHighest = if (amoled) Color(0xFF202020) else Color(0xFF382B57),
            error = Color(0xFFFF8A80),
            errorContainer = Color(0xFF4A1F1C),
            onErrorContainer = Color(0xFFFFDAD6)
        )
        else -> lightColorScheme(
            primary = if (lite) liteBar else p.primary,
            onPrimary = Color.White,
            primaryContainer = if (lite) liteBarContainer else p.primaryContainer,
            onPrimaryContainer = p.onSurface,
            secondary = if (lite) liteTeal else p.secondary,
            onSecondary = Color.White,
            tertiary = if (lite) liteAccent else p.tertiary,
            onTertiary = Color.White,
            background = if (lite) liteBg else p.background,
            onBackground = if (lite) liteText else p.onSurface,
            surface = if (lite) liteCard else p.surface,
            onSurface = if (lite) liteText else p.onSurface,
            surfaceVariant = p.surfaceVariant,
            onSurfaceVariant = p.onSurface.copy(alpha = 0.72f),
            // Контуры в тон палитре (по умолчанию M3 подставляет серый #79747E).
            outline = if (lite) liteBar.copy(alpha = 0.7f) else p.primary.copy(alpha = 0.62f),
            outlineVariant = if (lite) liteBar.copy(alpha = 0.3f) else p.primary.copy(alpha = 0.26f),
            secondaryContainer = p.primaryContainer,
            onSecondaryContainer = p.onSurface,
            surfaceContainerLowest = if (lite) liteCard else p.surface,
            surfaceContainerLow = if (lite) liteCard else p.surface,
            surfaceContainer = if (lite) liteCard else p.surface,
            surfaceContainerHigh = p.surfaceVariant,
            surfaceContainerHighest = p.surfaceVariant,
            error = Color(0xFFB3261E),
            errorContainer = Color(0xFFF9DEDC),
            onErrorContainer = Color(0xFF410E0B)
        )
    }

    CompositionLocalProvider(
        LocalCorner provides (if (BuildConfig.LITE) 0.dp else cornerDp(cornerStyle)),
        LocalReduceMotion provides reduceMotion
    ) {
        // При смене языка всё дерево интерфейса пересоздаётся: строки (в том числе trNow) обновляются везде сразу
        val langMode by AppState.language.collectAsState()
        key(langMode) {
        MaterialTheme(colorScheme = scheme, typography = scaledTypography(textScale * tvTextBoost())) {
            // Задаём цвет текста через LocalContentColor, а не через LocalTextStyle: иначе
            // жёсткий цвет в стиле перебивал цвета кнопок и чипов (белый текст на светлой кнопке).
            CompositionLocalProvider(
                LocalContentColor provides scheme.onBackground
            ) { AdaptiveRoot { content() } }
        }
        }
    }
}
