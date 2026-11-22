package com.localbypass.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowScope
import com.localbypass.app.BuildConfig
import com.localbypass.app.core.Services
import com.localbypass.app.state.trNow
import java.awt.Cursor
import java.awt.Window

/**
 * Rounded desktop window surface.
 *
 * The window itself is undecorated and (when the platform supports it)
 * per-pixel transparent. Clipping the content here gives real rounded corners
 * and removes the white AWT frame. A hairline gradient border and a soft top
 * highlight make the edge look intentional instead of like a leftover border.
 *
 * On platforms without per-pixel translucency the AWT background is painted
 * with the theme background, so the square corners blend in instead of showing
 * a white strip.
 */
@Composable
fun BoxScope.WindowFrame(
    window: Window,
    transparent: Boolean,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    val focused = LocalWindowInfo.current.isWindowFocused
    val colors = MaterialTheme.colorScheme
    val background = colors.background

    // Keep the native window background in sync with the theme. Without this
    // the fallback (opaque) window paints a white AWT surface around the
    // rounded content on Windows.
    LaunchedEffect(transparent, background) {
        runCatching {
            val root = window as? javax.swing.RootPaneContainer
            if (transparent) {
                val clear = java.awt.Color(0, 0, 0, 0)
                window.background = clear
                root?.contentPane?.background = clear
                root?.rootPane?.isOpaque = false
            } else {
                val awt = java.awt.Color(
                    (background.red * 255f).toInt().coerceIn(0, 255),
                    (background.green * 255f).toInt().coerceIn(0, 255),
                    (background.blue * 255f).toInt().coerceIn(0, 255),
                )
                window.background = awt
                root?.contentPane?.background = awt
                root?.rootPane?.isOpaque = true
            }
        }
    }

    val edge = Brush.linearGradient(
        0f to colors.primary.copy(alpha = if (focused) 0.55f else 0.28f),
        0.45f to Color.White.copy(alpha = if (focused) 0.14f else 0.07f),
        1f to colors.tertiary.copy(alpha = if (focused) 0.38f else 0.18f),
    )

    Box(
        Modifier
            .fillMaxSize()
            .clip(shape)
    ) {
        content()

        // The actual frame: a 1 dp gradient hairline, clipped to the same
        // radius as the content so it never pokes out of the rounded corners.
        Box(
            Modifier
                .matchParentSize()
                .border(BorderStroke(1.dp, edge), shape)
        )
        // Faint inner highlight: gives the edge depth on dark wallpapers.
        Box(
            Modifier
                .matchParentSize()
                .padding(1.dp)
                .border(
                    BorderStroke(1.dp, Color.White.copy(alpha = if (focused) 0.05f else 0.02f)),
                    shape,
                )
        )
        // Light catch along the top edge.
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(0.72f)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (focused) 0.30f else 0.12f),
                            Color.Transparent,
                        )
                    )
                )
        )
    }
}

/**
 * Custom window title bar used when the native Windows frame is disabled.
 *
 * Only the title/status area is draggable; the minimize and close buttons sit
 * outside [WindowDraggableArea] so clicks never turn into a window drag.
 */
@Composable
fun WindowScope.LocalBypassTitleBar(
    onMinimize: () -> Unit,
    onClose: () -> Unit,
) {
    val aether by Services.byeDpi.state.collectAsState()
    val vanta by Services.tgWs.state.collectAsState()

    // Blend the custom title bar into the wallpaper instead of painting a
    // separate light "white strip" above the content. A soft dark gradient keeps
    // the white controls readable over both light and dark wallpapers.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.50f),
                    0.72f to Color.Black.copy(alpha = 0.22f),
                    1f to Color.Transparent,
                )
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WindowDraggableArea(Modifier.weight(1f).fillMaxHeight()) {
                Row(
                    modifier = Modifier.fillMaxWidth().fillMaxHeight().padding(start = 12.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource("icon.png"),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = "LocalBypass",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = BuildConfig.VERSION_NAME,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.62f),
                        maxLines = 1,
                    )
                    Spacer(Modifier.weight(1f))
                    TitleStatus(
                        name = "Aether",
                        running = aether.status == com.localbypass.app.core.Status.ON,
                        starting = aether.status == com.localbypass.app.core.Status.STARTING,
                        error = aether.status == com.localbypass.app.core.Status.ERROR,
                        port = aether.port,
                    )
                    Spacer(Modifier.width(12.dp))
                    TitleStatus(
                        name = "Vanta",
                        running = vanta.status == com.localbypass.app.core.Status.ON,
                        starting = vanta.status == com.localbypass.app.core.Status.STARTING,
                        error = vanta.status == com.localbypass.app.core.Status.ERROR,
                        port = vanta.port,
                    )
                }
            }

            WindowControlButton(
                icon = Icons.Rounded.Remove,
                description = trNow("Свернуть", "Minimize"),
                onClick = onMinimize,
            )
            WindowControlButton(
                icon = Icons.Rounded.Close,
                description = trNow("Закрыть в трей", "Close to tray"),
                onClick = onClose,
                danger = true,
            )
        }

        // Soft divider between the title bar and the content: it fades out at
        // both ends instead of ending in a hard line.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.14f),
                            Color.White.copy(alpha = 0.06f),
                            Color.Transparent,
                        )
                    )
                )
        )
    }
}

