package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.IonIndigo

enum class CoreOrbMood {
    IDLE,
    THINKING,
    LISTENING,
    SPEAKING,
    ACTING,
    CAPTURING,
    PAUSED,
    ERROR
}

@Composable
fun NovaraCoreOrb(
    mood: CoreOrbMood,
    modifier: Modifier = Modifier,
    size: Dp = 176.dp
) {
    val transition = rememberInfiniteTransition(label = "novara_core")
    val spinDuration = when (mood) {
        CoreOrbMood.THINKING, CoreOrbMood.ACTING -> 2600
        CoreOrbMood.LISTENING, CoreOrbMood.SPEAKING -> 3600
        CoreOrbMood.PAUSED -> 14000
        else -> 8000
    }
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = spinDuration, easing = LinearEasing)
        ),
        label = "orb_rotation"
    )
    val counterRotation by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (spinDuration * 1.4f).toInt(), easing = LinearEasing)
        ),
        label = "orb_counter_rotation"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (mood == CoreOrbMood.LISTENING || mood == CoreOrbMood.SPEAKING) 750 else 1900,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )

    val (primaryColor, secondaryColor) = when (mood) {
        CoreOrbMood.IDLE -> ElectricCyan to IonIndigo
        CoreOrbMood.THINKING -> IonIndigo to ElectricCyan
        CoreOrbMood.LISTENING -> EmeraldSignal to ElectricCyan
        CoreOrbMood.SPEAKING -> ElectricCyan to EmeraldSignal
        CoreOrbMood.ACTING -> ElectricCyan to AmberPulse
        CoreOrbMood.CAPTURING -> CrimsonAlert to ElectricCyan
        CoreOrbMood.PAUSED -> AmberPulse to IonIndigo
        CoreOrbMood.ERROR -> CrimsonAlert to AmberPulse
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val minDim = minOf(this.size.width, this.size.height)
            val baseR = minDim / 2f

            // Ambient radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.28f * pulse.coerceAtMost(1.05f)),
                        secondaryColor.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseR
                ),
                radius = baseR,
                center = center
            )

            // Outer dashed telemetry ring
            rotate(degrees = rotation, pivot = center) {
                drawCircle(
                    color = primaryColor.copy(alpha = 0.35f),
                    radius = baseR * 0.84f,
                    center = center,
                    style = Stroke(
                        width = baseR * 0.025f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f)
                    )
                )
            }

            // Counter-rotating segmented arc ring
            rotate(degrees = counterRotation, pivot = center) {
                val arcR = baseR * 0.70f
                val arcSize = Size(arcR * 2f, arcR * 2f)
                val topLeft = Offset(center.x - arcR, center.y - arcR)
                val stroke = Stroke(width = baseR * 0.055f, cap = StrokeCap.Round)
                drawArc(
                    color = primaryColor,
                    startAngle = 15f,
                    sweepAngle = 92f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = stroke
                )
                drawArc(
                    color = secondaryColor.copy(alpha = 0.85f),
                    startAngle = 140f,
                    sweepAngle = 78f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = stroke
                )
                drawArc(
                    color = primaryColor.copy(alpha = 0.55f),
                    startAngle = 255f,
                    sweepAngle = 70f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = stroke
                )
            }

            // Inner breathing glass sphere
            val coreR = baseR * 0.44f * pulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.9f),
                        primaryColor.copy(alpha = 0.85f),
                        secondaryColor.copy(alpha = 0.45f),
                        Color(0xFF0A0F1C)
                    ),
                    center = Offset(center.x - coreR * 0.22f, center.y - coreR * 0.22f),
                    radius = coreR * 1.15f
                ),
                radius = coreR,
                center = center
            )

            // Precision diamond reticle in core
            rotate(degrees = if (mood == CoreOrbMood.ACTING) rotation * 0.5f else 0f, pivot = center) {
                val r = baseR * 0.16f
                drawLine(
                    color = Color(0xFF05111A).copy(alpha = 0.85f),
                    start = Offset(center.x - r, center.y),
                    end = Offset(center.x + r, center.y),
                    strokeWidth = baseR * 0.03f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFF05111A).copy(alpha = 0.85f),
                    start = Offset(center.x, center.y - r),
                    end = Offset(center.x, center.y + r),
                    strokeWidth = baseR * 0.03f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
