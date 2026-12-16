package com.example.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure Jetpack Compose GPU-accelerated Kulhad Chai Splash Screen.
 * Zero extra libraries, zero image/Lottie bloat, crisp 60fps Canvas steam & shimmer motion.
 * Interactive: tapping anywhere dismisses early smoothly; otherwise auto-completes at ~1.35s.
 */
@Composable
fun ChahSamosaAnimatedSplash(
    visible: Boolean,
    onFinished: () -> Unit,
) {
    val emblemScale = remember { Animatable(0.45f) }
    val emblemAlpha = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffsetY = remember { Animatable(28f) }
    val taglineAlpha = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        launch {
            emblemAlpha.animateTo(1f, tween(280))
        }
        launch {
            emblemScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
        delay(220L)
        launch {
            titleAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
        launch {
            titleOffsetY.animateTo(0f, tween(380, easing = FastOutSlowInEasing))
        }
        delay(200L)
        launch {
            taglineAlpha.animateTo(1f, tween(320))
        }
        delay(950L)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(260)) + scaleOut(targetScale = 1.06f, animationSpec = tween(260)),
    ) {
        val infinite = rememberInfiniteTransition(label = "chah_splash_motion")
        val steamPhase by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "steam_phase",
        )
        val haloRotation by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "halo_rotation",
        )
        val glowPulse by infinite.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "glow_pulse",
        )
        val dotWave by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 950, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "dot_wave",
        )

        val interactionSource = remember { MutableInteractionSource() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF281007),
                            Color(0xFF5D230E),
                            Color(0xFF2E1207),
                        ),
                    ),
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onFinished,
                )
                .testTag("chah_animated_splash"),
            contentAlignment = Alignment.Center,
        ) {
            // Warm floating spice & amber bokeh ambient layer
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width * 0.5f, size.height * 0.44f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x55FF9E44),
                            Color(0x18D84315),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = size.minDimension * 0.48f * glowPulse,
                    ),
                    radius = size.minDimension * 0.48f * glowPulse,
                    center = center,
                )

                // Soft drifting golden particles
                val particles = listOf(
                    Triple(0.18f, 0.24f, 5.5f),
                    Triple(0.82f, 0.28f, 4.5f),
                    Triple(0.24f, 0.72f, 6.0f),
                    Triple(0.76f, 0.68f, 5.0f),
                    Triple(0.65f, 0.20f, 3.8f),
                )
                particles.forEachIndexed { idx, (px, py, r) ->
                    val driftY = sin(steamPhase + idx * 1.3f) * 14f
                    val alpha = 0.16f + 0.12f * ((sin(steamPhase + idx) + 1f) * 0.5f)
                    drawCircle(
                        color = Color(0xFFFFD180).copy(alpha = alpha),
                        radius = r.dp.toPx(),
                        center = Offset(size.width * px, size.height * py + driftY),
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 28.dp),
            ) {
                // Spring-bounced Kulhad Cup + Rising Steam Medallion
                Box(
                    modifier = Modifier
                        .size(144.dp)
                        .graphicsLayer {
                            scaleX = emblemScale.value
                            scaleY = emblemScale.value
                            alpha = emblemAlpha.value
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val outerR = size.minDimension * 0.46f

                        // Google Material 3 Expressive rotating wavy scalloped outer halo
                        rotate(degrees = haloRotation, pivot = Offset(cx, cy)) {
                            val lobes = 12
                            val waveAmp = 3.2.dp.toPx()
                            val steps = 144
                            val scallopedPath = Path()
                            for (s in 0..steps) {
                                val t = (s.toFloat() / steps) * (2f * PI.toFloat())
                                val r = outerR + waveAmp * sin(lobes * t)
                                val px = cx + r * cos(t)
                                val py = cy + r * sin(t)
                                if (s == 0) scallopedPath.moveTo(px, py) else scallopedPath.lineTo(px, py)
                            }
                            scallopedPath.close()
                            drawPath(
                                path = scallopedPath,
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        Color(0xFFFFCC80),
                                        Color(0xFFFF8A65),
                                        Color(0x66FFE0B2),
                                        Color(0xFFFFD54F),
                                        Color(0xFFFFCC80),
                                    ),
                                    center = Offset(cx, cy),
                                ),
                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                            )
                        }

                        // Inner medallion fill
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF7B2F14), Color(0xFF3E160A)),
                                center = Offset(cx, cy),
                                radius = outerR * 0.88f,
                            ),
                            radius = outerR * 0.88f,
                            center = Offset(cx, cy),
                        )

                        // 3 Rising animated masala chai steam wisps
                        val steamOffsets = listOf(-14.dp.toPx(), 0f, 14.dp.toPx())
                        steamOffsets.forEachIndexed { i, dx ->
                            val phase = steamPhase + i * 1.15f
                            val steamPath = Path().apply {
                                val startY = cy - 12.dp.toPx()
                                moveTo(cx + dx, startY)
                                val midX1 = cx + dx + sin(phase) * 6.dp.toPx()
                                val midX2 = cx + dx - sin(phase) * 6.dp.toPx()
                                cubicTo(
                                    midX1,
                                    startY - 11.dp.toPx(),
                                    midX2,
                                    startY - 22.dp.toPx(),
                                    cx + dx + sin(phase + 0.8f) * 4.dp.toPx(),
                                    startY - 31.dp.toPx(),
                                )
                            }
                            drawPath(
                                path = steamPath,
                                color = Color(0xFFFFE0B2).copy(alpha = 0.55f + 0.30f * ((sin(phase) + 1f) * 0.5f)),
                                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
                            )
                        }

                        // Hand-crafted Terracotta Kulhad Cup trapezoid
                        val topW = 48.dp.toPx()
                        val botW = 30.dp.toPx()
                        val cupTop = cy - 4.dp.toPx()
                        val cupBot = cy + 32.dp.toPx()
                        val cupPath = Path().apply {
                            moveTo(cx - topW / 2f, cupTop)
                            lineTo(cx + topW / 2f, cupTop)
                            lineTo(cx + botW / 2f, cupBot)
                            lineTo(cx - botW / 2f, cupBot)
                            close()
                        }
                        drawPath(
                            path = cupPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFFE07A3F), Color(0xFFB3471B)),
                                startY = cupTop,
                                endY = cupBot,
                            ),
                        )
                        // Kulhad rim pill + warm highlights
                        drawRoundRect(
                            color = Color(0xFFFFB74D),
                            topLeft = Offset(cx - topW / 2f - 3.dp.toPx(), cupTop - 4.dp.toPx()),
                            size = Size(topW + 6.dp.toPx(), 7.dp.toPx()),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        )
                        // Decorative terracotta ridge band
                        drawLine(
                            color = Color(0x55FFF3E0),
                            start = Offset(cx - topW * 0.42f, cupTop + 10.dp.toPx()),
                            end = Offset(cx + topW * 0.42f, cupTop + 10.dp.toPx()),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Staggered Title Reveal
                Text(
                    text = "ChahSamosa",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp,
                    ),
                    color = Color(0xFFFFF8F0),
                    modifier = Modifier.graphicsLayer {
                        alpha = titleAlpha.value
                        translationY = titleOffsetY.value
                    },
                )

                Spacer(Modifier.height(6.dp))

                // Pill Tagline
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFFFFCC80).copy(alpha = 0.14f),
                    modifier = Modifier.alpha(taglineAlpha.value),
                ) {
                    Text(
                        text = "Crave It • Spot It • Grab It",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFFFD599),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }

                Spacer(Modifier.height(26.dp))

                // 3-Dot Cardamom-Saffron Wave Loader
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.alpha(taglineAlpha.value),
                ) {
                    val dotColors = listOf(Color(0xFFFFB74D), Color(0xFFFF8A65), Color(0xFF81C784))
                    dotColors.forEachIndexed { idx, color ->
                        val bounce = ((sin(dotWave - idx * 0.9f) + 1f) * 0.5f)
                        Box(
                            modifier = Modifier
                                .size((7 + bounce * 3.5f).dp)
                                .graphicsLayer { translationY = -bounce * 6f }
                                .clip(CircleShape)
                                .background(color.copy(alpha = 0.55f + 0.45f * bounce)),
                        )
                    }
                }
            }

            // Subtle tap hint at bottom
            Text(
                text = "Delhi NCR Hyperlocal Tapris",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFFFE0B2).copy(alpha = 0.55f * taglineAlpha.value),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
            )
        }
    }
}

/**
 * Lightweight GPU-accelerated breathing live indicator dot (used on OPEN tapris & active order tokens).
 */
@Composable
fun LivePulseDot(
    color: Color = Color(0xFF2E7D32),
    size: Dp = 8.dp,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "live_pulse_dot")
    val pulseScale by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse_scale",
    )
    val pulseAlpha by infinite.animateFloat(
        initialValue = 0.65f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse_alpha",
    )

    Box(
        modifier = modifier.size(size * 2),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = pulseScale
                    scaleY = pulseScale
                    alpha = pulseAlpha
                }
                .clip(CircleShape)
                .background(color),
        )
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(color),
        )
    }
}
