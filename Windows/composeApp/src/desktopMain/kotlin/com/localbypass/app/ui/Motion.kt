package com.localbypass.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState
import com.localbypass.app.ui.theme.LocalReduceMotion

@Composable
fun systemAnimationsOff(): Boolean = false

@Composable
fun effectiveReduceMotion(): Boolean {
    val reduce = LocalReduceMotion.current
    val debug by AppState.debugNoMotion.collectAsState()
    val performance by AppState.performanceMode.collectAsState()
    return reduce || debug || performance || systemAnimationsOff()
}

fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f,
    disabled: Boolean = false,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val reduce = effectiveReduceMotion()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduce && !disabled) pressedScale else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "pressScale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun rememberPressSource(): MutableInteractionSource = remember { MutableInteractionSource() }

@Composable
fun shimmerBrush(): Brush {
    val reduce = effectiveReduceMotion()
    val transition = rememberInfiniteTransition(label = "shimmer")
    val x by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(animation = tween(1500, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Restart),
        label = "shimmerX"
    )
    val base = MaterialTheme.colorScheme.surfaceVariant
    val highlight = MaterialTheme.colorScheme.surface
    val pos = if (reduce) 0.5f else x
    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = androidx.compose.ui.geometry.Offset(pos * 900f, 0f),
        end = androidx.compose.ui.geometry.Offset(pos * 900f + 260f, 220f)
    )
}

@Composable
fun SlotText(
    text: String,
    style: TextStyle = MaterialTheme.typography.titleLarge,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    modifier: Modifier = Modifier,
) {
    val reduce = effectiveReduceMotion()
    val digitStyle = style.copy(fontFeatureSettings = "tnum")
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        text.forEachIndexed { index, ch ->
            key(index) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        if (reduce) {
                            fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                        } else {
                            (slideInVertically(
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                                initialOffsetY = { it }
                            ) + fadeIn(tween(180))) togetherWith (slideOutVertically(
                                animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium),
                                targetOffsetY = { -it }
                            ) + fadeOut(tween(140)))
                        }
                    },
                    label = "slot$index"
                ) { value ->
                    Text(text = value.toString(), style = digitStyle, color = color, fontWeight = fontWeight, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
fun AnimatedLogo(size: Dp = 132.dp, tint: Color = MaterialTheme.colorScheme.primary) {
    val reduce = effectiveReduceMotion()
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    val animate = !reduce && windowFocused
    val wave: State<Float>? = if (animate) {
        val transition = rememberInfiniteTransition(label = "logo")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(animation = tween(1800, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse),
            label = "logoWave"
        )
    } else {
        null
    }
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                val w = wave?.value ?: 0f
                val s = if (animate) 0.96f + w * 0.06f else 1f
                scaleX = s
                scaleY = s
                rotationZ = if (animate) -4f + w * 8f else 0f
            }
            .background(brush = Brush.radialGradient(listOf(tint, tint.copy(alpha = 0.62f))), shape = ExpressiveShapes.byId("flower")),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(size * 0.44f), tint = Color.White)
    }
}

@Composable
fun SkeletonLine(width: Dp, height: Dp = 14.dp) {
    Box(Modifier.size(width = width, height = height).background(shimmerBrush(), RoundedCornerShape(height / 2)))
}
