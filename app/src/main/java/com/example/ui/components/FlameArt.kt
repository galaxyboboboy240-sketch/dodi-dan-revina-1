package com.example.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.data.model.FlameTier
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val FLAME_FRAME_MS = 80L // ~12.5 FPS warm flicker, cooler on GPU & battery
private const val FLICKER_CYCLE_MS = 1800f
private const val ORBIT_CYCLE_MS = 4600f

@Composable
fun FlameArt(
    tier: FlameTier,
    isLit: Boolean,
    isDying: Boolean = false,
    size: Dp = 56.dp,
    animate: Boolean = true,
    isScrollingProvider: () -> Boolean = { false },
    modifier: Modifier = Modifier,
) {
    val shouldAnimate = animate && (isLit || isDying)
    val lifecycleOwner = LocalLifecycleOwner.current
    val clockState = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(shouldAnimate, lifecycleOwner, isScrollingProvider) {
        if (!shouldAnimate) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val stepSec = FLAME_FRAME_MS / 1000f
            snapshotFlow { !isScrollingProvider() }.collectLatest { running ->
                if (!running) return@collectLatest
                while (true) {
                    delay(FLAME_FRAME_MS)
                    val next = clockState.floatValue + stepSec
                    clockState.floatValue = if (next >= 82.8f) next - 82.8f else next
                }
            }
        }
    }

    Spacer(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val w = this.size.width
                val h = this.size.height
                val cx = w * 0.5f
                val cy = h * 0.56f

                // Pre-allocate all Paths and Brushes once per size/tier change
                val outerPath = buildOuterFlamePath(w, h)
                val midPath = buildMidFlamePath(w, h)
                val corePath = buildCoreFlamePath(w, h)

                val ashBrush = Brush.verticalGradient(listOf(Color(0xFFD9CCC7), Color(0xFFBBA9A3)))
                val glowAlphaScale = if (isDying) 0.42f else 1f
                val haloBrush = if (tier.hasRainbowHalo && !isDying) {
                    Brush.sweepGradient(
                        listOf(
                            Color(0x99FFD666),
                            Color(0x99FF6B9D),
                            Color(0x999575FF),
                            Color(0x9938BDF8),
                            Color(0x9934D399),
                            Color(0x99FFD666),
                        ),
                        center = Offset(cx, cy),
                    )
                } else {
                    Brush.radialGradient(
                        colors = listOf(
                            tier.glowColor.copy(alpha = tier.glowColor.alpha * glowAlphaScale),
                            Color.Transparent,
                        ),
                        center = Offset(cx, cy),
                        radius = w * 0.48f,
                    )
                }

                val outerColors = if (isDying) {
                    listOf(Color(0xFFE0B488), Color(0xFFD97D48), Color(0xFF9E4432))
                } else tier.outerStops
                val midColors = if (isDying) {
                    listOf(Color(0xFFFFE5B4), Color(0xFFF0A25A), Color(0xFFCF6434))
                } else tier.midStops
                val coreColors = if (isDying) {
                    listOf(Color(0xFFFFF8E8), Color(0xFFF7CE86))
                } else tier.coreStops

                val outerBrush = Brush.verticalGradient(outerColors, startY = h * 0.14f, endY = h * 0.90f)
                val midBrush = Brush.verticalGradient(midColors, startY = h * 0.30f, endY = h * 0.86f)
                val coreBrush = Brush.verticalGradient(coreColors, startY = h * 0.50f, endY = h * 0.84f)

                val eyeY = h * 0.64f
                val eyeOffsetX = w * 0.085f
                val smilePath = if (tier.hasCuteFace && !isDying) {
                    Path().apply {
                        moveTo(cx - w * 0.042f, eyeY + h * 0.055f)
                        quadraticTo(cx, eyeY + h * 0.095f, cx + w * 0.042f, eyeY + h * 0.055f)
                    }
                } else null
                val smileStroke = Stroke(width = w * 0.022f, cap = StrokeCap.Round)

                val cw = w * 0.28f
                val ch = h * 0.14f
                val topY = h * 0.08f
                val crownPath = if (tier.hasCrown && !isDying) {
                    Path().apply {
                        moveTo(cx - cw * 0.5f, topY + ch)
                        lineTo(cx - cw * 0.58f, topY + ch * 0.25f)
                        lineTo(cx - cw * 0.22f, topY + ch * 0.62f)
                        lineTo(cx, topY)
                        lineTo(cx + cw * 0.22f, topY + ch * 0.62f)
                        lineTo(cx + cw * 0.58f, topY + ch * 0.25f)
                        lineTo(cx + cw * 0.5f, topY + ch)
                        close()
                    }
                } else null
                val crownBrush = Brush.verticalGradient(listOf(Color(0xFFFFE566), Color(0xFFF5A623)))

                onDrawBehind {
                    val tMs = if (shouldAnimate) clockState.floatValue * 1000f else 0f
                    val flicker = if (shouldAnimate) sin((tMs / FLICKER_CYCLE_MS) * 2f * PI).toFloat() else 0f
                    val orbitAngle = if (shouldAnimate) ((tMs % ORBIT_CYCLE_MS) / ORBIT_CYCLE_MS) * 360f else 42f

                    if (!isLit && !isDying) {
                        drawPath(path = outerPath, brush = ashBrush)
                        drawCircle(
                            color = Color(0x66C7B7B1),
                            radius = w * 0.08f,
                            center = Offset(cx, h * 0.16f),
                        )
                        return@onDrawBehind
                    }

                    // Glow halo
                    if (tier.hasRainbowHalo && !isDying) {
                        rotate(degrees = orbitAngle, pivot = Offset(cx, cy)) {
                            drawCircle(brush = haloBrush, radius = w * 0.46f, center = Offset(cx, cy))
                        }
                    } else {
                        drawCircle(brush = haloBrush, radius = w * 0.48f, center = Offset(cx, cy))
                    }

                    val scaleY = if (isDying) 0.80f + flicker * 0.04f else 1f + flicker * 0.035f
                    val scaleX = if (isDying) 0.84f - flicker * 0.03f else 1f - flicker * 0.025f
                    val skewX = if (isDying) flicker * 0.045f else flicker * 0.02f

                    withTransform({
                        translate(left = cx, top = h * 0.88f)
                        scale(scaleX = scaleX, scaleY = scaleY, pivot = Offset.Zero)
                        if (skewX != 0f) rotate(degrees = skewX * 26f, pivot = Offset.Zero)
                        translate(left = -cx, top = -h * 0.88f)
                    }) {
                        drawPath(path = outerPath, brush = outerBrush)
                        drawPath(path = midPath, brush = midBrush)
                        drawPath(path = corePath, brush = coreBrush)

                        if (smilePath != null) {
                            drawCircle(Color(0xFF3A2D28), radius = w * 0.030f, center = Offset(cx - eyeOffsetX, eyeY))
                            drawCircle(Color(0xFF3A2D28), radius = w * 0.030f, center = Offset(cx + eyeOffsetX, eyeY))
                            drawCircle(Color.White, radius = w * 0.011f, center = Offset(cx - eyeOffsetX - w * 0.008f, eyeY - w * 0.008f))
                            drawCircle(Color.White, radius = w * 0.011f, center = Offset(cx + eyeOffsetX - w * 0.008f, eyeY - w * 0.008f))
                            if (tier.hasBlush) {
                                drawOval(
                                    color = Color(0x88FF6B93),
                                    topLeft = Offset(cx - eyeOffsetX - w * 0.065f, eyeY + h * 0.025f),
                                    size = Size(w * 0.07f, h * 0.04f),
                                )
                                drawOval(
                                    color = Color(0x88FF6B93),
                                    topLeft = Offset(cx + eyeOffsetX - w * 0.005f, eyeY + h * 0.025f),
                                    size = Size(w * 0.07f, h * 0.04f),
                                )
                            }
                            drawPath(path = smilePath, color = Color(0xFF3A2D28), style = smileStroke)
                        }

                        if (crownPath != null) {
                            drawPath(path = crownPath, brush = crownBrush)
                            drawRoundRect(
                                color = Color(0xFFD9820B),
                                topLeft = Offset(cx - cw * 0.5f, topY + ch * 0.90f),
                                size = Size(cw, h * 0.028f),
                                cornerRadius = CornerRadius(4f, 4f),
                            )
                        }
                    }

                    // Orbiting sparkle for tier 150+
                    if (tier.hasOrbit && !isDying) {
                        val rad = (orbitAngle * PI / 180.0).toFloat()
                        val ox = cx + cos(rad) * w * 0.40f
                        val oy = cy + sin(rad) * h * 0.26f
                        drawCircle(
                            color = tier.sparkColors.first(),
                            radius = w * 0.045f,
                            center = Offset(ox, oy),
                        )
                        drawCircle(
                            color = Color.White,
                            radius = w * 0.022f,
                            center = Offset(ox, oy),
                        )
                    }
                }
            }
    )
}

