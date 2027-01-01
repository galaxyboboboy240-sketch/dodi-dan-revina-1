package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.example.ui.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Memory
import com.example.ui.theme.CaveatFont
import com.example.ui.theme.CreamSoft
import com.example.ui.theme.Ink
import com.example.ui.theme.InkMuted
import com.example.ui.theme.Ivory
import com.example.ui.theme.RoseBorder
import com.example.ui.theme.RoseBrand
import com.example.ui.theme.RoseDeep
import com.example.ui.theme.RoseSoft
import java.util.Calendar

@Composable
fun OnThisDayCard(
    memories: List<Memory>,
    onMemoryClick: (Memory) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (memories.isEmpty()) return
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }

    val cardBrush = remember {
        Brush.linearGradient(listOf(RoseSoft.copy(alpha = 0.85f), Ivory))
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("on_this_day_card"),
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, RoseBorder),
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .background(cardBrush)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = RoseBrand,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Hari Ini di Tahun Lalu",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = RoseDeep,
                )
                Text(
                    text = "· ${memories.size} momen",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted,
                )
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
            ) {
                items(
                    items = memories,
                    key = { it.id },
                    contentType = { "otd_item" },
                ) { mem ->
                    val yearsAgo = (currentYear - mem.year).coerceAtLeast(1)
                    val thumb = rememberThumbnailBitmap(mem.thumbDataUrl, cacheKey = mem.id, maxDisplayDim = 160)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Ivory,
                        border = BorderStroke(1.dp, RoseBorder.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .width(190.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onMemoryClick(mem) }
                            .testTag("on_this_day_item_${mem.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CreamSoft),
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb,
                                        contentDescription = mem.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    text = "$yearsAgo tahun lalu",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = RoseBrand,
                                )
                                Text(
                                    text = mem.title,
                                    fontFamily = CaveatFont,
                                    fontSize = 18.sp,
                                    lineHeight = 19.sp,
                                    color = Ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
