package com.qingluan.ledger

import java.time.*

internal fun dateOptions(d: LocalDate): Map<String, Pair<LocalDate, LocalDate>> {
    val start = d.withDayOfMonth(1)
    return linkedMapOf(
        "近7天" to (d.minusDays(6) to d),
        "近30天" to (d.minusDays(29) to d),
        "本月" to (start to d),
        "上月" to (start.minusMonths(1) to start.minusDays(1)),
        "本季度" to (start.minusMonths((d.monthValue - 1L) % 3) to d),
        "今年" to (d.withDayOfYear(1) to d),
    )
}

internal fun summarizeBills(
    rows: List<Entry>,
    cats: List<Category>,
    hidden: Boolean,
    full: Boolean = false,
): String =
    statisticsEntries(rows, cats)
        .groupBy { it.currencyCode }
        .map { (code, items) ->
            val t = totals(items)
            fun money(n: Long) = visibleMoney(n, code, hidden)
            (if (code == "CNY") "¥ " else "$code ") +
                listOfNotNull(
                        if (full || t.income > 0) "收 " + money(t.income) else null,
                        if (full || t.expense > 0) "支 " + money(t.expense) else null,
                        if (full) "余 " + money(t.balance) else null,
                    )
                    .joinToString("  ")
        }
        .joinToString("\n")

internal fun copyBudgets(
    rules: List<BudgetRule>,
    month: LocalDate,
    overwrite: Boolean,
): List<BudgetRule> {
    val current = YearMonth.from(month).toString()
    val existing = rules.filter { it.month == current }.map { it.scopeKey }.toSet()
    val copy =
        effectiveBudgetRules(rules, month.minusMonths(1))
            .filter { overwrite || it.scopeKey !in existing }
            .map { it.copy(month = current) }
    return rules.filterNot { old -> copy.any { it.key == old.key } } + copy
}
