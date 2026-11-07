package com.localbypass.app.ui.lite

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import com.localbypass.app.BuildConfig
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Компоненты в стиле Material Design 1 для lite-сборки (Android 5–8).
 * Плоские белые карточки с тенью, цветная полоса заголовка, оранжевые кнопки с крупным текстом.
 */

/** Белая карточка: скругление 4 dp, тень 2 dp, отступы 16 dp. */
@Composable
fun LiteCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(0.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

/** Цветная полоса заголовка экрана: название и подзаголовок белым текстом. */
@Composable
fun LiteAppBar(title: String, subtitle: String? = null) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primary)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onPrimary
        )
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
            )
        }
    }
}

/** Кнопка Material 1: оранжевая заливка, текст заглавными буквами. */
@Composable
fun LiteButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = liteButtonShape(),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.tertiary,
            contentColor = Color.White
        )
    ) {
        Text(text.uppercase(), fontWeight = FontWeight.Medium)
    }
}

/** Форма кнопок: в lite — прямоугольные, в основной версии — как в Material 3. */
@Composable
fun liteButtonShape(): Shape = if (BuildConfig.LITE) RectangleShape else ButtonDefaults.shape

/** Форма чипов: в lite — прямоугольные, в основной версии — как раньше. */
fun liteShapeOr(default: Shape): Shape = if (BuildConfig.LITE) RectangleShape else default

@Composable
fun liteAssistChipShape(): Shape = liteShapeOr(AssistChipDefaults.shape)

@Composable
fun liteFilterChipShape(): Shape = liteShapeOr(FilterChipDefaults.shape)
