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
internal fun CashPage(
    vm: LedgerViewModel,
    page: String,
    data: Planning,
    records: List<Movement>,
    accounts: List<Movement>,
    flows: List<Posting>,
    today: LocalDate,
) {
    val forecast = page == "现金流预测"
    var days by rememberSaveable { mutableIntStateOf(30) }
    val rules by vm.recurring.collectAsState()
    val plans by vm.installments.collectAsState()
    val main = LocalMainCurrency.current
    val codes =
        (listOf(main) +
                records.map { it.currency } +
                rules.map { it.currencyCode } +
                plans.map { it.currencyCode })
            .distinct()
    var selected by rememberSaveable { mutableStateOf("") }
    val code =
        selected.takeIf { it in codes }
            ?: codes.firstOrNull { c -> accounts.any { it.currency == c } }
            ?: main
    val config = data.liquidity.find { it.code == code }
    val available = accounts.filter { it.currency == code && !it.closed && it.accountType != "信用卡" }
    val ids =
        config?.accounts
            ?: available
                .filter { it.accountType !in listOf("证券账户", "基金账户", "数字资产") }
                .mapTo(hashSetOf()) { it.uid }
    val totals = remember(records, flows) { balances(records, flows) }
    val start = available.filter { it.uid in ids }.sumOf { totals.getValue(it.uid).toBigInteger() }
    val events =
        remember(today, days, code, rules, plans, records, data.cards, flows) {
            plannedFlows(today, days, code, rules, plans, records, data.cards, flows)
        }
    val series = remember(start, events, today, days) { cashProjection(start, events, today, days) }
    val lowest = series.minBy { it.closing }
    val first = series.firstOrNull { it.closing.signum() < 0 }
    val debits = -events.filter { it.delta.signum() < 0 }.sumOf { it.delta }
    val reserved = (config?.reserved ?: 0).toBigInteger()
    val free = start - debits - reserved
    val cost = config?.essentials ?: 0L
    var edit by remember { mutableStateOf(false) }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ToolCard {
                PickerField("币种", code, codes.associateWith { currencyLabel(it) }) { selected = it }
                if (forecast)
                    PickerField("预测周期", days.toString(), mapOf("30" to "30 天", "90" to "90 天")) {
                        days = it.toInt()
                    }
                Text(
                    if (forecast) "期末预计余额" else "扣除未来 30 天应付后的可用资金",
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    bigMoney(if (forecast) series.last().closing else free, code),
                    style = MaterialTheme.typography.headlineSmall,
                    color = decorAccent(1),
                )
                Text("起始资金 " + bigMoney(start, code))
                Text("计划应付 " + bigMoney(debits, code))
                if (forecast) {
                    Text(
                        "计划收入 " +
                            bigMoney(
                                events.filter { it.delta.signum() > 0 }.sumOf { it.delta },
                                code,
                            )
                    )
                    Text("最低余额 " + bigMoney(lowest.closing, code) + " · " + lowest.date)
                    first?.let { Text("首次缺口 " + it.date, color = MaterialTheme.colorScheme.error) }
                } else {
                    Text("已预留 " + bigMoney(reserved, code))
                    Text("每月必要开支 " + cash(cost, code))
                    if (cost > 0 && !LocalExperience.current.hideAmounts)
                        Text(
                            "可覆盖 " +
                                free
                                    .max(BigInteger.ZERO)
                                    .toBigDecimal()
                                    .divide(cost.toBigDecimal(), 1, RoundingMode.DOWN) +
                                " 个月",
                            style = MaterialTheme.typography.titleMedium,
                        )
                }
                TextButton({ edit = true }) {
                    Text("资金设置 · " + available.count { it.uid in ids } + " 个账户")
                }
            }
        }
        item {
            Text(
                "按选定的可用账户余额，纳入该币种全部非信用卡周期与分期计划、到期借贷和已出账还款。逾期项列入今天。",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (forecast) {
            items(series) { day ->
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Row {
                        Text(day.date.toString(), Modifier.weight(1f))
                        Text(
                            bigMoney(day.closing, code),
                            color =
                                if (day.closing.signum() < 0) MaterialTheme.colorScheme.error
                                else LocalContentColor.current,
                        )
                    }
                    day.items.forEach { flow ->
                        Row {
                            Text(
                                flow.title,
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                bigMoney(flow.delta, code),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        } else
            items(events.filter { it.delta.signum() < 0 }) { flow ->
                Text(flow.day.toString() + " · " + flow.title + "  " + bigMoney(flow.delta, code))
            }
    }
    if (edit) {
        var chosen by remember { mutableStateOf(ids) }
        var hold by remember {
            mutableStateOf(config?.let { Money.text(it.reserved, code) }.orEmpty())
        }
        var monthly by remember {
            mutableStateOf(config?.let { Money.text(it.essentials, code) }.orEmpty())
        }
        val reserve = nonNegative(hold, code)
        val out = nonNegative(monthly, code)
        ToolDialog(
            "资金设置 · $code",
            { edit = false },
            if (reserve == null || out == null) null
            else {
                {
                    val plan = CashPlan(code, chosen, reserve, out)
                    vm.savePlan { p ->
                        p.copy(liquidity = p.liquidity.filterNot { it.code == code } + plan)
                    }
                    edit = false
                }
            },
        ) {
            ToolField("已预留（不含计划应付）", hold, true) { hold = it }
            ToolField("每月必要开支", monthly, true) { monthly = it }
            Text("计入可用资金的账户")
            if (available.isEmpty()) Text("请先添加同币种账户")
            available.forEach { a ->
                ConfigSwitch(a.name, a.uid in chosen) { on ->
                    chosen = if (on) chosen + a.uid else chosen - a.uid
                }
            }
        }
    }
}
