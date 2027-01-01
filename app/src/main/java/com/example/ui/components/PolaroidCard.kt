package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Memory
import com.example.data.util.formatMemoryDate
import com.example.ui.icons.rounded.BrokenImage
import com.example.ui.theme.CaveatFont
import com.example.ui.theme.CreamSoft
import com.example.ui.theme.Ink
import com.example.ui.theme.InkMuted
import com.example.ui.theme.Ivory
import com.example.ui.theme.PaperLine
import com.example.ui.theme.RoseBrand
import com.example.ui.theme.RoseDeep
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.WashiButter
import com.example.ui.theme.WashiLavender
import com.example.ui.theme.WashiMint
import com.example.ui.theme.WashiPeach
import com.example.ui.theme.WashiRose

private val WASHI_COLORS = listOf(WashiRose, WashiPeach, WashiLavender, WashiMint, WashiButter)
private val PolaroidShadowTint = Color(0x183A2D28)
private val PolaroidCardShape = RoundedCornerShape(8.dp)
private val PolaroidPhotoShape = RoundedCornerShape(4.dp)
private val PolaroidPillShape = RoundedCornerShape(50)
private val PolaroidCardBorder = BorderStroke(1.dp, PaperLine)
private val PolaroidOverlayBorder = BorderStroke(0.8.dp, PaperLine.copy(alpha = 0.7f))

@Composable
fun PolaroidCard(
    memory: Memory,
    index: Int,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tilt = remember(index) {
        when (index % 4) {
            0 -> -1.4f
            1 -> 1.2f
            2 -> 0.8f
            else -> -0.9f
        }
    }
    val tapeColor = remember(index) { WASHI_COLORS[index % WASHI_COLORS.size] }
    val isLocked = remember(memory.id, memory.isTimeCapsule, memory.day, memory.month, memory.year) {
        memory.isLockedCapsule()
    }
    val daysRemaining = remember(isLocked, memory.day, memory.month, memory.year) {
        if (isLocked) memory.capsuleDaysRemaining() else 0
    }
    val thumbBitmap = if (isLocked) null else rememberThumbnailBitmap(memory.thumbDataUrl, cacheKey = memory.id)
    val dateLabel = remember(memory.day, memory.month, memory.year) {
        formatMemoryDate(memory.day, memory.month, memory.year, shortMonth = true)
    }
    val uniqueReactions = remember(memory.reactions) {
        memory.reactions.values.filter { it.isNotBlank() }.distinct().take(2)
    }

    Box(
        modifier = modifier
            .padding(top = 8.dp)
            .graphicsLayer { rotationZ = tilt },
        contentAlignment = Alignment.TopCenter,
    ) {
        Surface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                // Lightweight drawn paper drop shadow (avoids expensive rotated RenderNode shadow passes)
                .drawBehind {
                    val cr = 8.dp.toPx()
                    drawRoundRect(
                        color = PolaroidShadowTint,
                        topLeft = Offset(1.5.dp.toPx(), 3.dp.toPx()),
                        size = size,
                        cornerRadius = CornerRadius(cr, cr),
                    )
                }
                .testTag("polaroid_card_${memory.id}"),
            shape = PolaroidCardShape,
            color = Ivory,
            border = PolaroidCardBorder,
            shadowElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier.padding(
                    start = 8.dp,
                    end = 8.dp,
                    top = 12.dp,
                    bottom = 12.dp,
                )
            ) {
                // Square polaroid photo frame (full printed-polaroid crop)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(PolaroidPhotoShape)
                        .background(CreamSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isLocked) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(WashiLavender.copy(alpha = 0.45f))
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Ivory.copy(alpha = 0.92f),
                                border = PolaroidOverlayBorder,
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Kapsul waktu terkunci",
                                        tint = RoseDeep,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Kapsul Waktu",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Ink,
                            )
                            Text(
                                text = if (daysRemaining == 1) "Terbuka besok" else "Terbuka $daysRemaining hr lagi",
                                style = MaterialTheme.typography.labelSmall,
                                color = RoseDeep,
                            )
                        }
                    } else if (thumbBitmap != null) {
                        Image(
                            bitmap = thumbBitmap,
                            contentDescription = memory.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.BrokenImage,
                            contentDescription = "Foto tidak tersedia",
                            tint = InkMuted.copy(alpha = 0.4f),
                            modifier = Modifier.size(32.dp),
                        )
                    }

                    // Favorite button overlay (hidden while capsule is locked)
                    if (!isLocked) {
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .testTag("polaroid_fav_${memory.id}"),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.90f),
                                border = PolaroidOverlayBorder,
                                shadowElevation = 0.dp,
                                modifier = Modifier.size(30.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (memory.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = if (memory.favorite) "Hapus dari favorit" else "Jadikan favorit",
                                        tint = if (memory.favorite) RoseBrand else InkMuted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Partner reaction emoji pill overlay (bottom-left)
                    if (!isLocked && uniqueReactions.isNotEmpty()) {
                        Surface(
                            shape = PolaroidPillShape,
                            color = Color.White.copy(alpha = 0.92f),
                            border = PolaroidOverlayBorder,
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(6.dp),
                        ) {
                            Text(
                                text = uniqueReactions.joinToString(" "),
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Handwritten Caveat title
                Text(
                    text = if (isLocked) "Kapsul Waktu" else memory.title,
                    fontFamily = CaveatFont,
                    fontSize = 20.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Date + uploader pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = InkMuted,
                        maxLines = 1,
                    )
                    Surface(
                        shape = PolaroidPillShape,
                        color = RoseSoft,
                    ) {
                        Text(
                            text = memory.uploadedBy,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = RoseBrand,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }

        // Pastel washi tape accent on top edge
        WashiTape(
            color = tapeColor,
            width = 54.dp,
            height = 14.dp,
            rotationDegrees = if (index % 2 == 0) -4f else 4f,
            modifier = Modifier.offset(y = (-6).dp),
        )
    }
}
