package com.qingluan.ledger

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate

data class TagTotal(val name: String, val count: Int, val amount: Long)

/** One bill contributes once to each of its distinct historical tag names. */
fun tagTotals(rows: List<Entry>, categories: List<Category> = emptyList()): List<TagTotal> {
    require(rows.map { it.currencyCode }.distinct().size <= 1) { "不同币种不能合计" }
    require(rows.map { it.type }.distinct().size <= 1) { "收入与支出须分别统计" }
    val grouped = linkedMapOf<String, MutableList<Entry>>()
    rows.forEach { entry ->
        TagCatalog.names(entry.tags).forEach { name ->
            grouped.getOrPut(name) { mutableListOf() }.add(entry)
        }
    }
    return grouped
        .map { (name, entries) ->
            TagTotal(
                name,
                entries.size,
                statisticsEntries(entries, categories).fold(0L) { sum, entry ->
                    Math.addExact(sum, entry.amount)
                },
            )
        }
        .sortedWith(compareByDescending<TagTotal> { it.amount }.thenBy { it.name })
}

@Composable
fun TagInsightsPage(rows: List<Entry>, cats: List<Category>, back: () -> Unit) {
    var month by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }
    var type by remember { mutableStateOf("EXPENSE") }
    var categoryId by remember { mutableLongStateOf(0) }
    val main = LocalMainCurrency.current
    var currency by remember { mutableStateOf(main) }
    var periodOpen by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val monthRows =
        remember(rows, month, type, categoryId) {
            val span = DateSpan.month(month)
            rows.filter {
                it.type == type &&
                    span.contains(it) &&
                    (categoryId == 0L || it.categoryId == categoryId)
            }
        }
    val codes = remember(monthRows) { monthRows.map { it.currencyCode }.distinct().sorted() }
    LaunchedEffect(codes) { if (currency !in codes && codes.isNotEmpty()) currency = codes.first() }
    val filtered =
        remember(monthRows, currency) { monthRows.filter { it.currencyCode == currency } }
    val tagged = remember(filtered) { filtered.filter { TagCatalog.names(it.tags).isNotEmpty() } }
    val summary =
        remember(tagged, cats) {
            statisticsEntries(tagged, cats).fold(0L) { sum, entry ->
                Math.addExact(sum, entry.amount)
            }
        }
    val totals = remember(filtered, cats) { tagTotals(filtered, cats) }
    Column(Modifier.fillMaxSize()) {
        FeatureHeader("标签统计", back)
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                val colors = MaterialTheme.colorScheme
                val accent = entryAccent(if (type == "EXPENSE") 0 else 1)
                Column(
                    Modifier.fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(accent.copy(.17f), colors.surfaceContainerLow)
                            ),
                            RoundedCornerShape(26.dp),
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconButton({ month = month.minusMonths(1) }) {
                            Icon(Icons.Outlined.ChevronLeft, "上月")
                        }
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            TextButton({ periodOpen = true }) {
                                Text(
                                    "${month.year} 年 ${month.monthValue} 月",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface,
                                )
                                Icon(Icons.Outlined.ExpandMore, null)
                            }
                            if (periodOpen)
                                PeriodPicker(month, "month", { periodOpen = false }) {
                                    month = it.withDayOfMonth(1)
                                    periodOpen = false
                                }
                        }
                        IconButton({ month = month.plusMonths(1) }) {
                            Icon(Icons.Outlined.ChevronRight, "下月")
                        }
                    }
                    ConnectedButtonGroup(
                        listOf("EXPENSE" to "支出", "INCOME" to "收入"),
                        type,
                        {
                            type = it
                            categoryId = 0L
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "已标记${if(type=="EXPENSE")"支出" else "收入"} · $currency",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        displayMoney(summary, currency),
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    Text(
                        "${tagged.size} 笔账单    ·    ${totals.size} 个标签",
                        color = accent,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            item {
                val choices =
                    mapOf("0" to "所有分类") +
                        cats.filter { it.type == type }.associate { it.id.toString() to it.name }
                var menu by remember { mutableIntStateOf(0) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    BoxWithConstraints(Modifier.weight(1f)) {
                        JoinedFilter(
                            "分类",
                            choices[categoryId.toString()] ?: "所有分类",
                            true,
                            menu == 1,
                        ) {
                            menu = 1
                        }
                        if (menu == 1)
                            CategoryDrop(
                                choices,
                                setOf(categoryId.toString()),
                                { menu = 0 },
                                false,
                                width = maxWidth,
                            ) {
                                menu = 0
                                categoryId = it.toLong()
                            }
                    }
                    BoxWithConstraints(Modifier.weight(1f)) {
                        JoinedFilter("币种", currencyLabel(currency), false, menu == 2) { menu = 2 }
                        if (menu == 2)
                            CurrencyPicker(
                                currency,
                                { menu = 0 },
                                codes = codes.ifEmpty { listOf(currency) },
                                width = maxWidth,
                            ) {
                                currency = it
                            }
                    }
                }
            }
            if (totals.isEmpty()) item { Empty("本月暂无带标签的账单") } else item { SettingsHeading("标签排行") }
            items(totals, key = { it.name }) { tag ->
                val tint = entryAccent(if (type == "EXPENSE") 0 else 1)
                var expanded by
                    remember(month, type, categoryId, currency) { mutableStateOf(false) }
                Surface(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Column(
                            Modifier.fillMaxWidth().elasticClickable { expanded = !expanded },
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "# " + tag.name,
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    displayMoney(tag.amount, currency),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Icon(
                                    if (expanded) Icons.Outlined.ExpandLess
                                    else Icons.Outlined.ExpandMore,
                                    null,
                                )
                            }
                            if (!LocalExperience.current.hideAmounts)
                                LinearProgressIndicator(
                                    progress = {
                                        if (summary > 0)
                                            (tag.amount.toFloat() / summary).coerceIn(0f, 1f)
                                        else 0f
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = tint,
                                )
                            Text(
                                "${tag.count} 笔",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (expanded)
                            CompositionLocalProvider(LocalCurrency provides currency) {
                                val matching =
                                    remember(tagged, tag.name) {
                                        tagged.filter { tag.name in TagCatalog.names(it.tags) }
                                    }
                                var limit by remember { mutableIntStateOf(10) }
                                matching.take(limit).forEach { EntryRow(it, cats, null) }
                                if (matching.size > limit)
                                    TextButton({ limit += 10 }) { Text("显示更多") }
                            }
                    }
                }
            }
        }
    }
}

@Composable
private fun JoinedFilter(
    label: String,
    value: String,
    left: Boolean,
    active: Boolean,
    click: () -> Unit,
) {
    val motion = motionAllowed(LocalEffects.current)
    val corner by
        animateDpAsState(
            if (active) 22.dp else 5.dp,
            if (motion) tween(170) else snap(),
            label = "筛选圆角",
        )
    val shape =
        if (left) RoundedCornerShape(22.dp, corner, corner, 22.dp)
        else RoundedCornerShape(corner, 22.dp, 22.dp, corner)
    val colors = MaterialTheme.colorScheme
    val fill by
        androidx.compose.animation.animateColorAsState(
            if (active) colors.secondaryContainer else colors.surfaceContainerHigh,
            if (motion) tween(170) else snap(),
            label = "筛选背景",
        )
    Row(
        Modifier.fillMaxWidth()
            .clip(shape)
            .background(fill)
            .elasticClickable(click)
            .heightIn(min = 58.dp)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
            Text(
                value,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.Outlined.ExpandMore, null, Modifier.size(17.dp))
    }
}
