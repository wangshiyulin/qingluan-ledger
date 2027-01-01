package com.qingluan.ledger

import java.math.BigInteger
import java.time.*

internal data class CardStatus(
    val cutoff: LocalDate,
    val due: LocalDate,
    val billed: BigInteger,
    val unpaid: BigInteger,
    val pending: BigInteger,
    val minimum: BigInteger,
)

internal fun cardStatus(
    a: Movement,
    rule: CardCycle,
    today: LocalDate,
    flows: List<Posting>,
): CardStatus {
    fun YearMonth.on(n: Int) = atDay(minOf(n, lengthOfMonth()))
    val month = YearMonth.from(today)
    val cycle = if (month.on(rule.close) > today) month.minusMonths(1) else month
    val cutoff = cycle.on(rule.close)
    val due = cycle.on(rule.due).takeIf { it > cutoff } ?: cycle.plusMonths(1).on(rule.due)
    var ending = a.amount.toBigInteger()
    var payments = BigInteger.ZERO
    var purchases = BigInteger.ZERO
    for (p in flows) if (p.affects(a)) {
        val date = p.localDay()
        if (date <= cutoff) ending += p.delta.toBigInteger()
        else if (date <= today) {
            if (p.delta > 0) payments += p.delta.toBigInteger()
            else purchases -= p.delta.toBigInteger()
        }
    }
    val billed = (-ending).max(BigInteger.ZERO)
    val unpaid = (billed - payments).max(BigInteger.ZERO)
    val pending = (purchases - ending - payments - unpaid).max(BigInteger.ZERO)
    val minimum = (rule.minimum.toBigInteger() - payments).max(BigInteger.ZERO).min(unpaid)
    return CardStatus(cutoff, due, billed, unpaid, pending, minimum)
}

internal fun cardDues(
    accounts: List<Movement>,
    cycles: List<CardCycle>,
    today: LocalDate,
    flows: List<Posting>,
) = accounts.mapNotNull { a ->
    if (a.closed || a.accountType != "信用卡") return@mapNotNull null
    val cycle = cycles.find { it.account == a.uid } ?: return@mapNotNull null
    val status = cardStatus(a, cycle, today, flows)
    if (status.unpaid.signum() == 0) null else Triple(status.due.toString(), a.name, "信用卡账期")
}
