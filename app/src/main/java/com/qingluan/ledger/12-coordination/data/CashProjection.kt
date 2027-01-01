package com.qingluan.ledger

import java.math.BigInteger
import java.time.*

internal data class PlannedFlow(val day: LocalDate, val title: String, val delta: BigInteger)

internal fun plannedFlows(
    today: LocalDate,
    days: Int,
    code: String,
    rules: List<RecurringBill>,
    plans: List<InstallmentPlan>,
    records: List<Movement>,
    cards: List<CardCycle>,
    flows: List<Posting>,
): List<PlannedFlow> {
    val end = today.plusDays(days.toLong())
    val events = mutableListOf<PlannedFlow>()
    fun add(day: LocalDate, title: String, amount: BigInteger) {
        if (day < end && amount.signum() != 0)
            events +=
                PlannedFlow(maxOf(day, today), if (day < today) "逾期 · $title" else title, amount)
    }
    val credit = records.filter {
        it.kind == "account" && !it.closed && it.currency == code && it.accountType == "信用卡"
    }
    val creditIds = credit.mapTo(hashSetOf()) { it.uid }
    for (r in rules) if (r.enabled && r.currencyCode == code && r.accountId !in creditIds) {
        val amount =
            r.amount.toBigInteger() *
                if (r.type == "EXPENSE") (-1).toBigInteger() else BigInteger.ONE
        val next = LocalDate.parse(r.nextDate)
        if (next < today) add(next, r.name, amount)
        for (date in scheduledDates(r, today, end)) add(date, r.name, amount)
    }
    for (p in plans) if (p.enabled && p.currencyCode == code && p.accountId !in creditIds) {
        var plan = p
        while (plan.paidTerms < plan.terms && LocalDate.parse(plan.nextDate) < end) {
            add(LocalDate.parse(plan.nextDate), p.name, -installmentTermAmount(plan).toBigInteger())
            if (plan.paidTerms + 1 == plan.terms) break
            val next = runCatching { nextInstallmentDate(plan) }.getOrNull() ?: break
            plan = plan.copy(nextDate = next.toString(), paidTerms = plan.paidTerms + 1)
        }
    }
    val paid =
        records
            .filter { it.kind == "repay" }
            .groupBy { it.parent }
            .mapValues { it.value.sumOf { it.amount } }
    for (l in records) if (
        l.currency == code && l.kind in listOf("lend", "borrow") && l.due.isNotBlank()
    ) {
        val left = l.amount - (paid[l.uid] ?: 0L)
        add(LocalDate.parse(l.due), l.name, (if (l.kind == "lend") left else -left).toBigInteger())
    }
    for (a in credit) {
        val cycle = cards.find { it.account == a.uid } ?: continue
        val status = cardStatus(a, cycle, today, flows)
        add(status.due, a.name + " · 信用卡还款", -status.unpaid)
    }
    return events.sortedBy { it.day }
}

internal data class Projection(
    val date: LocalDate,
    val closing: BigInteger,
    val items: List<PlannedFlow>,
)

internal fun cashProjection(
    start: BigInteger,
    events: List<PlannedFlow>,
    today: LocalDate,
    days: Int,
): List<Projection> {
    val grouped = events.groupBy { it.day }
    var balance = start
    return List(days) { i ->
        val day = today.plusDays(i.toLong())
        val items = grouped[day].orEmpty()
        balance += items.sumOf { it.delta }
        Projection(day, balance, items)
    }
}
