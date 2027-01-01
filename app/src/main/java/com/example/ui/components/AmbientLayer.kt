package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.ui.theme.BgThemePreset
import com.example.ui.theme.RoseBrand
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

private data class HeartSpec(val x: Float, val y: Float, val sizeDp: Float)
private data class SparkleSpec(val x: Float, val y: Float, val phaseOffset: Float)

private val HEART_SPECS = listOf(
    HeartSpec(0.12f, 0.18f, 11f),
    HeartSpec(0.86f, 0.22f, 9f),
    HeartSpec(0.24f, 0.72f, 10f),
    HeartSpec(0.78f, 0.64f, 12f),
    HeartSpec(0.52f, 0.42f, 8f),
)

private val SPARKLE_SPECS = listOf(
    SparkleSpec(0.18f, 0.34f, 0.0f),
    SparkleSpec(0.72f, 0.14f, 0.33f),
    SparkleSpec(0.90f, 0.48f, 0.62f),
    SparkleSpec(0.08f, 0.62f, 0.45f),
    SparkleSpec(0.62f, 0.80f, 0.18f),
    SparkleSpec(0.38f, 0.12f, 0.78f),
)

private const val PARTICLE_CYCLE_MS = 12_000f
private const val PARTICLE_FRAME_MS = 100L // ~10 FPS gentle drift, cooler on battery & GPU

@Composable
fun AmbientBackground(
    preset: BgThemePreset,
    modifier: Modifier = Modifier,
    showParticles: Boolean = true,
    animateParticles: Boolean = true,
    isScrollingProvider: () -> Boolean = { false },
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        // Layer 1: Cached static pastel gradient background (rebuilt only when preset or size changes)
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val baseBrush = Brush.linearGradient(
                        colors = preset.linearColors,
                        start = Offset.Zero,
                        end = Offset(size.width * 0.85f, size.height),
                    )
                    val maxDim = max(size.width, size.height)
                    val radialLayers = preset.glows.map { glow ->
                        val center = Offset(size.width * glow.centerX, size.height * glow.centerY)
                        val radius = maxDim * glow.radiusFraction
                        Triple(
                            Brush.radialGradient(
                                colors = listOf(glow.color, Color.Transparent),
                                center = center,
                                radius = radius,
                            ),
                            center,
                            radius,
                        )
                    }
                    onDrawBehind {
                        drawRect(brush = baseBrush)
                        radialLayers.forEach { (brush, center, radius) ->
                            drawCircle(brush = brush, center = center, radius = radius)
                        }
                    }
                }
        )

        // Layer 2: Same floating hearts & twinkling sparkles, throttled & lifecycle-paused with zero recomposition
        if (showParticles) {
            AmbientParticlesOverlay(
                animate = animateParticles,
                isScrollingProvider = isScrollingProvider,
            )
        }

        content()
    }
}

@Composable
private fun AmbientParticlesOverlay(
    animate: Boolean,
    isScrollingProvider: () -> Boolean,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val phaseState = remember { mutableFloatStateOf(0.18f) }

    LaunchedEffect(animate, lifecycleOwner, isScrollingProvider) {
        if (!animate) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val step = PARTICLE_FRAME_MS / PARTICLE_CYCLE_MS
            snapshotFlow { !isScrollingProvider() }.collectLatest { running ->
                if (!running) return@collectLatest
                while (true) {
                    delay(PARTICLE_FRAME_MS)
                    val next = phaseState.floatValue + step
                    phaseState.floatValue = if (next >= 1f) next - 1f else next
                }
            }
        }
    }

    val reusableHeartPath = remember {
        Path().apply {
            moveTo(1f, 1.76f)
            cubicTo(0.20f, 1.20f, 0f, 0.68f, 0.36f, 0.36f)
            cubicTo(0.64f, 0.12f, 0.92f, 0.36f, 1f, 0.60f)
            cubicTo(1.08f, 0.36f, 1.36f, 0.12f, 1.64f, 0.36f)
            cubicTo(2f, 0.68f, 1.80f, 1.20f, 1f, 1.76f)
            close()
        }
    }
    val reusableSparklePath = remember {
        Path().apply {
            moveTo(0f, -1f)
            lineTo(0.28f, -0.28f)
            lineTo(1f, 0f)
            lineTo(0.28f, 0.28f)
            lineTo(0f, 1f)
            lineTo(-0.28f, 0.28f)
            lineTo(-1f, 0f)
            lineTo(-0.28f, -0.28f)
            close()
        }
    }

    Spacer(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                // Read state strictly inside draw phase -> zero recompositions
                val currentPhase = phaseState.floatValue
                HEART_SPECS.forEachIndexed { i, spec ->
                    val drift = (currentPhase + i * 0.2f) % 1f
                    val sway = sin((drift * 2f * PI).toFloat()) * 14f
                    val yPos = size.height * spec.y + (0.5f - drift) * 46f
                    val alpha = (sin((drift * PI).toFloat()) * 0.22f).coerceIn(0f, 0.22f)
                    if (alpha > 0.01f) {
                        drawCachedUnitPath(
                            path = reusableHeartPath,
                            center = Offset(size.width * spec.x + sway, yPos),
                            scale = spec.sizeDp * density * 0.55f,
                            offsetX = -1f,
                            offsetY = -1f,
                            color = RoseBrand.copy(alpha = alpha),
                        )
                    }
                }

                SPARKLE_SPECS.forEach { spec ->
                    val twinkle = sin(((currentPhase + spec.phaseOffset) * 2f * PI).toFloat()) * 0.5f + 0.5f
                    val alpha = 0.14f + twinkle * 0.36f
                    val radius = (3.5f + twinkle * 2.5f) * density * 0.6f
                    drawCachedUnitPath(
                        path = reusableSparklePath,
                        center = Offset(size.width * spec.x, size.height * spec.y),
                        scale = radius,
                        offsetX = 0f,
                        offsetY = 0f,
                        color = Color.White.copy(alpha = alpha),
                    )
                }
            }
    )
}

private fun DrawScope.drawCachedUnitPath(
    path: Path,
    center: Offset,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    color: Color,
) {
    withTransform({
        translate(left = center.x, top = center.y)
        scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
        translate(left = offsetX, top = offsetY)
    }) {
        drawPath(path = path, color = color)
    }
}
