package com.nova.assistant.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.nova.assistant.core.FaceState
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

private data class Look(
    val open: Float, val width: Float = 1f, val tilt: Float = 0f, val pupil: Float = 1f,
    val happy: Boolean = false, val tint: Color? = null,
)

private fun lookOf(s: FaceState) = when (s) {
    FaceState.IDLE -> Look(1f)
    FaceState.SLEEP -> Look(0.07f)
    FaceState.WAKE -> Look(1.12f, 1.05f, pupil = 1.1f)
    FaceState.LISTENING -> Look(1.08f, 1.04f, pupil = 1.15f)
    FaceState.THINKING -> Look(0.8f, 1f, -6f, 0.85f)
    FaceState.SPEAKING -> Look(1f, 1.02f)
    FaceState.HAPPY -> Look(0.5f, happy = true)
    FaceState.SAD -> Look(0.78f, 0.95f, -14f, 0.9f, tint = Color(0xFF4A78D6))
    FaceState.SURPRISED -> Look(1.25f, 1.1f, pupil = 0.7f)
    FaceState.CONFUSED -> Look(0.9f, 1f, 9f)
    FaceState.WORKING -> Look(0.7f, 1.05f, 0f, 0.8f)
    FaceState.SUCCESS -> Look(0.5f, happy = true, tint = Color(0xFF3DDC97))
    FaceState.ERROR -> Look(0.85f, 1f, -10f, tint = Color(0xFFFF4D6D))
    FaceState.DISCONNECTED -> Look(0.35f, 0.9f, 0f, 0.6f, tint = Color(0xFF6B7A99))
}

/** The whole face is drawn with Compose Canvas (no bitmaps). All 14 states animate smoothly into each other. */
@Composable
fun NovaFace(state: FaceState, level: Float, eyeColor: Color, intensity: Float, modifier: Modifier = Modifier) {
    val look = lookOf(state)
    val open by animateFloatAsState(look.open, tween(380), label = "open")
    val wide by animateFloatAsState(look.width, tween(380), label = "wide")
    val tilt by animateFloatAsState(look.tilt, tween(380), label = "tilt")
    val pupil by animateFloatAsState(look.pupil, tween(380), label = "pupil")
    val color by animateColorAsState(look.tint ?: eyeColor, tween(400), label = "color")

    val blink = remember { Animatable(1f) }
    val lookX = remember { Animatable(0f) }
    val lookY = remember { Animatable(0f) }

    LaunchedEffect(intensity) {
        if (intensity <= 0f) return@LaunchedEffect
        while (true) {
            delay(Random.nextLong(2200, 5200))
            blink.animateTo(0.05f, tween(70))
            blink.animateTo(1f, tween(120))
        }
    }
    LaunchedEffect(state, intensity) {
        while (true) {
            val still = state == FaceState.SLEEP || state == FaceState.LISTENING || state == FaceState.SPEAKING || intensity <= 0f
            if (still) {
                lookX.animateTo(0f, tween(300)); lookY.animateTo(0f, tween(300)); delay(500)
            } else {
                val m = if (state == FaceState.THINKING || state == FaceState.WORKING) 1f else 0.6f
                lookX.animateTo(Random.nextFloat() * 2f * m - m, tween(500))
                lookY.animateTo(Random.nextFloat() * 1.2f * m - 0.6f * m, tween(500))
                delay(Random.nextLong(900, 2200))
            }
        }
    }
    val inf = rememberInfiniteTransition(label = "inf")
    val phase by inf.animateFloat(0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(900, easing = LinearEasing)), label = "phase")
    val breathe by inf.animateFloat(
        0.97f, 1.03f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breathe"
    )

    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cy = h * 0.40f
        val dx = w * 0.23f
        val ew = w * 0.26f * wide * (1f + (breathe - 1f) * intensity)
        val eh = (w * 0.34f * open * blink.value).coerceAtLeast(w * 0.012f)

        for (i in 0..1) {
            val ex = w / 2 + if (i == 0) -dx else dx
            rotate(if (i == 0) tilt else -tilt, Offset(ex, cy)) {
                if (look.happy) {
                    val aw = ew * 0.9f
                    drawArc(
                        color = color.copy(alpha = 0.25f), startAngle = 200f, sweepAngle = 140f, useCenter = false,
                        topLeft = Offset(ex - aw * 0.55f, cy - aw / 2), size = Size(aw * 1.1f, aw),
                        style = Stroke(w * 0.06f, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = color, startAngle = 200f, sweepAngle = 140f, useCenter = false,
                        topLeft = Offset(ex - aw / 2, cy - aw / 2), size = Size(aw, aw),
                        style = Stroke(w * 0.035f, cap = StrokeCap.Round),
                    )
                } else {
                    val tl = Offset(ex - ew / 2, cy - eh / 2)
                    drawRoundRect(
                        color = color.copy(alpha = 0.16f),
                        topLeft = Offset(tl.x - ew * 0.12f, tl.y - eh * 0.12f),
                        size = Size(ew * 1.24f, eh * 1.24f), cornerRadius = CornerRadius(ew * 0.5f),
                    )
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(color, color.copy(alpha = 0.65f)), startY = tl.y, endY = tl.y + eh),
                        topLeft = tl, size = Size(ew, eh), cornerRadius = CornerRadius(ew * 0.46f),
                    )
                    if (eh > w * 0.08f) {
                        val c = Offset(ex + lookX.value * ew * 0.18f, cy + lookY.value * eh * 0.15f)
                        drawCircle(Color(0xFF020612), ew * 0.2f * pupil, c)
                        drawCircle(Color.White.copy(alpha = 0.9f), ew * 0.05f, Offset(c.x - ew * 0.06f, c.y - ew * 0.06f))
                    }
                }
            }
        }

        if (state == FaceState.LISTENING || state == FaceState.SPEAKING) {
            val n = 21
            val gap = w * 0.028f
            val startX = w / 2 - gap * (n - 1) / 2
            val y = h * 0.78f
            for (k in 0 until n) {
                val wave = abs(sin(phase + k * 0.55f))
                val amp = if (state == FaceState.SPEAKING) (0.2f + 0.8f * wave) * (0.5f + level * 0.5f)
                else (0.08f + level) * wave
                val a = h * 0.05f * amp.coerceIn(0.03f, 1f)
                drawLine(
                    color.copy(alpha = 0.85f), Offset(startX + k * gap, y - a), Offset(startX + k * gap, y + a),
                    strokeWidth = w * 0.012f, cap = StrokeCap.Round,
                )
            }
        }
    }
}
