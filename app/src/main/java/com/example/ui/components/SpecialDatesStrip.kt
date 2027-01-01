package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SpecialDate
import com.example.data.util.computeSpecialDateCountdown
import com.example.ui.theme.Ink
import com.example.ui.theme.InkMuted
import com.example.ui.theme.Ivory
import com.example.ui.theme.PaperLine
import com.example.ui.theme.RoseBorder
import com.example.ui.theme.RoseBrand
import com.example.ui.theme.RoseDeep
import com.example.ui.theme.RoseSoft

@Composable
fun SpecialDatesStrip(
    specialDates: List<SpecialDate>,
    onManageClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sorted = remember(specialDates) {
        specialDates.map { item ->
            item to computeSpecialDateCountdown(item.day, item.month, item.year, item.repeatYearly)
        }.sortedWith(
            compareBy<Pair<SpecialDate, com.example.data.util.SpecialDateCountdown>> {
                it.second.isPastOneTime
            }.thenBy {
                if (it.second.isPastOneTime) -it.second.daysUntil else it.second.daysUntil
            }
        )
    }

    LazyRow(
        modifier = modifier.testTag("special_dates_strip"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(sorted, key = { it.first.id }, contentType = { "special_date" }) { (item, cd) ->
            val highlight = cd.isToday || (!cd.isPastOneTime && cd.daysUntil <= 7)
            Surface(
                onClick = onManageClick,
                shape = RoundedCornerShape(14.dp),
                color = if (highlight) RoseSoft else Ivory.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, if (highlight) RoseBrand.copy(alpha = 0.55f) else PaperLine),
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Text(text = item.emoji, fontSize = 18.sp)
                    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${cd.badgeText} · ${cd.formattedDate}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (cd.isToday) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (highlight) RoseDeep else InkMuted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        item(key = "add_special_date", contentType = "special_date_add") {
            Surface(
                onClick = onManageClick,
                shape = RoundedCornerShape(50),
                color = Ivory.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, RoseBorder),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("open_special_dates_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Kelola tanggal spesial",
                        tint = RoseBrand,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Kelola",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = RoseDeep,
                    )
                }
            }
        }
    }
}
