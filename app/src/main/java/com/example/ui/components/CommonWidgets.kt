package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import com.example.ui.icons.rounded.Schedule
import com.example.ui.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.data.util.ImageUtils
import com.example.data.util.formatLiveClock
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.CaveatFont
import com.example.ui.theme.Ink
import com.example.ui.theme.InkMuted
import com.example.ui.theme.Ivory
import com.example.ui.theme.PaperLine
import com.example.ui.theme.RoseBrand
import com.example.ui.theme.WashiRose
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

@Composable
fun WashiTape(
    modifier: Modifier = Modifier,
    color: Color = WashiRose,
    width: Dp = 64.dp,
    height: Dp = 18.dp,
    rotationDegrees: Float = -3f,
) {
    Box(
        modifier = modifier
            .rotate(rotationDegrees)
            .width(width)
            .height(height)
            .background(color = color, shape = RoundedCornerShape(3.dp))
    )
}

@Composable
fun LiveClockChip(
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
    isPausedProvider: () -> Boolean = { false },
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isActive, lifecycleOwner, isPausedProvider) {
        if (!isActive) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            snapshotFlow { !isPausedProvider() }.collectLatest { running ->
                if (!running) return@collectLatest
                while (true) {
                    val now = System.currentTimeMillis()
                    nowMillis = now
                    // Align to next whole second to eliminate drift and extra ticks
                    val delayMs = (1000L - (now % 1000L)).coerceIn(50L, 1000L)
                    delay(delayMs)
                }
            }
        }
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = Ivory.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, PaperLine),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = RoseBrand,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = formatLiveClock(nowMillis),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = InkMuted,
            )
        }
    }
}

@Composable
fun OfflineBanner(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = AmberSoft,
        border = BorderStroke(1.dp, AmberWarm.copy(alpha = 0.25f)),
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.WifiOff,
                contentDescription = "Sedang luring",
                tint = AmberWarm,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Kamu sedang offline. Menampilkan kenangan tersimpan.",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = AmberWarm,
            )
        }
    }
}

@Composable
fun LoadingMemories(
    message: String = "Menyiapkan album kenangan...",
    modifier: Modifier = Modifier,
) {
    val pulse = rememberInfiniteTransition(label = "loading_heart")
    val scale by pulse.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "scale",
    )
    val alpha by pulse.animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "alpha",
    )

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier
                    .size(68.dp)
                    .scale(scale),
                shape = CircleShape,
                color = Ivory.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, PaperLine),
                shadowElevation = 4.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = RoseBrand.copy(alpha = alpha),
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
            Text(
                text = message,
                fontFamily = CaveatFont,
                style = MaterialTheme.typography.headlineSmall,
                color = InkMuted,
            )
        }
    }
}

/**
 * Keeps read-only clickable dropdown fields visually active (crisp text, label, border,
 * and chevron icon) even when `enabled = false` is used to intercept taps for DropdownMenu.
 */
@Composable
fun activeDropdownColors(visuallyEnabled: Boolean = true): TextFieldColors {
    return if (visuallyEnabled) {
        OutlinedTextFieldDefaults.colors(
            disabledTextColor = Ink,
            disabledBorderColor = InkMuted.copy(alpha = 0.55f),
            disabledLabelColor = InkMuted,
            disabledTrailingIconColor = InkMuted,
            disabledPlaceholderColor = InkMuted,
            disabledContainerColor = Ivory,
        )
    } else {
        OutlinedTextFieldDefaults.colors()
    }
}

/**
 * Returns a cached thumbnail ImageBitmap synchronously if already decoded,
 * otherwise decodes off the Main thread on Dispatchers.Default to keep scrolling cool and smooth.
 */
@Composable
fun rememberThumbnailBitmap(
    dataUrl: String,
    cacheKey: String? = null,
    maxDisplayDim: Int = 448,
): ImageBitmap? {
    val cached = remember(cacheKey, dataUrl.length, maxDisplayDim) {
        ImageUtils.getCachedThumbBitmap(dataUrl, cacheKey, maxDisplayDim)
    }
    val state = produceState<ImageBitmap?>(
        initialValue = cached,
        key1 = cacheKey ?: dataUrl,
        key2 = maxDisplayDim,
    ) {
        if (value == null && dataUrl.isNotBlank()) {
            // Brief settle avoids wasting CPU decoding photos that fly off-screen during a fast fling
            delay(45L)
            value = withContext(ImageUtils.thumbDecodeDispatcher) {
                ImageUtils.decodeDataUrlToImageBitmap(dataUrl, cacheKey, maxDisplayDim)
            }
        }
    }
    return cached ?: state.value
}
