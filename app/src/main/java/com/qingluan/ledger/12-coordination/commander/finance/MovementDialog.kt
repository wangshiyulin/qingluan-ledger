package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.*

@Composable
fun MovementDialog(
    vm: LedgerViewModel,
    m: Movement,
    dismiss: () -> Unit,
    replace: (Movement) -> Unit,
    balance: Long = 0,
) {
    key(m.uid) {
        val records by vm.journal.collectAsState()
        val original = records.find { it.uid == m.uid }
        val loan = m.kind == "lend" || m.kind == "borrow"
        val accounts =
            records.accounts().filter { !it.closed || it.uid == m.source || it.uid == m.target }
        var name by rememberSaveable { mutableStateOf(m.name) }
        var code by rememberSaveable { mutableStateOf(m.currency) }
        var source by rememberSaveable { mutableStateOf(m.source) }
        var target by rememberSaveable { mutableStateOf(m.target) }
        var amount by rememberSaveable {
            mutableStateOf(if (m.amount == 0L) "" else Money.text(m.amount, m.currency))
        }
        var closed by rememberSaveable { mutableStateOf(m.closed) }
        var due by rememberSaveable { mutableStateOf(m.due) }
        var date by rememberSaveable {
            mutableStateOf(
                Instant.ofEpochMilli(m.time).atZone(ZoneId.systemDefault()).toLocalDate()
            )
        }
        var picker by rememberSaveable { mutableIntStateOf(0) }
        var error by rememberSaveable { mutableStateOf("") }
        var deleting by rememberSaveable { mutableStateOf(false) }
        val debt = if (loan) m.uid else m.parent
        val paid =
            records
                .filter { it.parent == debt && it.kind == (if (loan) "repay" else "paid") }
                .sumOf { it.amount }
        fun money(text: String) = Money.parse(text, code) ?: error("请检查金额与币种精度")
        fun submit() {
            try {
                val signed = m.kind == "adjust"
                val value =
                    if (signed && (amount.matches(Regex("0([.]0+)?")))) 0L
                    else if (signed && amount.startsWith("-")) -money(amount.drop(1))
                    else money(amount)
                if (loan) require(name.isNotBlank()) { "请填写名称" }
                val next =
                    m.copy(
                        name = name.trim(),
                        source = source,
                        target = target,
                        currency = code,
                        amount =
                            if (m.kind == "adjust" && original == null)
                                Math.subtractExact(value, balance)
                            else value,
                        time =
                            if (
                                date ==
                                    Instant.ofEpochMilli(m.time)
                                        .atZone(ZoneId.systemDefault())
                                        .toLocalDate()
                            )
                                m.time
                            else
                                date
                                    .atTime(12, 0)
                                    .atZone(ZoneId.systemDefault())
                                    .toInstant()
                                    .toEpochMilli(),
                        due = due,
                        closed = closed,
                    )
                vm.action("账户流水") {
                    vm.bills.changeMovement(next, original)
                    dismiss()
                }
            } catch (e: Exception) {
                error = e.message ?: "请检查输入"
            }
        }
        GlassAlertDialog(
            onDismissRequest = { if (deleting) deleting = false else dismiss() },
            title = { Text(if (deleting) "确认删除？" else movementNames.getValue(m.kind)) },
            text = {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (deleting) Text("关联账户余额和统计将同步更新。")
                    else {
                        if (loan || m.kind == "adjust")
                            OutlinedTextField(
                                name,
                                { name = it.take(80) },
                                Modifier.fillMaxWidth(),
                                label = {
                                    Text(if (loan) "对方姓名" else "备注")
                                },
                                singleLine = true,
                            )
                        if ((loan) && original == null)
                            CurrencyField(code) {
                                if (it != code) {
                                    code = it
                                    source = ""
                                }
                            }
                        if (m.kind != "claim" && m.kind != "adjust") {
                            val choices = accounts.filter { it.currency == code }
                            Choice(
                                choices.find { it.uid == source }?.name ?: "无账户",
                                mapOf("" to "无账户") +
                                    choices.associate {
                                        it.uid to (it.name + " · " + it.currency)
                                    },
                                field = "资金账户",
                            ) {
                                source = it
                            }
                        }
                        OutlinedTextField(
                            amount,
                            { amount = it.take(25) },
                            Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            label = {
                                Text(
                                    (when (m.kind) {
                                        "adjust" -> if (original == null) "实际余额" else "调整差额"
                                        "claim" -> "预计报销"
                                        else -> "金额"
                                    }) + " · " + code
                                )
                            },
                            singleLine = true,
                        )
                        DateField("日期", date) { date = it }
                        if (loan)
                            Box {
                                FormValue("预计归还", due.ifBlank { "未设置" }) { picker = 2 }
                                if (picker == 2)
                                    AppDateDialog(
                                        due.takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) }
                                            ?: date,
                                        { picker = 0 },
                                    ) {
                                        due = it.toString()
                                    }
                            }
                        if (original != null && (loan || m.kind == "claim")) {
                            val left = m.amount - paid
                            HorizontalDivider(Modifier.padding(vertical = 2.dp))
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "剩余",
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    cash(left, code),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                            if (left > 0 && !closed)
                                Button(
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    colors =
                                        ButtonDefaults.buttonColors(
                                            containerColor =
                                                MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor =
                                                MaterialTheme.colorScheme.onSecondaryContainer,
                                        ),
                                    onClick = {
                                        replace(
                                            Movement(
                                                kind = if (loan) "repay" else "paid",
                                                parent = debt,
                                                currency = code,
                                                source = source,
                                                amount = left,
                                                name = name,
                                            )
                                        )
                                    },
                                ) {
                                    Text(if (loan) "登记归还" else "报销到账")
                                }
                            if (!loan) ConfigSwitch("结束报销", closed) { closed = it }
                        }
                        if (original != null)
                            TextButton(
                                onClick = { deleting = true },
                                modifier = Modifier.fillMaxWidth(),
                                colors = transparentButtonColors(),
                            ) {
                                Text("删除", color = MaterialTheme.colorScheme.error)
                            }
                        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    colors =
                        if (deleting)
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        else unifiedButtonColors(),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                    onClick = {
                        if (deleting)
                            vm.action("账户流水") {
                                vm.bills.changeMovement(m, original, true)
                                dismiss()
                            }
                        else submit()
                    },
                ) {
                    Text(if (deleting) "确认删除" else "保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { if (deleting) deleting = false else dismiss() }) {
                    Text("取消")
                }
            },
        )
    }
}
