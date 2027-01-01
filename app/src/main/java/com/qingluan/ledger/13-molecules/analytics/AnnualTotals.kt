package com.qingluan.ledger

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import java.time.LocalDate
import java.time.ZoneId

internal data class AnnualMonth(val month: Int, val income: Long, val expense: Long)

internal data class AnnualReportData(
    val year: Int,
    val currency: String,
    val total: Totals,
    val count: Int,
    val days: Int,
    val months: List<AnnualMonth>,
    val categories: List<Pair<Long, Long>>,
    val largest: List<Entry>,
) {
    val peakMonth
        get() = months.maxByOrNull { it.expense }?.takeIf { it.expense > 0 }
}

/** Filter year and currency before aggregation; one date conversion per included currency row. */
internal fun annualReport(
    rows: List<Entry>,
    year: Int,
    code: String,
    zone: ZoneId = ZoneId.systemDefault(),
    categories: List<Category> = emptyList(),
): AnnualReportData {
    require(year in 1900..2200 && Currencies.contains(code))
    val income = LongArray(12)
    val expense = LongArray(12)
    val categoryTotals = mutableMapOf<Long, Long>()
    val included = statisticsEntries(rows, categories).toHashSet()
    val statsEntries = mutableListOf<Entry>()
    val days = mutableSetOf<LocalDate>()
    val entries = mutableListOf<Entry>()
    for (entry in rows) {
        if (entry.currencyCode != code) continue
        val date = java.time.Instant.ofEpochMilli(entry.occurredAt).atZone(zone).toLocalDate()
        if (date.year != year) continue
        entries += entry
        days += date
        if (entry !in included) continue
        statsEntries += entry
        val month = date.monthValue - 1
        if (entry.type == "INCOME") income[month] = Math.addExact(income[month], entry.amount)
        else if (entry.type == "EXPENSE") {
            expense[month] = Math.addExact(expense[month], entry.amount)
            categoryTotals[entry.categoryId] =
                Math.addExact(categoryTotals[entry.categoryId] ?: 0, entry.amount)
        }
    }
    return AnnualReportData(
        year,
        code,
        totals(statsEntries),
        entries.size,
        days.size,
        (0..11).map { AnnualMonth(it + 1, income[it], expense[it]) },
        categoryTotals.entries.sortedByDescending { it.value }.map { it.key to it.value },
        statsEntries.filter { it.type == "EXPENSE" }.sortedByDescending { it.amount }.take(5),
    )
}