@Composable
private fun TitleStatus(
    name: String,
    running: Boolean,
    starting: Boolean,
    error: Boolean,
    port: Int?,
) {
    val color = when {
        error -> Color(0xFFEF5350)
        running -> Color(0xFF66BB6A)
        starting -> Color(0xFFFFCA28)
        else -> Color.White.copy(alpha = 0.45f)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.size(7.dp).background(color, CircleShape))
        Text(
            text = if (running && port != null) "$name:$port" else name,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun WindowControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    danger: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val hoverColor = if (danger) Color(0xFFE53935) else Color.White.copy(alpha = 0.16f)
    val iconColor = if (danger && hovered) Color.White else Color.White.copy(alpha = 0.88f)

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(46.dp)
            .background(if (hovered) hoverColor else Color.Transparent)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .pointerHoverIcon(PointerIcon(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = iconColor,
            modifier = Modifier.size(18.dp),
        )
    }
}

/**
 * Invisible resize zones for an undecorated window. AWT does not expose
 * native resize borders without a frame, so the eight screen edges resize the
 * window directly from Compose pointer gestures.
 */
@Composable
fun BoxScope.WindowResizeBorders(window: Window, minWidth: Dp = 900.dp, minHeight: Dp = 620.dp) {
    val density = LocalDensity.current
    val minW = with(density) { minWidth.roundToPx() }
    val minH = with(density) { minHeight.roundToPx() }
    val edge = 5.dp
    val corner = 12.dp

    ResizeHandle(Alignment.TopCenter, Modifier.fillMaxWidth().height(edge), Cursor.N_RESIZE_CURSOR, 0, -1, window, minW, minH)
    ResizeHandle(Alignment.BottomCenter, Modifier.fillMaxWidth().height(edge), Cursor.S_RESIZE_CURSOR, 0, 1, window, minW, minH)
    ResizeHandle(Alignment.CenterStart, Modifier.fillMaxHeight().width(edge), Cursor.W_RESIZE_CURSOR, -1, 0, window, minW, minH)
    ResizeHandle(Alignment.CenterEnd, Modifier.fillMaxHeight().width(edge), Cursor.E_RESIZE_CURSOR, 1, 0, window, minW, minH)

    ResizeHandle(Alignment.TopStart, Modifier.size(corner), Cursor.NW_RESIZE_CURSOR, -1, -1, window, minW, minH)
    ResizeHandle(Alignment.TopEnd, Modifier.size(corner), Cursor.NE_RESIZE_CURSOR, 1, -1, window, minW, minH)
    ResizeHandle(Alignment.BottomStart, Modifier.size(corner), Cursor.SW_RESIZE_CURSOR, -1, 1, window, minW, minH)
    ResizeHandle(Alignment.BottomEnd, Modifier.size(corner), Cursor.SE_RESIZE_CURSOR, 1, 1, window, minW, minH)
}

@Composable
private fun BoxScope.ResizeHandle(
    alignment: Alignment,
    modifier: Modifier,
    cursor: Int,
    xEdge: Int,
    yEdge: Int,
    window: Window,
    minWidth: Int,
    minHeight: Int,
) {
    Box(
        modifier = modifier
            .align(alignment)
            .pointerHoverIcon(PointerIcon(Cursor.getPredefinedCursor(cursor)))
            .pointerInput(window, xEdge, yEdge) {
                detectDragGestures { change, drag ->
                    change.consume()
                    resizeWindow(window, xEdge, yEdge, drag.x, drag.y, minWidth, minHeight)
                }
            }
    )
}

private fun resizeWindow(
    window: Window,
    xEdge: Int,
    yEdge: Int,
    dragX: Float,
    dragY: Float,
    minWidth: Int,
    minHeight: Int,
) {
    if (window is java.awt.Frame && (window.extendedState and java.awt.Frame.ICONIFIED) != 0) return
    val bounds = window.bounds
    val dx = dragX.toInt()
    val dy = dragY.toInt()

    var x = bounds.x
    var y = bounds.y
    var width = bounds.width
    var height = bounds.height

    if (xEdge < 0) {
        x += dx
        width -= dx
    } else if (xEdge > 0) {
        width += dx
    }
    if (yEdge < 0) {
        y += dy
        height -= dy
    } else if (yEdge > 0) {
        height += dy
    }

    if (width < minWidth) {
        if (xEdge < 0) x -= minWidth - width
        width = minWidth
    }
    if (height < minHeight) {
        if (yEdge < 0) y -= minHeight - height
        height = minHeight
    }

    if (x != bounds.x || y != bounds.y || width != bounds.width || height != bounds.height) {
        window.setBounds(x, y, width, height)
    }
}
