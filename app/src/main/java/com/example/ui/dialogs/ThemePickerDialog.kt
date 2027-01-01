package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.BG_THEME_PRESETS
import com.example.ui.theme.Cream
import com.example.ui.theme.Ink
import com.example.ui.theme.InkMuted
import com.example.ui.theme.Ivory
import com.example.ui.theme.PaperLine
import com.example.ui.theme.RoseBrand
import com.example.ui.theme.RoseSoft
import kotlin.math.max

@Composable
fun ThemePickerDialog(
    selectedThemeId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .heightIn(max = 600.dp),
            shape = RoundedCornerShape(24.dp),
            color = Cream,
            border = BorderStroke(1.dp, PaperLine),
            shadowElevation = 10.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("Warna Latar", style = MaterialTheme.typography.headlineMedium, color = Ink)
                        Text(
                            "${BG_THEME_PRESETS.size} pilihan gradasi lembut favoritmu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup pilihan warna latar", tint = InkMuted)
                    }
                }

                HorizontalDivider(color = PaperLine.copy(alpha = 0.7f))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    items(BG_THEME_PRESETS, key = { it.id }) { preset ->
                        val selected = preset.id == selectedThemeId
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) RoseSoft else Ivory,
                            border = BorderStroke(
                                width = if (selected) 1.8.dp else 1.dp,
                                color = if (selected) RoseBrand else PaperLine,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelect(preset.id) }
                                .testTag("bg_theme_${preset.id}"),
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(62.dp)
                                ) {
                                    Spacer(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillMaxSize()
                                            .drawWithCache {
                                                val linear = Brush.linearGradient(
                                                    colors = preset.linearColors,
                                                    start = Offset.Zero,
                                                    end = Offset(size.width, size.height),
                                                )
                                                val m = max(size.width, size.height)
                                                val radials = preset.glows.map { glow ->
                                                    val c = Offset(size.width * glow.centerX, size.height * glow.centerY)
                                                    val r = m * glow.radiusFraction
                                                    Triple(
                                                        Brush.radialGradient(
                                                            listOf(glow.color, Color.Transparent),
                                                            center = c,
                                                            radius = r,
                                                        ),
                                                        c,
                                                        r,
                                                    )
                                                }
                                                onDrawBehind {
                                                    drawRect(brush = linear)
                                                    radials.forEach { (brush, c, r) ->
                                                        drawCircle(brush = brush, center = c, radius = r)
                                                    }
                                                }
                                            }
                                    )
                                    if (selected) {
                                        Surface(
                                            shape = CircleShape,
                                            color = RoseBrand,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(20.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = "Terpilih",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