private fun buildOuterFlamePath(w: Float, h: Float): Path = Path().apply {
    val cx = w * 0.5f
    moveTo(cx, h * 0.14f)
    cubicTo(w * 0.66f, h * 0.30f, w * 0.84f, h * 0.46f, w * 0.82f, h * 0.66f)
    cubicTo(w * 0.80f, h * 0.82f, w * 0.66f, h * 0.90f, cx, h * 0.90f)
    cubicTo(w * 0.34f, h * 0.90f, w * 0.20f, h * 0.82f, w * 0.18f, h * 0.66f)
    cubicTo(w * 0.16f, h * 0.46f, w * 0.34f, h * 0.30f, cx, h * 0.14f)
    close()
}

private fun buildMidFlamePath(w: Float, h: Float): Path = Path().apply {
    val cx = w * 0.5f
    moveTo(cx, h * 0.30f)
    cubicTo(w * 0.62f, h * 0.42f, w * 0.72f, h * 0.56f, w * 0.70f, h * 0.69f)
    cubicTo(w * 0.68f, h * 0.81f, w * 0.60f, h * 0.87f, cx, h * 0.87f)
    cubicTo(w * 0.40f, h * 0.87f, w * 0.32f, h * 0.81f, w * 0.30f, h * 0.69f)
    cubicTo(w * 0.28f, h * 0.56f, w * 0.38f, h * 0.42f, cx, h * 0.30f)
    close()
}

private fun buildCoreFlamePath(w: Float, h: Float): Path = Path().apply {
    val cx = w * 0.5f
    moveTo(cx, h * 0.50f)
    cubicTo(w * 0.57f, h * 0.58f, w * 0.61f, h * 0.66f, w * 0.60f, h * 0.74f)
    cubicTo(w * 0.59f, h * 0.82f, w * 0.55f, h * 0.85f, cx, h * 0.85f)
    cubicTo(w * 0.45f, h * 0.85f, w * 0.41f, h * 0.82f, w * 0.40f, h * 0.74f)
    cubicTo(w * 0.39f, h * 0.66f, w * 0.43f, h * 0.58f, cx, h * 0.50f)
    close()
}
