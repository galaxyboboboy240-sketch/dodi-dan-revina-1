package com.example.ui.dialogs

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.example.ui.icons.rounded.ChevronLeft
import com.example.ui.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import com.example.ui.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import com.example.ui.icons.rounded.Shuffle
import com.example.ui.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.data.model.Memory
import com.example.data.util.ImageUtils
import com.example.data.util.OriginalPhotoData
import com.example.data.util.formatMemoryDate
import com.example.ui.components.rememberThumbnailBitmap
import com.example.ui.theme.CaveatFont
import com.example.ui.theme.RoseBrand
import com.example.ui.theme.RoseSoft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val SLIDESHOW_INTERVALS_MS = listOf(3_000L, 5_000L, 8_000L)

@Composable
fun SlideshowDialog(
    memories: List<Memory>,
    initialMemoryId: String? = null,
    onDismiss: () -> Unit,
    onLoadOriginalPhoto: suspend (memoryId: String) -> OriginalPhotoData?,
) {
    if (memories.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    var shuffleEnabled by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var showControls by remember { mutableStateOf(true) }
    var intervalIndex by remember { mutableIntStateOf(1) } // Default: 5 detik
    val intervalMs = SLIDESHOW_INTERVALS_MS[intervalIndex]

    var lastSlideKey by remember { mutableStateOf("") }
    var shuffleAnchorId by remember { mutableStateOf(initialMemoryId) }

    // Keep track of ordered playlist; when shuffle toggles on, pin the anchor photo first
    var playOrder by remember(memories, shuffleEnabled) {
        val base = memories
        val ordered = if (!shuffleEnabled || base.size <= 1) {
            base
        } else {
            val anchorMem = shuffleAnchorId?.let { id -> base.firstOrNull { it.id == id } }
            val rest = base.filterNot { it.id == anchorMem?.id }.shuffled()
            if (anchorMem != null) listOf(anchorMem) + rest else base.shuffled()
        }
        mutableStateOf(ordered)
    }

    var currentIndex by remember(memories.size) {
        val startIdx = if (!initialMemoryId.isNullOrBlank() && !shuffleEnabled) {
            playOrder.indexOfFirst { it.id == initialMemoryId }.coerceAtLeast(0)
        } else {
            0
        }
        mutableIntStateOf(startIdx)
    }

    val safeIndex = currentIndex.coerceIn(0, playOrder.lastIndex)
    val currentMemory = playOrder[safeIndex]
    val nextIndex = if (playOrder.size > 1) (safeIndex + 1) % playOrder.size else 0
    val nextMemory = if (playOrder.size > 1) playOrder[nextIndex] else null

    // Keep only 2 decoded high-quality bitmaps in RAM at any time (current + preloaded next)
    var currentSlideId by remember { mutableStateOf<String?>(null) }
    var currentSlideBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var nextSlideId by remember { mutableStateOf<String?>(null) }
    var nextSlideBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    // Smooth GPU progress & subtle Ken Burns scale animation
    val slideProgress = remember { Animatable(0f) }
    val kenBurnsScale = remember { Animatable(1f) }

    // Load current bitmap immediately (promoting preloaded next bitmap if available for zero stutter)
    LaunchedEffect(currentMemory.id) {
        if (nextSlideId == currentMemory.id && nextSlideBitmap != null) {
            currentSlideId = nextSlideId
            currentSlideBitmap = nextSlideBitmap
            nextSlideId = null
            nextSlideBitmap = null
        } else if (currentSlideId != currentMemory.id) {
            currentSlideId = currentMemory.id
            // Start with instant 640px cached thumbnail so transition never flashes blank
            currentSlideBitmap = withContext(Dispatchers.Default) {
                ImageUtils.decodeDataUrlToImageBitmap(currentMemory.thumbDataUrl)
            }
            val original = onLoadOriginalPhoto(currentMemory.id)
            if (original != null && original.bytes.isNotEmpty()) {
                val crisp = ImageUtils.decodeBytesForSlideshow(original.bytes, maxDim = 1280)
                if (crisp != null && currentSlideId == currentMemory.id) {
                    currentSlideBitmap = crisp
                }
            }
        }
    }

    // Preload ONLY the next slide quietly in background so transitions are silky-smooth
    LaunchedEffect(nextMemory?.id) {
        val target = nextMemory ?: return@LaunchedEffect
        if (nextSlideId == target.id && nextSlideBitmap != null) return@LaunchedEffect
        val original = onLoadOriginalPhoto(target.id)
        val decoded = if (original != null && original.bytes.isNotEmpty()) {
            ImageUtils.decodeBytesForSlideshow(original.bytes, maxDim = 1280)
        } else {
            withContext(Dispatchers.Default) {
                ImageUtils.decodeDataUrlToImageBitmap(target.thumbDataUrl)
            }
        }
        if (decoded != null) {
            nextSlideId = target.id
            nextSlideBitmap = decoded
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current

    // Auto-advance timer driven by linear GPU Animatable (pauses when backgrounded, resumes smoothly)
    LaunchedEffect(currentMemory.id, isPlaying, intervalMs, playOrder.size, lifecycleOwner) {
        if (!isPlaying) return@LaunchedEffect
        if (playOrder.size <= 1) {
            slideProgress.snapTo(1f)
            return@LaunchedEffect
        }
        val slideKey = "${currentMemory.id}|$intervalMs"
        if (lastSlideKey != slideKey) {
            lastSlideKey = slideKey
            slideProgress.snapTo(0f)
        }
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val remainingFraction = (1f - slideProgress.value).coerceIn(0.05f, 1f)
            slideProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = (intervalMs * remainingFraction).toInt().coerceAtLeast(100),
                    easing = LinearEasing,
                ),
            )
            currentIndex = (safeIndex + 1) % playOrder.size
        }
    }

    // Subtle, GPU-only Ken Burns zoom for cinematic feel (pauses when backgrounded)
    LaunchedEffect(currentMemory.id, isPlaying, intervalMs, lifecycleOwner) {
        if (!isPlaying) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (kenBurnsScale.value >= 1.055f) kenBurnsScale.snapTo(1f)
            val remainingFraction = (1f - slideProgress.value).coerceIn(0.15f, 1f)
            kenBurnsScale.animateTo(
                targetValue = 1.06f,
                animationSpec = tween(
                    durationMillis = (intervalMs * remainingFraction).toInt().coerceAtLeast(600),
                    easing = FastOutSlowInEasing,
                ),
            )
        }
    }

    // Reset Ken Burns scale cleanly when slide changes
    LaunchedEffect(currentMemory.id) {
        kenBurnsScale.snapTo(1f)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val view = LocalView.current
        DisposableEffect(isPlaying) {
            val prev = view.keepScreenOn
            view.keepScreenOn = isPlaying
            onDispose { view.keepScreenOn = prev }
        }

        val topScrim = remember {
            Brush.verticalGradient(listOf(Color(0xB81E1512), Color.Transparent))
        }
        val bottomScrim = remember {
            Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC1E1512)))
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF1E1512))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { showControls = !showControls },
                )
                .testTag("slideshow_root"),
        ) {
            // Animated crossfade + subtle scale transition running purely on GPU
            AnimatedContent(
                targetState = currentMemory,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(750, easing = FastOutSlowInEasing)) +
                        scaleIn(
                            initialScale = 0.96f,
                            animationSpec = tween(750, easing = FastOutSlowInEasing),
                        )) togetherWith fadeOut(animationSpec = tween(650, easing = FastOutSlowInEasing))
                },
                label = "slideshow_crossfade",
                modifier = Modifier.fillMaxSize(),
            ) { mem ->
                val bmp = if (mem.id == currentSlideId && currentSlideBitmap != null) {
                    currentSlideBitmap
                } else {
                    rememberThumbnailBitmap(mem.thumbDataUrl)
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = mem.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val s = if (mem.id == currentMemory.id) kenBurnsScale.value else 1f
                                    scaleX = s
                                    scaleY = s
                                },
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = RoseBrand.copy(alpha = 0.4f),
                            modifier = Modifier.size(56.dp),
                        )
                    }
                }
            }

            // Subtle top & bottom gradient scrims for crisp readability
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .align(Alignment.TopCenter)
                    .background(topScrim),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .align(Alignment.BottomCenter)
                    .background(bottomScrim),
            )

            // Minimal GPU-scaled progress bar along top safe edge
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .safeDrawingPadding()
                    .align(Alignment.TopCenter),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.24f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(0f, 0.5f)
                                scaleX = slideProgress.value.coerceIn(0f, 1f)
                            }
                            .background(RoseSoft),
                    )
                }

                // Top HUD controls
                AnimatedVisibility(
                    visible = showControls,
                    enter = fadeIn(tween(220)),
                    exit = fadeOut(tween(220)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.36f),
                        ) {
                            Text(
                                text = "${safeIndex + 1} / ${playOrder.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            // Speed toggle chip (3d / 5d / 8d)
                            Surface(
                                onClick = {
                                    intervalIndex = (intervalIndex + 1) % SLIDESHOW_INTERVALS_MS.size
                                },
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.36f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("slideshow_speed_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Timer,
                                        contentDescription = "Durasi tiap foto",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = "${intervalMs / 1000}d",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White,
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    val nextShuffle = !shuffleEnabled
                                    shuffleAnchorId = currentMemory.id
                                    shuffleEnabled = nextShuffle
                                    currentIndex = if (nextShuffle) {
                                        0
                                    } else {
                                        memories.indexOfFirst { it.id == currentMemory.id }.coerceAtLeast(0)
                                    }
                                },
                                modifier = Modifier.testTag("slideshow_shuffle_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shuffle,
                                    contentDescription = if (shuffleEnabled) "Matikan acak" else "Putar acak",
                                    tint = if (shuffleEnabled) RoseSoft else Color.White.copy(alpha = 0.72f),
                                )
                            }

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("slideshow_close_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Tutup slideshow",
                                    tint = Color.White,
                                )
                            }
                        }
                    }
                }
            }

            // Bottom memory story + playback controls
            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn(tween(240)),
                exit = fadeOut(tween(240)),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .safeDrawingPadding(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AnimatedContent(
                        targetState = currentMemory,
                        transitionSpec = {
                            fadeIn(tween(420)) togetherWith fadeOut(tween(280))
                        },
                        label = "slideshow_caption",
                    ) { mem ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = mem.title,
                                    fontFamily = CaveatFont,
                                    fontSize = 30.sp,
                                    lineHeight = 32.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (mem.favorite) {
                                    Icon(
                                        imageVector = Icons.Rounded.Favorite,
                                        contentDescription = "Favorit",
                                        tint = Color(0xFFFF8FAB),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = formatMemoryDate(mem.day, mem.month, mem.year),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.85f),
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = RoseBrand.copy(alpha = 0.80f),
                                ) {
                                    Text(
                                        text = mem.uploadedBy,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            if (mem.caption.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = mem.caption,
                                    fontFamily = CaveatFont,
                                    fontSize = 20.sp,
                                    lineHeight = 23.sp,
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // Playback transport controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                if (playOrder.size > 1) {
                                    currentIndex = if (safeIndex == 0) playOrder.lastIndex else safeIndex - 1
                                }
                            },
                            enabled = playOrder.size > 1,
                            modifier = Modifier.testTag("slideshow_prev_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronLeft,
                                contentDescription = "Foto sebelumnya",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                        }

                        Spacer(modifier = Modifier.size(16.dp))

                        Surface(
                            onClick = { isPlaying = !isPlaying },
                            shape = CircleShape,
                            color = RoseBrand,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(56.dp)
                                .testTag("slideshow_play_pause_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Jeda slideshow" else "Lanjutkan slideshow",
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.size(16.dp))

                        IconButton(
                            onClick = {
                                if (playOrder.size > 1) {
                                    currentIndex = (safeIndex + 1) % playOrder.size
                                }
                            },
                            enabled = playOrder.size > 1,
                            modifier = Modifier.testTag("slideshow_next_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Foto berikutnya",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
