package com.metrolist.music.ui.player

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun Modifier.liquidGlass(
    shape: Shape,
    tint: Color = Color.White,
    pressed: Boolean = false,
    elevation: Dp = 8.dp,
): Modifier {
    val isLightTint = tint.red + tint.green + tint.blue > 1.5f
    val topAlpha = if (isLightTint) (if (pressed) 0.30f else 0.22f) else (if (pressed) 0.16f else 0.10f)
    val bottomAlpha = if (isLightTint) (if (pressed) 0.16f else 0.09f) else (if (pressed) 0.08f else 0.04f)
    val rimStrong = if (isLightTint) 0.70f else 0.35f
    val rimWeak = if (isLightTint) 0.12f else 0.06f
    val rimMid = if (isLightTint) 0.30f else 0.14f
    val shine = if (isLightTint) 0.20f else 0.10f

    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = 0.25f),
            spotColor = Color.Black.copy(alpha = 0.25f),
        ).clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(tint.copy(alpha = topAlpha), tint.copy(alpha = bottomAlpha)),
            ),
        ).border(
            width = 0.8.dp,
            brush =
                Brush.linearGradient(
                    colors =
                        listOf(
                            tint.copy(alpha = rimStrong),
                            tint.copy(alpha = rimWeak),
                            tint.copy(alpha = rimMid),
                        ),
                    start = Offset.Zero,
                    end = Offset.Infinite,
                ),
            shape = shape,
        ).drawWithContent {
            drawContent()
            drawRect(
                brush =
                    Brush.verticalGradient(
                        colors = listOf(tint.copy(alpha = shine), Color.Transparent),
                        endY = size.height * 0.5f,
                    ),
            )
        }
}

@Composable
fun GlassIconButton(
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    enabled: Boolean = true,
    tint: Color = Color.White,
    glassTint: Color = Color.White,
    onLongClick: (() -> Unit)? = null,
    contentDescription: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 600f),
        label = "glassButtonScale",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(size)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    alpha = if (enabled) 1f else 0.4f
                }.liquidGlass(shape = CircleShape, tint = glassTint, pressed = pressed)
                .combinedClickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                    onLongClick = onLongClick,
                ),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun GlassTransportButton(
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    iconSize: Dp = 34.dp,
    enabled: Boolean = true,
    tint: Color = Color.White,
    contentDescription: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 600f),
        label = "transportScale",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(size)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    alpha = if (enabled) (if (pressed) 0.7f else 1f) else 0.35f
                }.combinedClickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                ),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun GlassSlider(
    position: Long,
    duration: Long,
    enabled: Boolean,
    onSeekPreview: (Long) -> Unit,
    onSeekFinished: () -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = Color.White,
    trackColor: Color = activeColor.copy(alpha = 0.25f),
) {
    var dragging by remember { mutableStateOf(false) }
    val currentOnPreview by rememberUpdatedState(onSeekPreview)
    val currentOnFinished by rememberUpdatedState(onSeekFinished)
    val fraction =
        if (duration > 0L) (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
    val trackHeight by animateDpAsState(
        targetValue = if (dragging) 12.dp else 6.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 700f),
        label = "glassSliderHeight",
    )

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier =
            modifier
                .fillMaxWidth()
                .height(36.dp)
                .pointerInput(enabled, duration) {
                    if (!enabled || duration <= 0L) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        dragging = true
                        fun valueAt(x: Float): Long =
                            ((x / size.width.toFloat()).coerceIn(0f, 1f) * duration).toLong()
                        currentOnPreview(valueAt(down.position.x))
                        drag(down.id) { change ->
                            change.consume()
                            currentOnPreview(valueAt(change.position.x))
                        }
                        dragging = false
                        currentOnFinished()
                    }
                },
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(CircleShape)
                .background(trackColor),
        )
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .height(trackHeight)
                .clip(CircleShape)
                .background(activeColor),
        )
    }
}
