package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@Composable
fun BudgetPage(
    vm: LedgerViewModel,
    cats: List<Category>,
    initialMonth: LocalDate? = null,
    back: () -> Unit,
) {
    val rules by vm.budgets.collectAsState()
    val rows by vm.entries.collectAsState()
    var month by
        androidx.compose.runtime.saveable.rememberSaveable {
            mutableStateOf((initialMonth ?: LocalDate.now()).withDayOfMonth(1))
        }
    var period by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<BudgetRule?>(null) }
    var adding by remember { mutableStateOf(false) }
    val feedback = rememberAppFeedback()
    val zone = ZoneId.systemDefault()
    val spent =
        remember(rows, month, zone, cats) {
            val span = DateSpan.month(month)
            budgetUsage(statisticsEntries(rows, cats).filter { span.contains(it) })
        }
    val effectiveRules = remember(rules, month) { effectiveBudgetRules(rules, month) }
    val index = remember(cats) { cats.associateBy { it.id } }
    var copying by remember { mutableStateOf(false) }
    if (copying) {
        fun copy(overwrite: Boolean) {
            vm.action("预算管理") {
                vm.getApplication<android.app.Application>().preferences.edit { p ->
                    p[BudgetRules.key] =
                        BudgetRules.encode(
                            copyBudgets(
                                BudgetRules.decode(p[BudgetRules.key] ?: "[]"),
                                month,
                                overwrite,
                            )
                        )
                }
                copying = false
            }
        }
        GlassAlertDialog(
            onDismissRequest = { copying = false },
            title = { Text("沿用上月预算") },
            text = { Text("仅补充缺少的预算，或覆盖本月同币种、同分类的预算。") },
            confirmButton = { TextButton(onClick = { copy(false) }) { Text("仅补充") } },
            dismissButton = { TextButton(onClick = { copy(true) }) { Text("确认覆盖") } },
        )
    }
    Column(Modifier.fillMaxSize()) {
        FeatureHeader("预算管理", back, 16.dp) {
            if (effectiveBudgetRules(rules, month.minusMonths(1)).isNotEmpty())
                TextButton(onClick = { copying = true }) { Text("沿用上月") }
            TextButton(
                onClick = {
                    feedback()
                    adding = true
                }
            ) {
                Text("新增")
            }
        }
        Box {
            TextButton(
                onClick = { period = true },
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                Text("${month.year}年${month.monthValue}月")
                Icon(Icons.Outlined.ArrowDropDown, null)
            }
            if (period)
                PeriodPicker(month, "month", { period = false }) {
                    month = it.withDayOfMonth(1)
                    period = false
                }
        }
        if (effectiveRules.isEmpty())
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Empty("本月暂无预算")
            }
        else
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        "本月预算 · 分类预算独立统计",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(effectiveRules, key = { "${it.currency}:${it.categoryId}" }) { rule ->
                    val used = spent[rule.scopeKey] ?: 0L
                    val remaining = rule.limit - used
                    val fraction = used.toDouble() / rule.limit
                    val tint =
                        when {
                            fraction >= 1 -> MaterialTheme.colorScheme.error
                            fraction >= .9 -> androidx.compose.ui.graphics.Color(0xffdf7432)
                            fraction >= .8 -> androidx.compose.ui.graphics.Color(0xffc59824)
                            else -> decorAccent(1)
                        }
                    Card(
                        onClick = {
                            feedback()
                            editing = rule
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors =
                            CardDefaults.cardColors(
                                containerColor =
                                    if (rule.categoryId == 0L)
                                        androidx.compose.ui.graphics.lerp(
                                            MaterialTheme.colorScheme.surfaceContainerLow,
                                            tint,
                                            .10f,
                                        )
                                    else MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                    ) {
                        Column(
                            Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "${currencyLabel(rule.currency)} · ${if (rule.categoryId == 0L) "总预算" else index[rule.categoryId]?.name ?: "已删除分类"}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                "预算 ${visibleMoney(rule.limit, rule.currency, LocalExperience.current.hideAmounts)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                "已用 ${visibleMoney(used, rule.currency, LocalExperience.current.hideAmounts)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            val today = LocalDate.now()
                            if (
                                YearMonth.from(today) == YearMonth.from(month) &&
                                    !LocalExperience.current.hideAmounts
                            ) {
                                val days = today.lengthOfMonth() - today.dayOfMonth + 1
                                val pace =
                                    when {
                                        fraction >= 1 -> "预算已用完"
                                        fraction >= .9 -> "已用九成"
                                        fraction >= .8 -> "已用八成"
                                        fraction >
                                            today.dayOfMonth.toDouble() / today.lengthOfMonth() ->
                                            "快于时间进度"
                                        else -> "剩余 ${days} 天"
                                    }
                                Text(
                                    pace +
                                        if (remaining > 0)
                                            " · 每日可用 " + Money.text(remaining / days, rule.currency)
                                        else "",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                            LinearProgressIndicator(
                                progress = {
                                    (used.toDouble() / rule.limit).toFloat().coerceIn(0f, 1f)
                                },
                                modifier = Modifier.fillMaxWidth().height(4.dp),
                                color = tint,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            )
                            Text(
                                "${if (remaining < 0) "超支" else "剩余"} ${visibleMoney(if (remaining < 0) -remaining else remaining, rule.currency, LocalExperience.current.hideAmounts)}",
                                color = tint,
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }
                }
            }
    }

    if (adding || editing != null)
        BudgetEditor(vm, cats, editing, month) {
            adding = false
            editing = null
        }
}

@Composable
private fun BudgetEditor(
    vm: LedgerViewModel,
    cats: List<Category>,
    original: BudgetRule?,
    month: LocalDate,
    dismiss: () -> Unit,
) {
    val defaultCurrency = LocalMainCurrency.current
    var currency by remember { mutableStateOf(original?.currency ?: defaultCurrency) }
    var categoryId by remember { mutableLongStateOf(original?.categoryId ?: 0L) }
    var amount by remember {
        mutableStateOf(original?.let { Money.text(it.limit, it.currency) } ?: "")
    }
    var deleting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    GlassAlertDialog(
        onDismissRequest = { if (!submitting) dismiss() },
        title = { Text(if (original == null) "新增预算" else "编辑预算") },
        text = {
            Column(
                Modifier.heightIn(max = dialogContentMaxHeight())
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "仅用于${month.year}年${month.monthValue}月" +
                        if (original?.month == "") "，其他月份继续使用原有每月预算" else "",
                    style = MaterialTheme.typography.bodySmall,
                )
                CurrencyField(currency) {
                    if (it != currency) {
                        currency = it
                        amount = ""
                    }
                }
                PickerField(
                    "预算分类",
                    categoryId.toString(),
                    buildMap {
                        put("0", "总预算")
                        cats
                            .filter { it.type == "EXPENSE" }
                            .forEach { put(it.id.toString(), it.name) }
                    },
                ) {
                    categoryId = it.toLong()
                }
                OutlinedTextField(
                    amount,
                    { amount = it.take(30) },
                    Modifier.fillMaxWidth(),
                    label = { Text("预算金额") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !submitting,
                onClick = {
                    val limit = Money.parse(amount, currency)
                    if (limit == null || limit <= 0) error = "请输入有效的正数预算"
                    else if (
                        categoryId != 0L &&
                            cats.none { it.id == categoryId && it.type == "EXPENSE" }
                    )
                        error = "请选择有效的支出分类"
                    else {
                        submitting = true
                        vm.action("预算管理") {
                            try {
                                vm.saveBudget(
                                    original,
                                    BudgetRule(
                                        currency,
                                        categoryId,
                                        limit,
                                        YearMonth.from(month).toString(),
                                    ),
                                )
                                dismiss()
                            } finally {
                                submitting = false
                            }
                        }
                    }
                },
            ) {
                Text("保存")
            }
        },
        leadingAction =
            if (original == null) null
            else {
                {
                    TextButton(
                        enabled = !submitting,
                        onClick = { deleting = true },
                        colors = transparentButtonColors(),
                    ) {
                        Text("删除", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
        dismissButton = {
            TextButton(
                enabled = !submitting,
                onClick = dismiss,
                colors = transparentButtonColors(),
            ) {
                Text("取消")
            }
        },
    )
    if (deleting && original != null)
        GlassAlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("删除本月预算？") },
            text = { Text("仅停用${month.year}年${month.monthValue}月的此项预算，其他月份不受影响。账单不会被删除。") },
            confirmButton = {
                TextButton(
                    enabled = !submitting,
                    onClick = {
                        submitting = true
                        vm.action("预算管理") {
                            try {
                                vm.saveBudget(
                                    original,
                                    original.copy(
                                        limit = 0L,
                                        month = YearMonth.from(month).toString(),
                                    ),
                                )
                                deleting = false
                                dismiss()
                            } finally {
                                submitting = false
                            }
                        }
                    },
                ) {
                    Text("删除")
                }
            },
            dismissButton = {
                TextButton(enabled = !submitting, onClick = { deleting = false }) { Text("取消") }
            },
        )
}

internal fun budgetUsage(monthRows: List<Entry>): Map<Pair<String, Long>, Long> {
    val result = mutableMapOf<Pair<String, Long>, Long>()
    for (row in monthRows) if (row.type == "EXPENSE") {
        for (key in listOf(row.currencyCode to 0L, row.currencyCode to row.categoryId)) result[
            key] = Math.addExact(result[key] ?: 0L, row.amount)
    }
    return result
}
