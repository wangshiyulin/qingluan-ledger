package com.qingluan.ledger

import androidx.room.*
import java.math.BigDecimal
import java.time.*

data class Totals(val income: Long, val expense: Long) {
    val balance
        get() = income - expense
}

/** Category settings apply to historical amounts; missing categories retain their bills. */
fun statisticsEntries(rows: List<Entry>, categories: List<Category>): List<Entry> {
    val excluded =
        categories.filter { it.type == "EXPENSE" && it.excludeStats }.mapTo(hashSetOf()) { it.id }
    if (excluded.isEmpty()) return rows
    return rows.filter { it.type != "EXPENSE" || it.categoryId !in excluded }
}

fun totals(rows: List<Entry>, categories: List<Category>): Totals =
    totals(statisticsEntries(rows, categories))

fun totals(rows: List<Entry>): Totals {
    var code: String? = null
    var income = 0L
    var expense = 0L
    for (row in rows) {
        require(code == null || code == row.currencyCode) { "不同币种不能合计" }
        code = row.currencyCode
        if (row.type == "INCOME") income = Math.addExact(income, row.amount)
        else if (row.type == "EXPENSE") expense = Math.addExact(expense, row.amount)
    }
    return Totals(income, expense)
}

fun dailyMean(cents: Long, days: Long): Long =
    BigDecimal.valueOf(cents)
        .divide(BigDecimal.valueOf(days.coerceAtLeast(1)), 0, java.math.RoundingMode.HALF_UP)
        .longValueExact()

fun trendBuckets(
    rows: List<Entry>,
    span: DateSpan,
    balance: Boolean = false,
): List<Pair<LocalDate, Long>> {
    fun bucketTotal(entries: List<Entry>) =
        if (balance) totals(entries).balance
        else entries.fold(0L) { sum, entry -> Math.addExact(sum, entry.amount) }
    val filtered = rows.filter { span.contains(it) }
    require(filtered.map { it.currencyCode }.distinct().size <= 1) { "不同币种不能合计" }
    if (span.days > 36600) {
        val step = (span.days + 119) / 120
        val sums =
            filtered
                .groupBy {
                    java.time.temporal.ChronoUnit.DAYS.between(span.start, it.date()) / step
                }
                .mapValues { (_, list) -> bucketTotal(list) }
        return generateSequence(0L) { it + 1 }
            .takeWhile { it * step < span.days }
            .map { span.start.plusDays(it * step) to (sums[it] ?: 0L) }
            .toList()
    }
    val monthly = span.unit == "year" || span.days > 90
    val sums =
        filtered
            .groupBy { if (monthly) it.date().withDayOfMonth(1) else it.date() }
            .mapValues { (_, list) -> bucketTotal(list) }
    val start = if (monthly) span.start.withDayOfMonth(1) else span.start
    return generateSequence(start) { if (monthly) it.plusMonths(1) else it.plusDays(1) }
        .takeWhile { it < span.end }
        .map { it to (sums[it] ?: 0L) }
        .toList()
}

fun visibleTrendSpan(span: DateSpan, today: LocalDate): DateSpan {
    val end = minOf(span.end, today.plusDays(1))
    return DateSpan(span.start, maxOf(span.start, end), span.unit)
}

/** Empty periods still have a CNY zero summary. Never add different currencies together. */
fun currencyGroups(rows: List<Entry>, emptyCurrency: String = "CNY"): Map<String, List<Entry>> =
    if (rows.isEmpty()) linkedMapOf(emptyCurrency to emptyList())
    else rows.groupBy { it.currencyCode }.toSortedMap()

data class ProfileStats(val days: Int, val count: Int, val balances: Map<String, Long>)

fun profileStats(rows: List<Entry>, categories: List<Category> = emptyList()) =
    ProfileStats(
        rows.map { it.date() }.distinct().size,
        rows.size,
        currencyGroups(rows).mapValues { (_, entries) -> totals(entries, categories).balance },
    )

/** A recorded day is a local date with at least one bill; multiple bills count once. */
fun recordedDayMean(amount: Long, rows: List<Entry>): Long =
    dailyMean(amount, rows.map { it.date() }.distinct().size.toLong())
