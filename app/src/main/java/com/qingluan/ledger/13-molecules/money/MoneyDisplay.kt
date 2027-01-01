package com.qingluan.ledger

fun visibleMoney(amount: Long, code: String = "CNY", hidden: Boolean) =
    if (hidden) "••••" else Money.text(amount, code)

@androidx.compose.runtime.Composable
fun displayMoney(amount: Long, code: String = "CNY") =
    visibleMoney(amount, code, LocalExperience.current.hideAmounts)
