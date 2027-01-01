package com.qingluan.ledger

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

internal fun calculateAmount(expression: String, currency: String): String? = runCatching {
    require(
        expression.length in 1..90 &&
            Regex("""[0-9]+(?:\.[0-9]+)?(?:[+*/-][0-9]+(?:\.[0-9]+)?)*""").matches(expression)
    )
    val numbers = expression.split('+', '-', '*', '/').map { it.toBigDecimal() }
    var total = BigDecimal.ZERO
    var term = numbers.first()
    expression
        .filter { it in "+-*/" }
        .forEachIndexed { i, op ->
            val n = numbers[i + 1]
            when (op) {
                '*' -> term *= n
                '/' -> term = term.divide(n, MathContext.DECIMAL128)
                else -> {
                    total += term
                    term = if (op == '-') -n else n
                }
            }
        }
    (total + term)
        .setScale(Currencies.get(currency).digits, RoundingMode.HALF_UP)
        .toPlainString()
        .also { require(Money.parse(it, currency) != null) }
}
    .getOrNull()
