package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlin.math.abs
import kotlinx.coroutines.launch

internal fun LazyListState.centerIndex(): Int {
    val info = layoutInfo
    val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
    return info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - center) }?.index
        ?: firstVisibleItemIndex
}

@Composable
internal fun PeriodWheel(state: LazyListState, unit: String, modifier: Modifier, count: Int) {
    val selected by remember(state) { derivedStateOf { state.centerIndex() } }
    val scope = rememberCoroutineScope()
    val motion = motionAllowed(LocalEffects.current)
    val years = unit == "year"
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val rows = if (maxHeight >= 240.dp) 5 else 3
        val height = minOf(48.dp, maxHeight / rows)
        Box(
            Modifier.fillMaxWidth()
                .height(height)
                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(14.dp))
        )
        LazyColumn(
            modifier = Modifier.fillMaxWidth().height(height * rows).testTag("$unit-wheel"),
            state = state,
            flingBehavior = rememberSnapFlingBehavior(state),
            contentPadding = PaddingValues(vertical = height * (rows / 2)),
        ) {
            items(count) { index ->
                val clock = unit == "hour" || unit == "minute"
                val value = index + if (years) 1900 else if (clock) 0 else 1
                val active = selected == index
                Box(
                    Modifier.fillMaxWidth()
                        .height(height)
                        .testTag("period-$unit-$value")
                        .selectable(active, role = Role.RadioButton) {
                            scope.launch {
                                if (motion) state.animateScrollToItem(index)
                                else state.scrollToItem(index)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        when (unit) {
                            "hour",
                            "minute" -> value.toString().padStart(2, '0')
                            "year" -> "${value}年"
                            "month" -> "${value}月"
                            else -> "${value}日"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        color =
                            if (active) MaterialTheme.colorScheme.onSecondaryContainer
                            else
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                    alpha = if (abs(selected - index) > 1) .52f else .85f
                                ),
                    )
                }
            }
        }
    }
}

@Composable
fun PeriodPicker(date: LocalDate, mode: String, dismiss: () -> Unit, choose: (LocalDate) -> Unit) {
    MomentMenu(date, null, mode, dismiss) { d, _ -> choose(d) }
}

/** One anchored menu. A date and its clock are applied together, only on confirmation. */
@Composable
internal fun MomentMenu(
    date: LocalDate,
    time: java.time.LocalTime?,
    mode: String,
    dismiss: () -> Unit,
    choose: (LocalDate, java.time.LocalTime) -> Unit,
) {
    val daily = mode == "day"
    val monthly = daily || mode == "month"
    val clock = time != null
    val years = rememberLazyListState(date.year.coerceIn(1900, 2200) - 1900)
    val months = rememberLazyListState(date.monthValue - 1)
    val days = rememberLazyListState(date.dayOfMonth - 1)
    val hours = rememberLazyListState(time?.hour ?: 0)
    val minutes = rememberLazyListState(time?.minute ?: 0)
    val period by
        remember(years, months, monthly) {
            derivedStateOf {
                java.time.YearMonth.of(
                    1900 + years.centerIndex(),
                    if (monthly) months.centerIndex() + 1 else 1,
                )
            }
        }
    val length = period.lengthOfMonth()
    LaunchedEffect(length) {
        if (daily && days.centerIndex() >= length) days.scrollToItem(length - 1)
    }
    val width =
        when {
            daily && clock -> 344.dp
            daily -> 288.dp
            else -> 244.dp
        }
    AnchoredMenu(
        expanded = true,
        onDismissRequest = dismiss,
        modifier =
            Modifier.width(width)
                .testTag(
                    when {
                        daily -> "app-date-picker"
                        clock -> "app-time-picker"
                        else -> "period-menu"
                    }
                ),
        shape = RoundedCornerShape(22.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            Modifier.width(width).padding(horizontal = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        daily && clock -> "日期和时间"
                        daily -> "选择日期"
                        clock -> "选择时间"
                        monthly -> "选择年月"
                        else -> "选择年份"
                    },
                    Modifier.weight(1f).padding(start = 6.dp),
                    style = MaterialTheme.typography.titleSmall,
                )
                TextButton(
                    onClick = {
                        val now = java.time.LocalDateTime.now()
                        choose(
                            when {
                                daily -> now.toLocalDate()
                                monthly -> now.toLocalDate().withDayOfMonth(1)
                                else -> now.toLocalDate().withDayOfYear(1)
                            },
                            now.toLocalTime().withSecond(0).withNano(0),
                        )
                    },
                    colors = transparentButtonColors(),
                ) {
                    Text(
                        when {
                            clock -> "现在"
                            daily -> "今天"
                            monthly -> "返回本月"
                            else -> "返回今年"
                        }
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().height(144.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (mode != "time") PeriodWheel(years, "year", Modifier.weight(1.55f), 301)
                if (monthly) PeriodWheel(months, "month", Modifier.weight(1f), 12)
                if (daily) PeriodWheel(days, "day", Modifier.weight(1f), length)
                if (clock) {
                    PeriodWheel(hours, "hour", Modifier.weight(1f), 24)
                    Text(":")
                    PeriodWheel(minutes, "minute", Modifier.weight(1f), 60)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = dismiss, modifier = Modifier.weight(1f)) { Text("取消") }
                Button(
                    onClick = {
                        choose(
                            period.atDay(
                                if (daily) (days.centerIndex() + 1).coerceIn(1, length) else 1
                            ),
                            java.time.LocalTime.of(hours.centerIndex(), minutes.centerIndex()),
                        )
                    },
                    enabled =
                        listOf(years, months, days, hours, minutes).none { it.isScrollInProgress },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("确定")
                }
            }
        }
    }
}
