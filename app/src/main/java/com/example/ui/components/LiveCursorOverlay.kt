package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.SwipeVertical
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.engine.CursorMode
import com.example.engine.CursorVisualState
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.IonIndigo
import kotlin.math.roundToInt

/**
 * Animated Skydive-style visual cursor overlay representing Novara's current target,
 * action animation, ripple click, typing indicator, and coordinates.
 */
@Composable
fun LiveCursorOverlay(
    cursor: CursorVisualState,
    modifier: Modifier = Modifier
) {
    val animatedX by animateFloatAsState(
        targetValue = cursor.x.coerceIn(0.05f, 0.95f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow),
        label = "cursor_x"
    )
    val animatedY by animateFloatAsState(
        targetValue = cursor.y.coerceIn(0.06f, 0.94f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow),
        label = "cursor_y"
    )

    val inf = rememberInfiniteTransition(label = "cursor_fx")
    val ripple by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "cursor_ripple"
    )

    val cursorColor = when (cursor.mode) {
        CursorMode.TAPPING, CursorMode.LONG_PRESSING -> EmeraldSignal
        CursorMode.TYPING -> ElectricCyan
        CursorMode.THINKING, CursorMode.WAITING -> IonIndigo
        CursorMode.SCROLLING -> AmberPulse
        CursorMode.ERROR -> CrimsonAlert
        CursorMode.PAUSED -> AmberPulse
        else -> ElectricCyan
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()
        val cx = animatedX * wPx
        val cy = animatedY * hPx

        Canvas(modifier = Modifier.fillMaxSize()) {
            // Target highlight bounding box when focused on a UI target
            if (cursor.targetLabel.isNotBlank() && cursor.mode != CursorMode.IDLE) {
                val boxW = (cursor.highlightWidth.coerceIn(0.18f, 0.88f)) * size.width
                val boxH = (cursor.highlightHeight.coerceIn(0.05f, 0.22f)) * size.height
                val topLeft = Offset((cx - boxW / 2f).coerceIn(8f, size.width - boxW - 8f), (cy - boxH / 2f).coerceIn(8f, size.height - boxH - 8f))
                drawRoundRect(
                    color = cursorColor.copy(alpha = 0.12f),
                    topLeft = topLeft,
                    size = Size(boxW, boxH),
                    cornerRadius = CornerRadius(18f, 18f)
                )
                drawRoundRect(
                    color = cursorColor.copy(alpha = 0.72f),
                    topLeft = topLeft,
                    size = Size(boxW, boxH),
                    cornerRadius = CornerRadius(18f, 18f),
                    style = Stroke(width = 3f)
                )
            }

            // Ripple pulse for active states
            if (cursor.mode != CursorMode.IDLE && cursor.mode != CursorMode.PAUSED) {
                drawCircle(
                    color = cursorColor.copy(alpha = (1f - ripple) * 0.55f),
                    radius = 16f + ripple * 48f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 4f)
                )
            }

            // Precision pointer triangle arrow
            val tip = Offset(cx, cy)
            val pointerPath = Path().apply {
                moveTo(tip.x, tip.y)
                lineTo(tip.x + 26f, tip.y + 18f)
                lineTo(tip.x + 13f, tip.y + 21f)
                lineTo(tip.x + 9f, tip.y + 34f)
                close()
            }
            drawPath(pointerPath, color = cursorColor)
            drawPath(pointerPath, color = Color(0xFF060B14), style = Stroke(width = 2.5f))

            // Precision center dot
            drawCircle(color = Color.White, radius = 4.5f, center = tip)
        }

        // Dynamic telemetry badge anchored next to cursor
        val badgeOffsetX = if (animatedX > 0.62f) (cx - 190f).roundToInt().coerceAtLeast(8) else (cx + 28f).roundToInt()
        val badgeOffsetY = (cy + 34f).roundToInt().coerceIn(8, (hPx - 76f).roundToInt().coerceAtLeast(8))

        val statusLabel = when (cursor.mode) {
            CursorMode.TYPING -> if (cursor.typingText.isNotBlank()) "Typing: ${cursor.typingText.take(16)}" else "Typing..."
            CursorMode.TAPPING -> "Tap · ${cursor.targetLabel.take(16)}"
            CursorMode.LONG_PRESSING -> "Hold · ${cursor.targetLabel.take(14)}"
            CursorMode.SCROLLING -> "Scrolling"
            CursorMode.THINKING -> "Thinking..."
            CursorMode.DRAWING -> "Drawing"
            CursorMode.WAITING -> "Observing"
            CursorMode.PAUSED -> "Paused"
            CursorMode.ERROR -> "Blocked"
            else -> "${(animatedX * 100).toInt()},${(animatedY * 100).toInt()}"
        }

        Row(
            modifier = Modifier
                .offset { IntOffset(badgeOffsetX, badgeOffsetY) }
                .background(Color(0xE60B111E), RoundedCornerShape(8.dp))
                .border(1.dp, cursorColor.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val icon = when (cursor.mode) {
                CursorMode.TYPING -> Icons.Rounded.Keyboard
                CursorMode.SCROLLING -> Icons.Rounded.SwipeVertical
                else -> Icons.Rounded.TouchApp
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = cursorColor,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
