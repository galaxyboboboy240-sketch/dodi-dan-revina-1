package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.example.ui.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import com.example.ui.icons.rounded.ExpandLess
import com.example.ui.icons.rounded.ExpandMore
import com.example.ui.icons.rounded.NotificationsActive
import com.example.ui.icons.rounded.NotificationsNone
import com.example.ui.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.data.model.Album
import com.example.data.model.FLAME_TIERS
import com.example.data.model.StreakState
import com.example.data.model.flameTierForCount
import com.example.data.model.nextFlameTierForCount
import com.example.data.util.StreakMood
import com.example.data.util.countdownToMidnight
import com.example.data.util.evaluateStreak
import com.example.ui.theme.CreamSoft
import com.example.ui.theme.Ink
import com.example.ui.theme.InkMuted
import com.example.ui.theme.Ivory
import com.example.ui.theme.PaperLine
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StreakCard(
    album: Album,
    streakState: StreakState?,
    modifier: Modifier = Modifier,
    animateFlame: Boolean = true,
    isScrollingProvider: () -> Boolean = { false },
    reminderEnabled: Boolean = false,
    reminderTimeText: String = "",
    onOpenReminder: (() -> Unit)? = null,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var nowMinuteBucket by remember { mutableLongStateOf(System.currentTimeMillis() / 60_000L) }
    var showDetails by remember { mutableStateOf(false) }

    // Only check minute rollover while app is started; never triggers 1s full-card recomposition
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = System.currentTimeMillis()
                nowMinuteBucket = now / 60_000L
                val nextMinuteDelay = (60_000L - (now % 60_000L)).coerceIn(1_000L, 60_000L)
                delay(nextMinuteDelay)
            }
        }
    }

    val eval = remember(streakState, album.isPartnerJoined, nowMinuteBucket) {
        evaluateStreak(streakState, album.isPartnerJoined, nowMinuteBucket * 60_000L)
    }
    val tier = remember(eval.activeCount) { flameTierForCount(eval.activeCount) }
    val nextTier = remember(eval.activeCount) { nextFlameTierForCount(eval.activeCount) }
    val isLit = eval.mood == StreakMood.COMPLETED || eval.mood == StreakMood.HALF_LIT
    val isDying = eval.mood == StreakMood.AT_RISK

    val cardBrush = remember(tier.id) {
        Brush.linearGradient(listOf(tier.cardStart, Ivory, tier.cardEnd))
    }
    val badgeBrush = remember(tier.id) {
        Brush.linearGradient(listOf(tier.badgeStart, tier.badgeEnd))
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("streak_card"),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        border = BorderStroke(1.2.dp, tier.cardBorder),
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .background(cardBrush)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Compact header row: flame badge + count/tier + headline + expand toggle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showDetails = !showDetails }
                    .testTag("streak_evolution_toggle"),
            ) {
                Surface(
                    modifier = Modifier.size(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.1.dp, tier.badgeBorder),
                ) {
                    Box(
                        modifier = Modifier.background(badgeBrush),
                        contentAlignment = Alignment.Center,
                    ) {
                        FlameArt(
                            tier = tier,
                            isLit = isLit || isDying,
                            isDying = isDying,
                            size = 36.dp,
                            animate = animateFlame,
                            isScrollingProvider = isScrollingProvider,
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "${eval.activeCount}",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = tier.accentColor,
                            )
                            Text(
                                text = "hari streak",
                                style = MaterialTheme.typography.labelLarge,
                                color = Ink,
                                maxLines = 1,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = tier.chipBg,
                            border = BorderStroke(1.dp, tier.chipBorder),
                        ) {
                            Text(
                                text = tier.name,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = tier.chipText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (isDying) {
                        AtRiskCountdownText(
                            isActive = animateFlame,
                            isScrollingProvider = isScrollingProvider,
                        )
                    } else {
                        val staticHeadline = when (eval.mood) {
                            StreakMood.WAITING_JOIN -> "Menunggu pasangan gabung"
                            StreakMood.COMPLETED -> "Api streak menyala hari ini!"
                            StreakMood.HALF_LIT -> "1 dari 2 sudah unggah hari ini"
                            else -> "Nyalakan api streak berdua"
                        }
                        Text(
                            text = staticHeadline,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onOpenReminder != null) {
                        IconButton(
                            onClick = onOpenReminder,
                            modifier = Modifier.testTag("streak_reminder_button"),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (reminderEnabled) tier.chipBg else Ivory.copy(alpha = 0.72f),
                                border = BorderStroke(
                                    1.dp,
                                    if (reminderEnabled) tier.accentColor.copy(alpha = 0.55f)
                                    else tier.chipBorder.copy(alpha = 0.65f),
                                ),
                            ) {
                                Box(
                                    modifier = Modifier.padding(6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (reminderEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                                        contentDescription = if (reminderEnabled && reminderTimeText.isNotBlank()) {
                                            "Pengingat streak aktif pukul $reminderTimeText"
                                        } else {
                                            "Atur pengingat harian streak"
                                        },
                                        tint = if (reminderEnabled) tier.accentColor else InkMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Ivory.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, tier.chipBorder.copy(alpha = 0.65f)),
                    ) {
                        Box(
                            modifier = Modifier.padding(6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (showDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (showDetails) "Tutup detail streak" else "Buka detail streak",
                                tint = tier.accentColor,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Compact partner status chips (always visible at a glance)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PartnerStreakChip(
                    name = album.ownerNickname,
                    done = eval.ownerDoneToday,
                    tier = tier,
                    modifier = Modifier.weight(1f),
                )
                PartnerStreakChip(
                    name = if (album.isPartnerJoined) album.partnerNickname else "${album.partnerNickname} (belum gabung)",
                    done = eval.partnerDoneToday,
                    tier = tier,
                    modifier = Modifier.weight(1f),
                )
            }

            // Slim milestone progress bar (visible even when collapsed)
            if (nextTier != null && !showDetails) {
                val range = (nextTier.minDays - tier.minDays).coerceAtLeast(1)
                val progress = ((eval.activeCount - tier.minDays).toFloat() / range.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50)),
                    color = tier.accentColor,
                    trackColor = Color.White.copy(alpha = 0.78f),
                )
            }

            // Expandable details: record, 7-day history, milestone progress & all 7 flame tiers
            AnimatedVisibility(visible = showDetails) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (eval.longest > 0) {
                        Text(
                            text = "Rekor terpanjang: ${eval.longest} hari",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = InkMuted,
                        )
                    }

                    // 7-day history pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        eval.last7Days.forEach { day ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Surface(
                                    modifier = Modifier.size(32.dp),
                                    shape = CircleShape,
                                    color = when {
                                        day.completed -> tier.badgeStart
                                        day.isToday -> CreamSoft
                                        else -> Ivory.copy(alpha = 0.7f)
                                    },
                                    border = BorderStroke(
                                        width = if (day.isToday) 1.6.dp else 1.dp,
                                        color = when {
                                            day.completed -> tier.badgeBorder
                                            day.isToday -> tier.accentColor.copy(alpha = 0.6f)
                                            else -> PaperLine
                                        },
                                    ),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (day.completed) {
                                            FlameArt(tier = tier, isLit = true, size = 20.dp, animate = false)
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .background(PaperLine, CircleShape)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = day.dayLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (day.isToday) tier.accentColor else InkMuted,
                                )
                            }
                        }
                    }

                    // Next milestone progress with label
                    if (nextTier != null) {
                        val range = (nextTier.minDays - tier.minDays).coerceAtLeast(1)
                        val progress = ((eval.activeCount - tier.minDays).toFloat() / range.toFloat()).coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Evolusi berikutnya: ${nextTier.name}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = InkMuted,
                                )
                                Text(
                                    text = "${eval.activeCount}/${nextTier.minDays} hari",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = tier.accentColor,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = tier.accentColor,
                                trackColor = Color.White.copy(alpha = 0.8f),
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = tier.accentColor,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "7 evolusi api streak",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = tier.accentColor,
                        )
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                    ) {
                        items(FLAME_TIERS, key = { it.id }) { item ->
                            val unlocked = eval.activeCount >= item.minDays || eval.longest >= item.minDays
                            Surface(
                                modifier = Modifier.width(78.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = if (unlocked) item.cardStart else Ivory.copy(alpha = 0.6f),
                                border = BorderStroke(
                                    width = if (item.id == tier.id) 1.8.dp else 1.dp,
                                    color = if (item.id == tier.id) item.accentColor else PaperLine,
                                ),
                            ) {
                                Column(
                                    modifier = Modifier.padding(7.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    FlameArt(tier = item, isLit = true, size = 30.dp, animate = false)
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (unlocked) item.accentColor else InkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${item.label} hari",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InkMuted,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PartnerStreakChip(
    name: String,
    done: Boolean,
    tier: com.example.data.model.FlameTier,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (done) tier.chipBg else Ivory.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, if (done) tier.chipBorder else PaperLine),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = if (done) "Sudah unggah" else "Belum unggah",
                tint = if (done) tier.accentColor else InkMuted.copy(alpha = 0.5f),
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = name,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = if (done) tier.chipText else InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AtRiskCountdownText(
    isActive: Boolean,
    isScrollingProvider: () -> Boolean = { false },
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(isActive, lifecycleOwner, isScrollingProvider) {
        if (!isActive) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            snapshotFlow { !isScrollingProvider() }.collectLatest { running ->
                if (!running) return@collectLatest
                while (true) {
                    val now = System.currentTimeMillis()
                    nowMillis = now
                    delay((1000L - (now % 1000L)).coerceIn(50L, 1000L))
                }
            }
        }
    }

    Text(
        text = "Hampir padam · ${countdownToMidnight(nowMillis)}",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = Color(0xFFC2410C),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
