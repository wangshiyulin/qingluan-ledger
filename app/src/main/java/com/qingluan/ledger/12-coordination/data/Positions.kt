package com.qingluan.ledger

import java.math.*
import java.time.LocalDate

internal data class PositionTotal(
    val assets: BigInteger = BigInteger.ZERO,
    val debt: BigInteger = BigInteger.ZERO,
) {
    val net
        get() = assets - debt

    operator fun plus(other: PositionTotal) =
        PositionTotal(assets + other.assets, debt + other.debt)
}

internal fun walletPositions(
    accounts: List<Movement>,
    totals: Map<String, Long>,
    loans: List<Movement>,
    outstanding: Map<String, Long>,
    main: String,
): Map<String, PositionTotal> {
    val amounts = linkedMapOf<String, PositionTotal>()
    fun include(code: String, value: Long) {
        val n = value.toBigInteger()
        amounts[code] =
            (amounts[code] ?: PositionTotal()) +
                PositionTotal(n.max(BigInteger.ZERO), (-n).max(BigInteger.ZERO))
    }
    for (a in accounts) include(a.currency, totals.getValue(a.uid))
    for (l in loans) {
        val left = outstanding.getValue(l.uid)
        if (left != 0L) include(l.currency, if (l.kind == "lend") left else -left)
    }
    if (amounts.isEmpty()) amounts[main] = PositionTotal()
    return amounts.entries.sortedBy { it.key != main }.associate { it.toPair() }
}

internal data class WalletEstimate(
    val total: PositionTotal,
    val missing: List<String>,
    val date: LocalDate?,
)

internal fun estimateWallet(
    amounts: Map<String, PositionTotal>,
    target: String,
    rates: ExchangeRates?,
): WalletEstimate {
    var total = PositionTotal()
    val missing = mutableListOf<String>()
    var date: LocalDate? = null
    amounts.forEach { (code, position) ->
        if (code == target) total += position
        else {
            val quote =
                if (code in Currencies.digitalCodes || target in Currencies.digitalCodes) null
                else rates?.quote(code, target)
            if (quote == null) missing += code
            else {
                fun convert(value: BigInteger) =
                    value
                        .toBigDecimal(Currencies.get(code).digits)
                        .multiply(quote.ratio)
                        .movePointRight(Currencies.get(target).digits)
                        .setScale(0, RoundingMode.HALF_UP)
                        .toBigIntegerExact()
                total += PositionTotal(convert(position.assets), convert(position.debt))
                date = minOf(date ?: quote.date, quote.date)
            }
        }
    }
    return WalletEstimate(total, missing, date)
}
