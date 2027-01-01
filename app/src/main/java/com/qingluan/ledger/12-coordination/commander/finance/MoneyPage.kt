package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import java.math.*
import java.time.*
import kotlinx.coroutines.*

@Composable
internal fun MoneyPage(
    vm: LedgerViewModel,
    page: String,
    back: () -> Unit,
    open: (String) -> Unit,
) {
    val data = planning()
    val today by vm.today.collectAsState()
    val journal by vm.journal.collectAsState()
    val rows by vm.rawRows.collectAsState()
    val flows = remember(rows, journal) { postings(rows, journal) }
    val accounts = remember(journal) { journal.accounts() }
    Column(Modifier.fillMaxSize()) {
        FeatureHeader(page, back)
        when (page) {
            "净资产历史" -> WorthHistory(data.history)
            "信用卡账期" -> CardPage(vm, data, accounts, flows, today, open)
            "银行对账" -> AuditPage(vm, data, accounts, flows, today)
            else -> CashPage(vm, page, data, journal, accounts, flows, today)
        }
    }
}

@Composable
private fun WorthHistory(days: List<Worth>) {
    val main = LocalMainCurrency.current
    var currency by rememberSaveable { mutableStateOf("") }
    val choices =
        remember(days, main) {
            (listOf(main) + days.flatMap { it.original.keys + it.code }).distinct()
        }
    val code = currency.ifBlank { main }
    val estimated = currency.isBlank()
    val values =
        remember(days, currency, main) {
            days
                .mapNotNull { d ->
                    val p =
                        if (estimated) d.total.takeIf { d.code == main && d.missing.isEmpty() }
                        else d.original[code]
                    p?.let { d to it }
                }
                .sortedByDescending { it.first.day }
        }
    val hidden = LocalExperience.current.hideAmounts
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            PickerField(
                "查看",
                currency,
                mapOf("" to "折算总额 · " + main) + choices.associateWith { it },
            ) {
                currency = it
            }
        }
        if (values.isEmpty())
            item { Empty(if (days.isEmpty()) "添加账户后开始记录每日净资产" else "暂无完整估值，请选择原币查看") }
        else
            item {
                val recent = values.take(90).reversed()
                ToolCard {
                    Text(
                        "净资产 · " + values.first().first.day,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        bigMoney(values.first().second.net, code),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    if (recent.size >= 2 && !hidden) {
                        val points = recent.map { it.second.net }
                        val low = points.min()
                        val span = (points.max() - low).max(BigInteger.ONE).toFloat()
                        val accent = decorAccent(1)
                        val origin = recent.first().first.day.toEpochDay()
                        val duration =
                            (recent.last().first.day.toEpochDay() - origin).coerceAtLeast(1)
                        Canvas(Modifier.fillMaxWidth().height(115.dp).padding(6.dp)) {
                            var previous: Offset? = null
                            recent.forEachIndexed { i, p ->
                                val offset =
                                    Offset(
                                        size.width *
                                            ((p.first.day.toEpochDay() - origin).toFloat() /
                                                duration),
                                        size.height * (1 - (points[i] - low).toFloat() / span),
                                    )
                                previous?.let { drawLine(accent, it, offset, 2.dp.toPx()) }
                                drawCircle(accent, 3.dp.toPx(), offset)
                                previous = offset
                            }
                        }
                        Text(
                            "较 " +
                                recent.first().first.day +
                                "  " +
                                bigMoney(points.last() - points.first(), code)
                        )
                    } else if (recent.size == 1)
                        Text("记录满两天后显示趋势", style = MaterialTheme.typography.bodySmall)
                }
            }
        if (estimated && days.any { it.missing.isNotEmpty() })
            item { Text("缺少汇率的日期仅展示原币记录。", style = MaterialTheme.typography.bodySmall) }
        items(values) { (snap, p) ->
            ToolCard {
                Text(
                    snap.day.toString() + "   ·   " + bigMoney(p.net, code),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    "资产 " + bigMoney(p.assets, code) + "   负债 " + bigMoney(p.debt, code),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (estimated && snap.quoteDay != null)
                    Text(
                        "Frankfurter 参考汇率 · " + snap.quoteDay,
                        style = MaterialTheme.typography.labelSmall,
                    )
            }
        }
    }
}

@Composable
private fun CardPage(
    vm: LedgerViewModel,
    data: Planning,
    accounts: List<Movement>,
    flows: List<Posting>,
    today: LocalDate,
    open: (String) -> Unit,
) {
    val cards = accounts.filter { it.accountType == "信用卡" && !it.closed }
    var edit by remember { mutableStateOf<Movement?>(null) }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (cards.isEmpty()) item { Empty("请在钱包添加信用卡，或将账户类型改为信用卡") }
        else item { Text("账单日当天计入本期。还款请用转账，利息另记支出。", style = MaterialTheme.typography.bodySmall) }
        items(cards, key = { it.uid }) { card ->
            val rule = data.cards.find { it.account == card.uid }
            ToolCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AccountMark(card, MaterialTheme.colorScheme.primary)
                    Text(
                        card.name,
                        Modifier.weight(1f).padding(start = 8.dp),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    TextButton({ edit = card }) { Text(if (rule == null) "设置账期" else "编辑") }
                }
                if (rule != null) {
                    val info =
                        remember(rule, card, today, flows) { cardStatus(card, rule, today, flows) }
                    Text(
                        info.cutoff.toString() + " 出账   ·   " + info.due + " 还款",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        (if (info.due < today && info.unpaid.signum() > 0) "已逾期 " else "剩余应还 ") +
                            bigMoney(info.unpaid, card.currency),
                        style = MaterialTheme.typography.titleLarge,
                        color =
                            if (info.due < today && info.unpaid.signum() > 0)
                                MaterialTheme.colorScheme.error
                            else decorAccent(1),
                    )
                    Text("已出账 " + bigMoney(info.billed, card.currency))
                    Text("未出账 " + bigMoney(info.pending, card.currency))
                    if (rule.minimum > 0) Text("最低还需 " + bigMoney(info.minimum, card.currency))
                }
            }
        }
        if (cards.isNotEmpty()) item { TextButton({ open("通知设置") }) { Text("配置还款提醒") } }
    }
    edit?.let { card ->
        val old = data.cards.find { it.account == card.uid }
        var close by remember { mutableStateOf(old?.close?.toString().orEmpty()) }
        var due by remember { mutableStateOf(old?.due?.toString().orEmpty()) }
        var minimum by remember {
            mutableStateOf(old?.let { Money.text(it.minimum, card.currency) }.orEmpty())
        }
        val min = nonNegative(minimum, card.currency)
        val valid = close.toIntOrNull() in 1..31 && due.toIntOrNull() in 1..31 && min != null
        ToolDialog(
            "设置账期",
            { edit = null },
            if (!valid) null
            else {
                {
                    val rule = CardCycle(card.uid, close.toInt(), due.toInt(), min)
                    vm.savePlan { p ->
                        p.copy(cards = p.cards.filterNot { it.account == card.uid } + rule)
                    }
                    edit = null
                }
            },
        ) {
            ToolField("账单日（1–31）", close, true) { close = it }
            ToolField("还款日（1–31）", due, true) { due = it }
            ToolField("每期最低还款额（可选）", minimum, true) { minimum = it }
            Text("不足指定日期时取月末。还款日取出账后的第一个指定日期。", style = MaterialTheme.typography.bodySmall)
            if (old != null)
                TextButton({
                    vm.savePlan { it.copy(cards = it.cards - old) }
                    edit = null
                }) {
                    Text("移除账期")
                }
        }
    }
}
