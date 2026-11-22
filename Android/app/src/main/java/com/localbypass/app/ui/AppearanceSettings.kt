package com.localbypass.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.font.FontWeight
import com.localbypass.app.state.AppState
import com.localbypass.app.state.trNow
import com.localbypass.app.ui.theme.Palettes

/** Все настройки внешнего вида: палитра, формы, скругления, текст, тема, фигуры и переключатели. Открывается из экрана кастомизации. */
@Composable
fun AppearanceSettings() {
    val palette by AppState.palette.collectAsState()
    val found by AppState.foundEaster.collectAsState()
    val dynamic by AppState.dynamicColor.collectAsState()
    val shape by AppState.powerShape.collectAsState()
    val corner by AppState.cornerStyle.collectAsState()
    val textScale by AppState.textScale.collectAsState()
    val theme by AppState.theme.collectAsState()
    val compactMode by AppState.compactMode.collectAsState()
    val bgShape by AppState.bgShape.collectAsState()
    val bgOpacity by AppState.bgOpacity.collectAsState()
    val reduceMotion by AppState.reduceMotion.collectAsState()
    val showLabels by AppState.showLabels.collectAsState()
    val showUptime by AppState.showUptime.collectAsState()
    val showTraffic by AppState.showTraffic.collectAsState()
    val bgAnimate by AppState.bgAnimate.collectAsState()
    val rememberTab by AppState.rememberTab.collectAsState()
    val haptics by AppState.haptics.collectAsState()
    Column {
                    Text(tr("Палитра", "Palette"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    ChoiceRow(Palettes.all.filter { it.id != "midnight" || "tap" in found }.map { it.id to it.name }, palette) { AppState.setPalette(it) }
                    ToggleRow(trNow("Цвета из обоев", "Colors from wallpaper"), trNow("Android 12 и новее. Палитра выше не используется", "Android 12 and newer. The palette above is not used"), dynamic) {
                        AppState.setDynamicColor(it)
                    }
                    Text(tr("Форма кнопки питания", "Power button shape"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    ChoiceRow(ExpressiveShapes.options, shape) { AppState.setPowerShape(it) }
                    Text(tr("Скругление", "Corner radius"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    ChoiceRow(listOf(0 to trNow("Мягкое", "Soft"), 1 to trNow("Выразительное", "Expressive"), 2 to trNow("Максимум", "Maximum")), corner) { AppState.setCornerStyle(it) }
                    Text(tr("Размер текста", "Text size"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    ChoiceRow(listOf(0.9f to trNow("Компактный", "Compact"), 1.0f to trNow("Обычный", "Normal"), 1.15f to trNow("Крупный", "Large")), textScale) { AppState.setTextScale(it) }
                    Text(tr("Тема", "Theme"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    ChoiceRow(
                        listOf("system" to trNow("Системная", "System"), "light" to trNow("Светлая", "Light"), "dark" to trNow("Тёмная", "Dark"), "amoled" to trNow("Чёрная", "Black"), "schedule" to trNow("По времени", "By time")),
                        theme
                    ) { AppState.setTheme(it) }
                    Text(tr("Компактный интерфейс", "Compact interface"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    ChoiceRow(listOf("auto" to trNow("Авто", "Auto"), "always" to trNow("Всегда", "Always"), "never" to trNow("Никогда", "Never")), compactMode) { AppState.setCompactMode(it) }
                    ToggleRow(trNow("Двигать фигуры на фоне", "Move shapes on background"), trNow("Медленное вращение фигур, выключено по умолчанию", "Slow rotation of shapes, off by default"), bgAnimate) { AppState.setBgAnimate(it) }
                    ToggleRow(trNow("Показывать таймер", "Show timer"), trNow("Время работы на экране Aether и Vanta", "Uptime on the Aether and Vanta screens"), showUptime) { AppState.setShowUptime(it) }
                    ToggleRow(trNow("Показывать трафик", "Show traffic"), trNow("Скорость ↓ и ↑ на экране Aether", "Speed ↓ and ↑ on the Aether screen"), showTraffic) { AppState.setShowTraffic(it) }
                    Text(tr("Фигуры на фоне", "Shapes on background"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    ChoiceRow(ExpressiveShapes.backgroundOptions, bgShape) { AppState.setBgShape(it) }
                    Text(tr("Яркость фигур", "Shape brightness"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    ChoiceRow(listOf(0 to trNow("Слабая", "Weak"), 1 to trNow("Средняя", "Medium"), 2 to trNow("Сильная", "Strong")), bgOpacity) { AppState.setBgOpacity(it) }
                    ToggleRow(trNow("Подписи вкладок", "Tab labels"), trNow("Текст под иконками в панели навигации телефона и планшета", "Text under the icons in the phone and tablet navigation panel"), showLabels) { AppState.setShowLabels(it) }
                    ToggleRow(trNow("Запоминать вкладку", "Remember tab"), trNow("Открывать приложение на той вкладке, где вы остановились", "Open the app on the tab where you left off"), rememberTab) { AppState.setRememberTab(it) }
                    ToggleRow(trNow("Меньше анимаций", "Fewer animations"), trNow("Отключает пульсацию и вращение кнопки", "Turns off the button pulse and rotation"), reduceMotion) { AppState.setReduceMotion(it) }
                    ToggleRow(trNow("Тактильный отклик", "Haptic feedback"), trNow("Вибрация при включении и выключении", "Vibration on turn on and off"), haptics) { AppState.setHaptics(it) }
    }
}
