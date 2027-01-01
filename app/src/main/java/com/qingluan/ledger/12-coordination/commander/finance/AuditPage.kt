package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.unit.dp
import java.math.*
import java.time.*
import kotlinx.coroutines.*

@Composable
internal fun AuditPage(
    vm: LedgerViewModel,
    data: Planning,
    accounts: List<Movement>,
    flows: List<Posting>,
    today: LocalDate,
) {
    if (accounts.isEmpty()) {
        Empty("请先在钱包添加账户")
        return
    }
    var id by rememberSaveable { mutableStateOf("") }
    val account = accounts.find { it.uid == id } ?: accounts.first()
    val code = account.currency
    var day by rememberSaveable(account.uid) { mutableStateOf(today) }
    val history = data.audits.filter { it.account == account.uid }.sortedByDescending { it.day }
    val original = history.find { it.day == day }
    var bank by
        rememberSaveable(account.uid, day, original?.bank) {
            mutableStateOf(original?.let { Money.text(it.bank, code) }.orEmpty())
        }
    val rows =
        remember(flows, day, account) {
            flows
                .filter { it.affects(account) && it.localDay() <= day }
                .sortedByDescending { it.time }
                .map { it to it.auditKey() }
        }
    val all = remember(rows) { rows.mapTo(hashSetOf()) { it.second } }
    var checked by
        remember(account.uid, day, original) { mutableStateOf(original?.checked.orEmpty()) }
    val initial = account.amount.toBigInteger()
    val matched =
        remember(rows, checked, initial) {
            initial +
                rows.sumOf { (p, key) ->
                    if (key in checked) p.delta.toBigInteger() else BigInteger.ZERO
                }
        }
    val value =
        when {
            bank.isBlank() || bank == "-" -> null
            bank.startsWith("-") -> nonNegative(bank.drop(1), code)?.let { -it }
            else -> nonNegative(bank, code)
        }
    var discard by remember { mutableStateOf<Audit?>(null) }
    var previous by remember { mutableStateOf(false) }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            ToolCard {
                PickerField(
                    "账户",
                    account.uid,
                    accounts.associate { it.uid to it.name + " · " + it.currency },
                ) {
                    id = it
                }
                DateField("对账截止日", day) { day = it }
                ToolField("银行期末余额 · $code", bank) { bank = it }
                if (day > today) Text("请选择今天或之前的日期", color = MaterialTheme.colorScheme.error)
                Text(
                    "期初 " + bigMoney(initial, code) + "   已核对 " + bigMoney(matched, code),
                    style = MaterialTheme.typography.bodySmall,
                )
                val diff = value?.toBigInteger()?.minus(matched)
                Text(
                    if (diff == null) "请输入有效余额" else "差额 " + bigMoney(diff, code),
                    style = MaterialTheme.typography.titleLarge,
                    color =
                        if (diff?.signum() == 0) decorAccent(1)
                        else MaterialTheme.colorScheme.primary,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton({ checked = if (checked == all) emptySet() else all }) {
                        Text(if (checked == all) "清空勾选" else "全选")
                    }
                    TextButton({ previous = !previous }) { Text("历史 " + history.size) }
                    Button(
                        enabled = value != null && day <= today,
                        onClick = {
                            val audit =
                                Audit(
                                    account.uid,
                                    day,
                                    value ?: return@Button,
                                    checked.intersect(all),
                                    account.amount,
                                )
                            vm.savePlan { state ->
                                state.copy(
                                    audits =
                                        state.audits.filterNot {
                                            it.account == audit.account && it.day == audit.day
                                        } + audit
                                )
                            }
                            vm.message.value = "已保存对账记录"
                        },
                    ) {
                        Text("保存")
                    }
                }
            }
        }
        if (previous)
            items(history) { audit ->
                val state =
                    remember(audit, flows, account) {
                        val items = flows.filter {
                            it.affects(account) && it.localDay() <= audit.day
                        }
                        when {
                            audit.opening != account.amount ||
                                !items.map { it.auditKey() }.containsAll(audit.checked) -> "流水已变更"
                            audit.review(account, flows) -> "有未核对流水"
                            initial + items.sumOf { it.delta.toBigInteger() } !=
                                audit.bank.toBigInteger() -> "有差额"
                            else -> "已核平"
                        }
                    }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        {
                            day = audit.day
                            previous = false
                        },
                        Modifier.weight(1f),
                    ) {
                        Text(audit.day.toString() + " · " + state)
                    }
                    TextButton({ discard = audit }) { Text("移除") }
                }
            }
        item {
            Text(
                "截至 $day · " + rows.count { it.second in checked } + " / " + rows.size + " 笔",
                style = MaterialTheme.typography.titleSmall,
            )
        }
        items(rows) { (p, key) ->
            Row(
                Modifier.fillMaxWidth()
                    .clickable { checked = if (key in checked) checked - key else checked + key }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(key in checked, null)
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(p.title, maxLines = 2)
                    Text(p.localDay().toString(), style = MaterialTheme.typography.bodySmall)
                }
                Text(cash(p.delta, code))
            }
        }
    }
    discard?.let { a ->
        ToolDialog(
            "移除对账记录？",
            { discard = null },
            {
                vm.savePlan { it.copy(audits = it.audits - a) }
                discard = null
            },
            "移除",
        ) {
            Text("账户余额和流水保持不变。")
        }
    }
}
