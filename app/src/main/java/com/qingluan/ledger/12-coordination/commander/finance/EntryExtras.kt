package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.dp

@Composable
fun CalculatorDialog(initial: String, code: String, close: () -> Unit, result: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    val answer = calculateAmount(value, code)
    GlassAlertDialog(
        onDismissRequest = close,
        title = { Text("金额计算") },
        text = {
            Column {
                OutlinedTextField(
                    value,
                    { value = it.filter { c -> c in "0123456789+-*/." }.take(90) },
                    singleLine = true,
                )
                Text(
                    answer?.let { "= $it" } ?: "请输入有效算式",
                    Modifier.padding(8.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
                listOf("789/", "456*", "123-", ".0⌫+").forEach { line ->
                    Row {
                        line.forEach { c ->
                            TextButton(
                                onClick = {
                                    value =
                                        if (c == '⌫') value.dropLast(1) else (value + c).take(90)
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(c.toString())
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = answer != null, onClick = { answer?.let(result) }) { Text("使用结果") }
        },
        dismissButton = { TextButton(onClick = close) { Text("取消") } },
    )
}

@Composable
fun EntryActions(vm: LedgerViewModel, e: Entry, repeatBill: () -> Unit) {
    val journal by vm.journal.collectAsState()
    val id = entrySyncId(e)
    val related = journal.filter { it.parent == id }
    var show by remember { mutableStateOf(false) }
    var form by remember { mutableStateOf<Movement?>(null) }
    IconButton(onClick = { show = true }) { Icon(Icons.Outlined.MoreHoriz, "账单操作") }
    if (show)
        GlassAlertDialog(
            onDismissRequest = { show = false },
            title = { Text("账单操作") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TextButton(
                        onClick = {
                            show = false
                            repeatBill()
                        }
                    ) {
                        Text("再记一笔")
                    }
                    if (e.type == "EXPENSE") {
                        val left = e.amount - related.settled(id)
                        Text("实际支出 " + cash(left, e.currencyCode))
                        if (left > 0)
                            listOf("refund", "claim").forEach { k ->
                                if (k != "claim" || related.none { it.kind == "claim" })
                                    TextButton(
                                        onClick = {
                                            form =
                                                Movement(
                                                    kind = k,
                                                    parent = id,
                                                    currency = e.currencyCode,
                                                    source = e.accountId.orEmpty(),
                                                    amount = left,
                                                )
                                            show = false
                                        }
                                    ) {
                                        Text(if (k == "claim") "标记待报销" else "添加退款")
                                    }
                            }
                        related.forEach { m ->
                            TextButton(
                                onClick = {
                                    form = m
                                    show = false
                                }
                            ) {
                                Text(
                                    movementNames.getValue(m.kind) +
                                        " " +
                                        cash(m.amount, m.currency)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { show = false }) { Text("关闭") } },
        )
    form?.let { MovementDialog(vm, it, { form = null }, { form = it }) }
}
