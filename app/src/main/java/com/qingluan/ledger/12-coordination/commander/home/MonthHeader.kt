package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.LocalDate

@Composable
fun MonthHeader(
    month: LocalDate,
    selected: String,
    choose: (String) -> Unit,
    entries: List<Entry>,
    showDays: Boolean,
    day: Int,
    pick: (Int) -> Unit,
    change: (LocalDate) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val accent = tabAccent(0, LocalDarkAppearance.current)
    val monthDrag =
        Modifier.pointerInput(month) {
            var delta = 0f
            detectHorizontalDragGestures(
                onDragStart = { delta = 0f },
                onDragEnd = {
                    if (kotlin.math.abs(delta) > 64.dp.toPx()) {
                        val next = month.plusMonths(if (delta > 0) -1 else 1)
                        if (next.year in 1900..2200) change(next)
                    }
                },
            ) { _, dx ->
                delta += dx
            }
        }
    val counts =
        remember(entries, month) { entries.groupingBy { it.date().dayOfMonth }.eachCount() }
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                Row(
                    monthDrag
                        .testTag("detail-period")
                        .elasticClickable { open = true }
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${month.monthValue}月",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Icon(Icons.Outlined.ExpandMore, null, Modifier.size(18.dp))
                    Text(
                        "${month.year} · ${entries.size} 笔",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
                if (open)
                    PeriodPicker(month, "month", { open = false }) {
                        change(it)
                        open = false
                    }
            }
            listOf(
                    "all" to Icons.Outlined.ViewAgenda,
                    "receipt" to Icons.Outlined.Image,
                    "note" to Icons.Outlined.EditNote,
                )
                .forEachIndexed { i, (id, image) ->
                    val active = selected == id
                    IconButton(
                        onClick = { choose(if (active) "all" else id) },
                        modifier =
                            Modifier.size(42.dp).testTag("collection-" + id).semantics {
                                this.selected = active
                            },
                        colors =
                            IconButtonDefaults.iconButtonColors(
                                containerColor =
                                    if (active) accent.copy(.16f)
                                    else androidx.compose.ui.graphics.Color.Transparent,
                                contentColor = if (active) accent else colors.onSurfaceVariant,
                            ),
                    ) {
                        Icon(image, listOf("全部", "票据", "备注")[i], Modifier.size(20.dp))
                    }
                }
        }
        if (showDays) MonthStrip(month, day, counts, pick, change)
    }
}
