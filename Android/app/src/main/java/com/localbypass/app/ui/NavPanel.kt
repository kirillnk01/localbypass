package com.localbypass.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.localbypass.app.BuildConfig
import com.localbypass.app.ui.lite.liteShapeOr
import com.localbypass.app.ui.theme.LocalReduceMotion

/** Пункт плавающей панели навигации. */
data class NavPanelItem(
    val key: String,
    val label: String,
    val icon: ImageVector,
)

/**
 * Плавающая панель навигации как в настольной версии: таблетка с иконками.
 * На планшете — вертикально слева, на телефоне — горизонтально внизу.
 * Панель не занимает место в раскладке: она лежит поверх фона.
 */
@Composable
fun NavPanel(
    items: List<NavPanelItem>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    vertical: Boolean,
    modifier: Modifier = Modifier,
    showLabels: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = liteShapeOr(RoundedCornerShape(28.dp))
    Surface(
        modifier = modifier,
        shape = shape,
        color = if (BuildConfig.LITE) scheme.surface else scheme.surfaceContainer,
        contentColor = scheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = if (BuildConfig.LITE) 2.dp else 14.dp,
        border = if (BuildConfig.LITE) null else BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        if (vertical) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                items.forEach { item ->
                    NavPanelButton(
                        item = item,
                        selected = item.key == selectedKey,
                        showLabel = showLabels,
                        onClick = { onSelect(item.key) },
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { item ->
                    NavPanelButton(
                        item = item,
                        selected = item.key == selectedKey,
                        showLabel = showLabels,
                        onClick = { onSelect(item.key) },
                    )
                }
            }
        }
    }
}

@Composable
private fun NavPanelButton(
    item: NavPanelItem,
    selected: Boolean,
    showLabel: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val reduce = LocalReduceMotion.current
    val interaction = rememberPressSource()
    val background by animateColorAsState(
        targetValue = if (selected) scheme.primaryContainer else Color.Transparent,
        animationSpec = tween(if (reduce) 0 else 220),
        label = "navItemBackground",
    )
    val tint by animateColorAsState(
        targetValue = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        animationSpec = tween(if (reduce) 0 else 220),
        label = "navItemTint",
    )
    // Крупнее, чем было: на планшете панель должна читаться с расстояния, как на ПК.
    val itemHeight = if (showLabel) 72.dp else 62.dp
    val itemWidth = if (showLabel) 84.dp else 62.dp
    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier = Modifier
            .width(itemWidth)
            .height(itemHeight)
            .pressScale(interaction)
            .clip(shape)
            .background(background)
            .selectable(
                selected = selected,
                role = Role.Tab,
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (showLabel) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(28.dp),
                )
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Icon(
                imageVector = item.icon,
                contentDescription = item.label,
                tint = tint,
                modifier = Modifier.size(30.dp),
            )
        }
    }
}
