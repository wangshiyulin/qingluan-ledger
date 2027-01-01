package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.dp
import java.time.*

@Composable
internal fun GoalsPage(vm: LedgerViewModel, back: () -> Unit) {
    val tools = currentTools()
    val today by vm.today.collectAsState()
    val records by vm.journal.collectAsState()
    val rows by vm.rawRows.collectAsState()
    val accounts = remember(records) { records.accounts().associateBy { it.uid } }
    val balances = remember(rows, records) { balances(records, postings(rows, records)) }
    var create by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf<Goal?>(null) }
    var remove by remember { mutableStateOf<Goal?>(null) }
    Column {
        FeatureHeader("储蓄目标", back) { TextButton({ create = true }) { Text("新增") } }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (tools.goals.isEmpty()) item { Empty("还没有储蓄目标") }
            items(tools.goals.sortedBy { it.deadline }, key = { it.id }) { goal ->
                val linked =
                    accounts[goal.account]?.takeIf { it.currency == goal.code && it.trackBalance }
                val saved = goal.progressAmount(accounts.values, balances)
                val progress = ((saved ?: 0L).toFloat() / goal.target).coerceIn(0f, 1f)
                val days = java.time.temporal.ChronoUnit.DAYS.between(today, goal.deadline)
                ToolCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            goal.title,
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        IconButton({ edit = goal }) { Icon(Icons.Outlined.Edit, "编辑目标") }
                        IconButton({ remove = goal }) { Icon(Icons.Outlined.Delete, "删除目标") }
                    }
                    Text(
                        (saved?.let { cash(it, goal.code) } ?: "账户不可用") +
                            " / " +
                            cash(goal.target, goal.code),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                    )
                    Text(
                        goal.deadline.toString() +
                            " · " +
                            when {
                                saved != null && saved >= goal.target -> "已达成"
                                days < 0 -> "已到期"
                                else -> "剩余 $days 天"
                            } +
                            " · " +
                            (linked?.name ?: "手动更新"),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
    if (create || edit != null) {
        val original = edit
        val main = LocalMainCurrency.current
        var title by remember { mutableStateOf(original?.title.orEmpty()) }
        var code by remember { mutableStateOf(original?.code ?: main) }
        var amount by remember {
            mutableStateOf(original?.let { Money.text(it.target, code) }.orEmpty())
        }
        var saved by remember {
            mutableStateOf(original?.let { Money.text(it.saved, code) }.orEmpty())
        }
        var deadline by remember { mutableStateOf(original?.deadline ?: today.plusMonths(6)) }
        var account by remember { mutableStateOf(original?.account.orEmpty()) }
        val choices =
            mapOf("" to "手动更新") +
                accounts.values
                    .filter {
                        it.currency == code &&
                            it.trackBalance &&
                            (!it.closed || it.uid == original?.account)
                    }
                    .associate { it.uid to it.name }
        val target = Money.parse(amount, code)
        val value =
            if (account != "" || saved.isBlank() || saved.matches(Regex("0+([.]0+)?"))) 0L
            else Money.parse(saved, code)
        val valid = title.isNotBlank() && target != null && value != null && account in choices
        fun close() {
            create = false
            edit = null
        }
        ToolDialog(
            if (create) "新增目标" else "编辑目标",
            ::close,
            if (!valid) null
            else {
                {
                    val goal =
                        Goal(
                            original?.id ?: java.util.UUID.randomUUID().toString(),
                            title.trim(),
                            code,
                            target,
                            deadline,
                            value,
                            account,
                        )
                    vm.changeTools { t ->
                        t.copy(goals = t.goals.filterNot { it.id == goal.id } + goal)
                    }
                    close()
                }
            },
        ) {
            ToolField("目标名称", title) { title = it }
            CurrencyField(code) {
                if (code != it) {
                    code = it
                    account = ""
                    amount = ""
                    saved = ""
                }
            }
            ToolField("目标金额", amount, true) { amount = it }
            DateField("目标日期", deadline) { deadline = it }
            PickerField("进度来源", account, choices) { account = it }
            if (account == "") ToolField("已存金额", saved, true) { saved = it }
            else Text("按账户全部余额计算。向该账户转账即可更新进度。", style = MaterialTheme.typography.bodySmall)
        }
    }
    remove?.let { goal ->
        ToolDialog(
            "删除储蓄目标？",
            { remove = null },
            {
                vm.changeTools { it.copy(goals = it.goals - goal) }
                remove = null
            },
            "删除",
        ) {
            Text(goal.title + " · 不影响账户余额和流水")
        }
    }
}

internal fun Goal.progressAmount(
    accounts: Collection<Movement>,
    balances: Map<String, Long>,
): Long? =
    if (account.isEmpty()) saved
    else
        accounts
            .find { it.uid == account && it.currency == code && it.trackBalance }
            ?.let { balances[it.uid] ?: 0L }
