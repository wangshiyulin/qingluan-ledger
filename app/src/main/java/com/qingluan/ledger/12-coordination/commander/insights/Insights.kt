package com.qingluan.ledger

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import java.time.*

val insightTypeNames = linkedMapOf("EXPENSE" to "支出", "INCOME" to "收入", "BALANCE" to "结余")

private data class InsightRanking(
    val type: String,
    val total: Long,
    val values: List<Pair<Long, Long>>,
)

private data class InsightSummary(
    val rows: List<Entry>,
    val total: Long,
    val points: List<Pair<LocalDate, Long>>,
    val rankings: List<InsightRanking>,
)

@Composable
fun Insights(
    rows: List<Entry>,
    cats: List<Category>,
    persist: (String, Any) -> Unit = { _, _ -> },
    openAnnual: (Int) -> Unit = {},
    rules: List<BudgetRule> = emptyList(),
    openBudget: (LocalDate) -> Unit = {},
    add: (LocalDate) -> Unit,
) {
    val prefs = LocalExperience.current
    fun savePref(key: String, value: Any) {
        if (prefs.rememberStats) persist(key, value)
    }
    val effects = LocalEffects.current
    val feedback = rememberAppFeedback()
    var date by rememberSaveable {
        mutableStateOf(
            if (prefs.rememberStats && prefs.statDate.isNotBlank()) LocalDate.parse(prefs.statDate)
            else LocalDate.now()
        )
    }
    var unit by rememberSaveable {
        mutableStateOf(if (prefs.statUnit == "year") "year" else "month")
    }
    var type by rememberSaveable { mutableStateOf(prefs.statType) }
    var detail by remember { mutableStateOf<Pair<Category, String>?>(null) }
    var day by rememberSaveable { mutableStateOf<Pair<LocalDate, String>?>(null) }

    var pie by rememberSaveable { mutableStateOf(prefs.statPie) }
    var typeMenu by remember { mutableStateOf(false) }
    var monthly by remember { mutableStateOf(false) }
    if (monthly) Monthly(rows, cats, date, rules) { monthly = false }
    var more by remember { mutableStateOf(false) }
    var dateOpen by remember { mutableStateOf(false) }
    val zone = ZoneId.systemDefault()
    val categoryIndex = remember(cats) { cats.associateBy { it.id } }
    val range =
        remember(date, unit) { if (unit == "year") DateSpan.year(date) else DateSpan.month(date) }
    fun navigate(next: LocalDate, nextUnit: String = unit) {
        if (next.year !in 1900..2200) return
        day = null
        date = next
        savePref("statDate", next.toString())
        if (unit != nextUnit) {
            unit = nextUnit
            savePref("statUnit", unit)
        }
    }
    val current = remember(rows, range) { rows.filter { range.contains(it) } }
    val statsRows = remember(current, cats) { statisticsEntries(current, cats) }
    val defaultCurrency = LocalMainCurrency.current
    val groupedRows = remember(rows, defaultCurrency) { currencyGroups(rows, defaultCurrency) }
    val groupedCurrent = remember(statsRows) { statsRows.groupBy { it.currencyCode } }
    val today = LocalDate.now()
    val summaries =
        remember(groupedCurrent, range, today, type, zone) {
            groupedCurrent.mapValues { (_, periodRows) ->
                val typed = periodRows.filter { type == "BALANCE" || it.type == type }
                val rankings =
                    (if (type == "BALANCE") listOf("INCOME", "EXPENSE") else listOf(type)).map {
                        rankType ->
                        val ranked =
                            typed
                                .asSequence()
                                .filter { it.type == rankType }
                                .groupingBy { it.categoryId }
                                .fold(0L) { sum, row -> sum + row.amount }
                                .toList()
                                .sortedByDescending { it.second }
                        InsightRanking(rankType, ranked.sumOf { it.second }, ranked)
                    }
                InsightSummary(
                    typed,
                    if (type == "BALANCE") totals(typed).balance else typed.sumOf { it.amount },
                    trendBuckets(
                        typed,
                        visibleTrendSpan(range, today),
                        balance = type == "BALANCE",
                    ),
                    rankings,
                )
            }
        }
    val elapsed =
        if (!today.isBefore(range.start) && today < range.end)
            java.time.temporal.ChronoUnit.DAYS.between(range.start, today) + 1
        else range.days
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 20.dp + LocalDockInset.current,
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "统计",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                )
                Box {
                    TextButton(
                        onClick = {
                            feedback()
                            dateOpen = true
                        },
                        colors = transparentButtonColors(),
                        contentPadding = PaddingValues(4.dp),
                    ) {
                        Text(
                            when (unit) {
                                "year" -> date.year.toString()

                                else ->
                                    date.format(
                                        java.time.format.DateTimeFormatter.ofPattern("yyyy-MM")
                                    )
                            }
                        )
                        Icon(Icons.Outlined.ArrowDropDown, null)
                    }
                    if (dateOpen)
                        PeriodPicker(date, unit, { dateOpen = false }) {
                            navigate(it)
                            dateOpen = false
                        }
                }
                Box {
                    TextButton(
                        onClick = {
                            feedback()
                            typeMenu = true
                        },
                        modifier = Modifier.testTag("insight-type"),
                        contentPadding = PaddingValues(4.dp),
                        colors = transparentButtonColors(),
                    ) {
                        Text(insightTypeNames.getValue(type))
                        Icon(Icons.Outlined.ArrowDropDown, null)
                    }
                    OptionMenu(typeMenu, insightTypeNames, type, { typeMenu = false }) { key ->
                        if (type != key) {
                            feedback()
                            type = key
                            savePref("statType", key)
                        }
                    }
                }
                Box {
                    IconButton(onClick = { more = true }) { Icon(Icons.Outlined.MoreHoriz, "更多") }
                    OptionMenu(
                        more,
                        listOf("月度报告", "年度报告").associateWith { it },
                        null,
                        { more = false },
                    ) { label ->
                        when (label) {
                            "月度报告" -> monthly = true
                            else -> openAnnual(date.year)
                        }
                    }
                }
            }
        }
        groupedRows.forEach { (currency, _) ->
            val summary = summaries[currency]
            val typed = summary?.rows.orEmpty()
            val total = summary?.total ?: 0L
            val points = summary?.points.orEmpty()
            currencyItem(currency) {
                val figures =
                    remember(groupedCurrent, currency) {
                        totals(groupedCurrent[currency].orEmpty())
                    }
                val annual = unit == "year"
                val average =
                    dailyMean(
                        total,
                        if (annual) {
                            if (date.year == today.year) today.monthValue.toLong() else 12L
                        } else elapsed,
                    )
                val extras =
                    listOf("支出" to figures.expense, "收入" to figures.income, "结余" to figures.balance)
                        .filterNot { it.first == insightTypeNames[type] } +
                        ((if (annual) "月均" else "日均") to average)
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${typed.size} 笔  ·  ${insightTypeNames.getValue(type)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "${currencyPrefix(currency)} ${displayMoney(total,currency)}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            )
                        }
                        ConnectedButtonGroup(
                            options = listOf("month" to "月", "year" to "年"),
                            selected = unit,
                            onSelected = { navigate(date, it) },
                            modifier = Modifier.width(111.dp),
                            tagPrefix =
                                if (currency == groupedRows.keys.first()) "insight-period-"
                                else "period-$currency-",
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        extras.forEach { (label, value) ->
                            Column(Modifier.weight(1f)) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    displayMoney(value, currency),
                                    color =
                                        when (label) {
                                            "收入" -> entryAccent(1)
                                            "支出" -> entryAccent(0)
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                        }
                    }
                    InsightCalendarCard(
                        date,
                        currency,
                        typed,
                        type,
                        annual,
                        { step ->
                            navigate(if (annual) date.plusYears(step) else date.plusMonths(step))
                        },
                        selectedDay = day?.takeIf { it.second == currency }?.first,
                    ) { chosen ->
                        if (annual) navigate(chosen, "month")
                        else day = if (day == (chosen to currency)) null else chosen to currency
                    }
                }
            }
            if (unit == "month" && currency == groupedRows.keys.first())
                item("monthly-budget") {
                    val active =
                        remember(rules, date, defaultCurrency) {
                            effectiveBudgetRules(rules, date)
                                .sortedWith(
                                    compareBy<BudgetRule> { it.currency != defaultCurrency }
                                        .thenBy { it.categoryId != 0L }
                                )
                        }
                    val usage = remember(statsRows) { budgetUsage(statsRows) }
                    if (active.isEmpty()) ProgressTile("月度预算", "设置预算", null) { openBudget(date) }
                    else
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(active) { rule ->
                                val used = usage[rule.scopeKey] ?: 0L
                                val left = rule.limit - used
                                val progress = used.toFloat() / rule.limit
                                val label =
                                    if (rule.categoryId == 0L) "月度预算"
                                    else (categoryIndex[rule.categoryId]?.name ?: "分类") + "预算"
                                Box(
                                    Modifier.fillParentMaxWidth(if (active.size == 1) 1f else .87f)
                                ) {
                                    ProgressTile(
                                        label,
                                        (if (left < 0) "超出 " else "剩余 ") +
                                            cash(kotlin.math.abs(left), rule.currency),
                                        progress,
                                    ) {
                                        openBudget(date)
                                    }
                                }
                            }
                        }
                }
            val chosenDay = day?.takeIf { it.second == currency && unit == "month" }?.first
            if (chosenDay != null) {
                val daily = typed.filter { it.date() == chosenDay }
                currencyItem(currency) {
                    val motion = motionAllowed(LocalEffects.current)
                    androidx.compose.animation.Crossfade(
                        chosenDay,
                        animationSpec =
                            androidx.compose.animation.core.tween(if (motion) 180 else 0),
                        label = "当日明细",
                    ) { shown ->
                        DayBreakdown(
                            shown,
                            if (shown == chosenDay) daily else typed.filter { it.date() == shown },
                            type,
                            { add(shown) },
                            { day = null },
                        )
                    }
                }
            }
            if (typed.isNotEmpty())
                currencyItem(currency) {
                    Comparison(rows, cats, currency, type, date, unit == "year", total)
                }
            if (typed.isEmpty()) {
                if (chosenDay == null) currencyItem(currency) { Empty("暂无数据") }
            } else {
                currencyItem(currency) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Crossfade(
                            points,
                            animationSpec =
                                androidx.compose.animation.core.tween(
                                    if (motionAllowed(effects)) 100 else 0
                                ),
                            label = "趋势切换",
                        ) { series ->
                            Trend(
                                series.map { it.second },
                                series.map {
                                    if (range.days > 90)
                                        it.first.format(
                                            java.time.format.DateTimeFormatter.ofPattern("yy-MM")
                                        )
                                    else it.first.dayOfMonth.toString()
                                },
                                color =
                                    entryAccent(
                                        when (type) {
                                            "EXPENSE" -> 0
                                            "INCOME" -> 1
                                            else -> 2
                                        }
                                    ),
                            )
                        }
                    }
                }
                summary?.rankings.orEmpty().forEach { ranking ->
                    val rankType = ranking.type
                    val rankTotal = ranking.total
                    val ranked = ranking.values
                    if (ranked.isNotEmpty()) {
                        currencyItem(currency) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (type == "BALANCE")
                                        "${insightTypeNames.getValue(rankType)}分类"
                                    else "分类排行",
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                IconButton(
                                    onClick = {
                                        pie = !pie
                                        savePref("statPie", pie)
                                    }
                                ) {
                                    Icon(
                                        if (pie) Icons.AutoMirrored.Outlined.FormatListBulleted
                                        else Icons.Outlined.PieChart,
                                        if (pie) "分类列表" else "分类占比",
                                    )
                                }
                            }
                            if (pie)
                                Pie(
                                    ranked.map { it.second },
                                    ranked.map { id -> categoryIndex[id.first]?.name ?: "分类" },
                                ) { index ->
                                    detail =
                                        categoryIndex[ranked[index].first]?.let { it to currency }
                                }
                        }
                        if (!pie)
                            ranked.forEach { (id, value) ->
                                currencyItem(currency) {
                                    val c = categoryIndex[id]
                                    val categoryColor =
                                        categoryTones(
                                                c?.colorKey ?: "auto",
                                                MaterialTheme.colorScheme,
                                                LocalDarkAppearance.current,
                                            )
                                            .onContainer
                                    Surface(
                                        onClick =
                                            feedbackClick { detail = c?.let { it to currency } },
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    ) {
                                        Row(
                                            Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(13.dp),
                                                color = categoryColor.copy(.12f),
                                                contentColor = categoryColor,
                                            ) {
                                                Icon(
                                                    icon(c?.iconKey ?: "circle"),
                                                    null,
                                                    Modifier.padding(10.dp).size(20.dp),
                                                )
                                            }
                                            Column(Modifier.weight(1f)) {
                                                Row(Modifier.fillMaxWidth()) {
                                                    Text(
                                                        c?.name ?: "分类",
                                                        Modifier.weight(1f),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        maxLines = 1,
                                                        overflow =
                                                            androidx.compose.ui.text.style
                                                                .TextOverflow
                                                                .Ellipsis,
                                                    )
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(
                                                        displayMoney(value, currency),
                                                        style = MaterialTheme.typography.titleSmall,
                                                    )
                                                }
                                                Text(
                                                    "%.1f%%"
                                                        .format(value.toDouble() / rankTotal * 100),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color =
                                                        MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                LinearProgressIndicator(
                                                    progress = { value.toFloat() / rankTotal },
                                                    modifier = Modifier.fillMaxWidth().height(3.dp),
                                                    color = categoryColor,
                                                    trackColor =
                                                        MaterialTheme.colorScheme
                                                            .surfaceContainerHighest,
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
    }

    detail?.let { (c, code) ->
        GlassAlertDialog(
            onDismissRequest = { detail = null },
            title = { Text(c.name) },
            text = {
                LazyColumn {
                    items(current.filter { it.currencyCode == code && it.categoryId == c.id }) {
                        EntryRow(it, cats) {
                            if (unit == "year") navigate(it.date(), "month")
                            day = it.date() to code
                            detail = null
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { detail = null }) { Text("关闭") } },
        )
    }
}

private fun LazyListScope.currencyItem(code: String, content: @Composable () -> Unit) {
    item { CompositionLocalProvider(LocalCurrency provides code, content = content) }
}

@Composable
private fun DayBreakdown(
    day: LocalDate,
    bills: List<Entry>,
    type: String,
    add: () -> Unit,
    close: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val display = LocalExperience.current
    val currency = LocalCurrency.current
    val sum = remember(bills) { totals(bills) }
    val total =
        when (type) {
            "EXPENSE" -> sum.expense
            "INCOME" -> sum.income
            else -> sum.balance
        }
    val tint =
        when (type) {
            "EXPENSE" -> entryAccent(0)
            "INCOME" -> entryAccent(1)
            else -> colors.primary
        }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().testTag("day-breakdown"),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${day.monthValue}月${day.dayOfMonth}日 · ${bills.size} 笔",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (bills.isEmpty())
                        Text(
                            "当天暂无记录",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                        )
                    else
                        Text(
                            insightTypeNames[type] +
                                "  " +
                                currencyPrefix(currency) +
                                displayMoney(total, currency),
                            style = MaterialTheme.typography.labelLarge,
                            color = tint,
                        )
                }
                IconButton(add) { Icon(Icons.Outlined.Add, "记一笔", tint = colors.primary) }
                IconButton(close) { Icon(Icons.Outlined.KeyboardArrowUp, "收起") }
            }
            if (bills.isNotEmpty()) {
                HorizontalDivider(
                    Modifier.padding(vertical = 4.dp),
                    color = colors.outlineVariant.copy(.5f),
                )
                key(day, currency, type) {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 240.dp)) {
                        items(bills, key = { it.id }) { bill ->
                            val category = LocalCategoryIndex.current[bill.categoryId]
                            val tones =
                                categoryTones(
                                    category?.colorKey ?: "auto",
                                    colors,
                                    LocalDarkAppearance.current,
                                )
                            val subtitle = entrySubtitle(bill, display)
                            val income = bill.type == "INCOME"
                            val amount =
                                (if (income) "+" else "−") + displayMoney(bill.amount, currency)
                            val large =
                                androidx.compose.ui.platform.LocalDensity.current.fontScale *
                                    LocalAppearance.current.scale >= 1.35f || amount.length > 15
                            Column(
                                Modifier.fillMaxWidth()
                                    .testTag("bill-row-${bill.id}")
                                    .padding(vertical = 5.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                                ) {
                                    Icon(
                                        icon(category?.iconKey ?: "circle"),
                                        null,
                                        Modifier.size(19.dp),
                                        tint = tones.onContainer,
                                    )
                                    Text(
                                        category?.name ?: "分类",
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow =
                                            androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 86.dp),
                                    )
                                    Text(
                                        subtitle,
                                        Modifier.weight(1f),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow =
                                            androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    )
                                    if (!large)
                                        Text(
                                            amount,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = entryAccent(if (income) 1 else 0),
                                        )
                                }
                                if (large)
                                    Text(
                                        amount,
                                        Modifier.align(Alignment.End),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = entryAccent(if (income) 1 else 0),
                                    )
                            }
                        }
                    }
                }
            }
        }
    }
}
