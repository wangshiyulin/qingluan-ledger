package com.qingluan.ledger

import java.math.BigInteger
import java.time.LocalDate

/** Conservative cash requirement for upcoming scheduled debits, excluding expected income. */
internal fun firstShortfall(
    account: Movement,
    balance: Long,
    today: LocalDate,
    rules: List<RecurringBill>,
    plans: List<InstallmentPlan>,
): LocalDate? {
    if (!account.trackBalance || account.closed) return null
    val end = today.plusDays(29)
    val debits = sortedMapOf<LocalDate, BigInteger>()
    fun add(date: LocalDate, cost: Long) {
        debits[date] = (debits[date] ?: BigInteger.ZERO) + cost.toBigInteger()
    }
    for (rule in rules) {
        if (
            !rule.enabled ||
                rule.type != "EXPENSE" ||
                rule.accountId != account.uid ||
                rule.currencyCode != account.currency
        )
            continue
        var current = rule
        while (true) {
            val day = LocalDate.parse(current.nextDate)
            if (day < today || day > end) break
            add(day, current.amount)
            val next = runCatching { nextRecurringDate(current) }.getOrNull() ?: break
            if (next <= day) break
            current = current.copy(nextDate = next.toString())
        }
    }
    for (plan in plans) {
        if (!plan.enabled || plan.accountId != account.uid || plan.currencyCode != account.currency)
            continue
        var current = plan
        while (current.paidTerms < current.terms) {
            val day = LocalDate.parse(current.nextDate)
            if (day < today || day > end) break
            add(day, installmentTermAmount(current))
            if (current.paidTerms + 1 == current.terms) break
            current =
                current.copy(
                    paidTerms = current.paidTerms + 1,
                    nextDate = nextInstallmentDate(current).toString(),
                )
        }
    }
    var available = balance.toBigInteger()
    for ((date, cost) in debits) {
        available -= cost
        if (available.signum() < 0) return date
    }
    return null
}
