package com.localbypass.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState
import com.localbypass.app.state.trNow
import com.localbypass.app.util.Announce
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Объявление сверху всех экранов: карточка в стиле M3, мягко выезжает при загрузке.
 * Пока текст грузится — скелетон. Скрытое объявление не показывается, пока текст не изменится.
 */
@Composable
fun AnnounceBar() {
    val text by AppState.announcement.collectAsState()
    val dismissed by AppState.announcementDismissed.collectAsState()
    val loading by AppState.announcementLoading.collectAsState()
    val haptic = LocalHapticFeedback.current
    var expanded by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            val fetched = withContext(Dispatchers.IO) { Announce.fetch() }
            AppState.announcement.value = fetched
            AppState.announcementLoading.value = false
            delay(10 * 60 * 1000L)
        }
    }

    val current = text
    val show = current != null && current != dismissed && !closing
    LaunchedEffect(current) {
        if (current != null) expanded = false
    }

    AnimatedVisibility(
        visible = loading && current == null,
        enter = fadeIn(tween(200)) + slideInVertically(
            animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)
        ) { -it },
        exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it }
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                SkeletonLine(width = 220.dp, height = 14.dp)
                Spacer(Modifier.size(8.dp))
                SkeletonLine(width = 260.dp, height = 12.dp)
            }
        }
    }

    AnimatedVisibility(
        visible = show,
        enter = fadeIn(tween(220)) + slideInVertically(
            animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)
        ) { -it },
        exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { -it }
    ) {
        val interaction = rememberPressSource()
        val color = MaterialTheme.colorScheme
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .pressScale(interaction, pressedScale = 0.98f)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                ) {
                    if (AppState.haptics.value) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    expanded = !expanded
                    AppState.announceTapped()
                },
            shape = RoundedCornerShape(16.dp),
            color = color.surfaceVariant,
            tonalElevation = 1.dp,
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier.size(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.Info else Icons.Rounded.Campaign,
                        contentDescription = null,
                        tint = color.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f).padding(top = 2.dp)) {
                    Text(
                        text = trNow("Объявление", "Announcement"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = color.primary
                    )
                    Text(
                        text = current.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = color.onSurfaceVariant,
                        maxLines = if (expanded) Int.MAX_VALUE else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = {
                        if (AppState.haptics.value) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        closing = true
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = trNow("Скрыть объявление", "Dismiss announcement"),
                        tint = color.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }

    LaunchedEffect(closing) {
        if (closing) {
            val toDismiss = text
            delay(220)
            if (toDismiss != null) AppState.dismissAnnouncement(toDismiss)
            closing = false
        }
    }
}
