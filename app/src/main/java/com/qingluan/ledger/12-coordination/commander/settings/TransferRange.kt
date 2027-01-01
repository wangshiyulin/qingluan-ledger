package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import java.time.LocalDate

@Composable
internal fun RangeControls(
    scope: String,
    changeScope: (String) -> Unit,
    from: LocalDate,
    to: LocalDate,
    changeFrom: (LocalDate) -> Unit,
    changeTo: (LocalDate) -> Unit,
    type: String,
    changeType: (String) -> Unit,
    currency: String,
    changeCurrency: (String) -> Unit,
    codes: List<String>,
    allowCurrent: Boolean,
) {
    val choices = linkedMapOf("all" to "全部", "dates" to "指定日期")
    if (allowCurrent) choices["current"] = "当前明细筛选"
    ConfigChoice("范围", scope, choices, update = changeScope)
    if (scope == "dates")
        Row(Modifier.fillMaxWidth()) {
            DateButton(from, changeFrom)
            DateButton(to, changeTo)
        }
    ConfigChoice(
        "收支",
        type,
        linkedMapOf("all" to "收入和支出", "EXPENSE" to "支出", "INCOME" to "收入"),
        update = changeType,
    )
    CurrencyField(currency, true, codes, changeCurrency)
}
