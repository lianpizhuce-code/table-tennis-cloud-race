package org.tabletennis.arena

import android.animation.ValueAnimator
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.sqrt
import kotlin.random.Random

internal class LoginCelebration(val names: List<String>, val startedAt: Long = SystemClock.elapsedRealtime())

private const val CelebrationMillis = 5_000L
private const val Rebound = 0.7f

@Composable
internal fun LoginCelebrationOverlay(celebration: LoginCelebration, onFinished: () -> Unit) {
    var showMessage by remember(celebration) { mutableStateOf(true) }
    var showParticles by remember(celebration) { mutableStateOf(ValueAnimator.areAnimatorsEnabled()) }
    LaunchedEffect(celebration) {
        delay((celebration.startedAt + CelebrationMillis - SystemClock.elapsedRealtime()).coerceAtLeast(0))
        showParticles = false
        if (!showMessage) onFinished()
    }
    val dismiss = {
        showMessage = false
        if (!showParticles) onFinished()
    }
    if (showParticles) BallParticles(celebration)
    if (showMessage) {
        val emphasis = MaterialTheme.colorScheme.primary
        val announcement = buildAnnotatedString {
            append("本周的【")
            withStyle(SpanStyle(color = emphasis, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)) { append("楚钦") }
            append("】是：")
            append("\n")
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(celebration.names.joinToString("、")) }
        }
        ArenaAlertDialog(
            onDismissRequest = dismiss,
            title = {},
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(announcement, style = MaterialTheme.typography.titleLarge.copy(lineHeight = 36.sp),
                        textAlign = TextAlign.Center)
                }
            },
            confirmButton = { TextButton(onClick = dismiss) { Text("知道了") } }
        )
    }
}

private data class BallParticle(
    val x: Float,
    val startHeight: Float,
    val velocityX: Float,
    val velocityY: Float,
    val diameter: Float,
    val angle: Float,
    val angularVelocity: Float
)

@Composable
private fun BallParticles(celebration: LoginCelebration) {
    val marking = MaterialTheme.colorScheme.primary
    val particles = remember(celebration) {
        val random = Random(celebration.startedAt)
        List(30) {
            BallParticle(
                x = random.nextFloat(),
                startHeight = 0.58f + random.nextFloat() * 0.42f,
                velocityX = (random.nextFloat() - 0.5f) * 0.76f,
                velocityY = -0.70f - random.nextFloat() * 0.49f,
                diameter = 30f + random.nextFloat() * 24f,
                angle = random.nextFloat() * 360f,
                angularVelocity = (random.nextFloat() - 0.5f) * 380f
            )
        }
    }
    var elapsed by remember(celebration) { mutableFloatStateOf(0f) }
    LaunchedEffect(celebration) {
        while (elapsed < CelebrationMillis / 1000f) {
            withFrameNanos { elapsed = (SystemClock.elapsedRealtime() - celebration.startedAt) / 1000f }
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val opacity = ((CelebrationMillis / 1000f - elapsed) / 0.35f).coerceIn(0f, 1f)
        if (opacity <= 0f || size.width <= 0f || size.height <= 0f) return@Canvas
        val gravity = 1.7f * size.height
        particles.forEach { particle ->
            val diameter = particle.diameter.dp.toPx().coerceAtLeast(1f)
            val radius = diameter / 2f
            val floor = (size.height - radius).coerceAtLeast(0f)
            val start = minOf(particle.startHeight * size.height, floor)
            val y = fallingHeight(start, floor, particle.velocityY * size.height, gravity, elapsed)
            val width = (size.width - diameter).coerceAtLeast(1f)
            val unbounded = particle.x * width + particle.velocityX * width * elapsed
            val wrapped = ((unbounded % (2 * width)) + 2 * width) % (2 * width)
            val x = radius + if (wrapped <= width) wrapped else 2 * width - wrapped
            val center = Offset(x, y)
            drawCircle(Color.White, radius = radius, center = center, alpha = opacity)
            drawCircle(marking, radius = radius * 0.94f, center = center, alpha = opacity * 0.28f, style = Stroke(radius * 0.10f))
            rotate(particle.angle + particle.angularVelocity * elapsed, pivot = center) {
                drawArc(
                    marking, startAngle = 30f, sweepAngle = 105f, useCenter = false,
                    topLeft = center - Offset(radius * 0.68f, radius * 0.68f), size = Size(radius * 1.36f, radius * 1.36f),
                    alpha = opacity * 0.54f, style = Stroke(radius * 0.085f)
                )
            }
        }
    }
}

private fun fallingHeight(start: Float, floor: Float, initialVelocity: Float, gravity: Float, time: Float): Float {
    val impact = (-initialVelocity + sqrt(initialVelocity * initialVelocity + 2 * gravity * (floor - start))) / gravity
    if (time < impact) return start + initialVelocity * time + gravity * time * time / 2f
    var remaining = time - impact
    var velocity = -(initialVelocity + gravity * impact) * Rebound
    while (velocity < -1f) {
        val flight = -2 * velocity / gravity
        if (remaining <= flight) return floor + velocity * remaining + gravity * remaining * remaining / 2f
        remaining -= flight
        velocity *= Rebound
    }
    return floor
}
