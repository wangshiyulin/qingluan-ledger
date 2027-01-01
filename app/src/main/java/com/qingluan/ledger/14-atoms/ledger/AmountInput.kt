package com.qingluan.ledger

/** Null rejects a key without consuming the editor's replace-on-first-input state. */
internal fun amountAfterKey(current: String, key: String, replace: Boolean, digits: Int): String? {
    if (key == "⌫") return current.dropLast(1)
    val base = if (replace) "" else current
    val next = if (key == "." && base.isEmpty()) "0." else base + key
    if (next.length !in 1..22) return null
    val point = next.indexOf('.')
    if (point >= 0 && (digits == 0 || point == 0 || next.lastIndex - point > digits)) return null
    return next.takeIf { it.indices.all { i -> i == point || it[i] in '0'..'9' } }
}

internal fun expressionAfterKey(
    current: String,
    key: String,
    replace: Boolean,
    digits: Int,
): String? {
    if (key == "⌫") return current.dropLast(1)
    if (key == "+" || key == "-") {
        if (current.isEmpty()) return null
        return (current.trimEnd('+', '-', '.') + key).takeIf { it.length <= 90 }
    }
    val input = if (replace) "" else current
    val start = input.indexOfLast { it == '+' || it == '-' } + 1
    val part = amountAfterKey(input.substring(start), key, false, digits) ?: return null
    return (input.take(start) + part).takeIf { it.length <= 90 }
}
