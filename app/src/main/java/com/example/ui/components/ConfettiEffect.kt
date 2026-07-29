package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.random.Random

data class ConfettiParticle(
    val x: Float,
    val initialY: Float,
    val speedY: Float,
    val size: Float,
    val color: Color
)

@Composable
fun ConfettiEffect(
    isVisible: Boolean,
    onFinished: () -> Unit
) {
    if (!isVisible) return

    val progress = remember { Animatable(0f) }

    val particles = remember {
        val colors = listOf(
            Color(0xFFFFB300), Color(0xFF00897B), Color(0xFF3F51B5),
            Color(0xFF7B1FA2), Color(0xFFFF3D00), Color(0xFF66BB6A)
        )
        List(40) {
            ConfettiParticle(
                x = Random.nextFloat(),
                initialY = -0.1f - Random.nextFloat() * 0.2f,
                speedY = 1.0f + Random.nextFloat() * 0.5f,
                size = 12f + Random.nextFloat() * 16f,
                color = colors[Random.nextInt(colors.size)]
            )
        }
    }

    LaunchedEffect(isVisible) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1800, easing = LinearEasing)
        )
        onFinished()
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val canvasWidth = size.width
        val canvasHeight = size.height

        particles.forEach { particle ->
            val currentY = (particle.initialY + particle.speedY * progress.value) * canvasHeight
            val currentX = (particle.x + Math.sin(progress.value * 8.0 + particle.x * 10).toFloat() * 0.05f) * canvasWidth

            if (currentY in 0f..canvasHeight) {
                drawCircle(
                    color = particle.color,
                    radius = particle.size,
                    center = Offset(currentX, currentY),
                    alpha = 1.0f - progress.value
                )
            }
        }
    }
}
