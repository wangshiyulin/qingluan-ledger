package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.*

@Composable
fun RecurringPage(vm: LedgerViewModel, cats: List<Category>, back: () -> Unit) {
    val feedback = rememberAppFeedback()
    val rules by vm.recurring.collectAsState()
    val today by vm.today.collectAsState()
    var create by remember { mutableStateOf(false) }
    val tools = currentTools()
    var seed by remember { mutableStateOf<ServiceBrand?>(null) }
    var catalog by remember { mutableStateOf(false) }
    if (catalog) {
        androidx.activity.compose.BackHandler { catalog = false }
        ServicePicker({ catalog = false }) {
            seed = it
            catalog = false
            create = true
        }
        return
    }
    var edit by remember { mutableStateOf<RecurringBill?>(null) }

    var deleting by remember { mutableStateOf<RecurringBill?>(null) }
    var confirming by remember { mutableStateOf<RecurringBill?>(null) }
    var skipping by remember { mutableStateOf<RecurringBill?>(null) }
    Column(Modifier.fillMaxSize()) {
        FeatureHeader("周期账单", back) {
            TextButton({ catalog = true }) { Text("服务目录") }
            TextButton(
                onClick = {
                    feedback()
                    create = true
                }
            ) {
                Text("新增")
            }
        }
        if (rules.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Empty("暂无周期账单")
            }
        } else
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(rules, key = { it.id }) { rule ->
                    val due = rule.enabled && !LocalDate.parse(rule.nextDate).isAfter(today)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ServiceIcon(
                                    tools.renewals
                                        .find { it.id == recurringSyncId(rule) }
                                        ?.brand
                                        .orEmpty()
                                        .ifBlank { rule.name }
                                )
                                Text(rule.name, style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                "${currencyLabel(rule.currencyCode)} ${visibleMoney(rule.amount,rule.currencyCode,LocalExperience.current.hideAmounts)} · ${if(rule.type=="EXPENSE")"支出" else "收入"}"
                            )
                            Text(
                                "每${rule.interval}${frequencyNames[rule.frequency]} · ${rule.nextDate} · ${if(!rule.enabled)"已暂停" else if(due)"待确认" else "未到期"}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            PlanActions(
                                enabled = rule.enabled,
                                due = due,
                                edit = {
                                    feedback()
                                    edit = rule
                                },
                                toggle = {
                                    feedback()
                                    vm.action("周期账单") {
                                        vm.bills.saveRecurring(rule.copy(enabled = !rule.enabled))
                                    }
                                },
                                delete = {
                                    feedback()
                                    deleting = rule
                                },
                                confirm = {
                                    feedback()
                                    confirming = rule
                                },
                                skip = {
                                    feedback()
                                    skipping = rule
                                },
                            )
                        }
                    }
                }
            }
    }
    if (create || edit != null)
        RecurringEditor(
            vm,
            cats,
            edit,
            seed,
            {
                seed = null
                create = false
                edit = null
            },
        )
    deleting?.let { rule ->
        GlassAlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("删除周期规则？") },
            text = { Text("已生成的账单不会删除。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        feedback()
                        vm.action("周期账单") {
                            vm.bills.deleteRecurring(rule.id)
                            vm.updateTools { t ->
                                t.copy(
                                    renewals =
                                        t.renewals.filterNot { it.id == recurringSyncId(rule) }
                                )
                            }
                        }
                        deleting = null
                    }
                ) {
                    Text("删除")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        feedback()
                        deleting = null
                    }
                ) {
                    Text("取消")
                }
            },
        )
    }
    confirming?.let { rule ->
        GlassAlertDialog(
            onDismissRequest = { confirming = null },
            title = { Text("确认 ${rule.nextDate} 的账单？") },
            text = { Text("仅生成本期账单；若仍有逾期项目，可继续确认。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        feedback()
                        vm.action("周期账单") {
                            vm.bills.advanceRecurring(rule.id, rule.nextDate, true)
                            vm.message.value = "周期账单已入账"
                        }
                        confirming = null
                    }
                ) {
                    Text("入账")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        feedback()
                        confirming = null
                    }
                ) {
                    Text("取消")
                }
            },
        )
    }
    skipping?.let { rule ->
        GlassAlertDialog(
            onDismissRequest = { skipping = null },
            title = { Text("跳过本期？") },
            text = { Text("本期不生成账单，下次日期将顺延一个周期。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        feedback()
                        vm.action("周期账单") {
                            vm.bills.advanceRecurring(rule.id, rule.nextDate, false)
                        }
                        skipping = null
                    }
                ) {
                    Text("跳过")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        feedback()
                        skipping = null
                    }
                ) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun RecurringEditor(
    vm: LedgerViewModel,
    cats: List<Category>,
    original: RecurringBill?,
    seed: ServiceBrand?,
    dismiss: () -> Unit,
) {
    val feedback = rememberAppFeedback()
    val prior = currentTools().renewals.find { it.id == original?.let(::recurringSyncId) }
    var subscription by remember { mutableStateOf(prior != null || seed != null) }
    var trial by remember { mutableStateOf(prior != null && prior.trial == original?.nextDate) }
    var name by remember { mutableStateOf(original?.name ?: seed?.name ?: "") }
    var type by remember { mutableStateOf(original?.type ?: "EXPENSE") }
    var amount by remember {
        mutableStateOf(original?.let { Money.text(it.amount, it.currencyCode) } ?: "")
    }
    val mainCurrency = LocalMainCurrency.current
    var currency by remember { mutableStateOf(original?.currencyCode ?: mainCurrency) }
    var account by remember { mutableStateOf(original?.accountId) }
    var category by remember {
        mutableStateOf(
            original?.categoryId?.toString()
                ?: cats.firstOrNull { it.type == type }?.id?.toString()
                ?: ""
        )
    }
    var note by remember { mutableStateOf(original?.note ?: "") }
    var date by remember {
        mutableStateOf(original?.nextDate?.let(LocalDate::parse) ?: LocalDate.now())
    }
    var frequency by remember { mutableStateOf(original?.frequency ?: "MONTH") }
    var interval by remember { mutableStateOf(original?.interval?.toString() ?: "1") }
    var error by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    GlassAlertDialog(
        onDismissRequest = { if (!saving) dismiss() },
        title = { Text(if (original == null) "新增周期账单" else "编辑周期账单") },
        text = {
            Column(
                Modifier.heightIn(max = dialogContentMaxHeight())
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedTextField(
                    name,
                    { name = it.take(50) },
                    Modifier.fillMaxWidth(),
                    label = { Text("名称") },
                    singleLine = true,
                )
                PickerField("类型", type, linkedMapOf("EXPENSE" to "支出", "INCOME" to "收入")) {
                    type = it
                    category = cats.firstOrNull { c -> c.type == it }?.id?.toString() ?: ""
                }
                AccountSelector(vm, currency, account, field = "资金账户") { account = it }
                CurrencyField(currency) {
                    if (it == currency) return@CurrencyField
                    account = null
                    currency = it
                    amount = ""
                }
                OutlinedTextField(
                    amount,
                    { amount = it.take(24) },
                    Modifier.fillMaxWidth(),
                    label = { Text("金额") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                PickerField(
                    "分类",
                    category,
                    linkedMapOf<String, String>().apply {
                        cats.filter { it.type == type }.forEach { put(it.id.toString(), it.name) }
                    },
                ) {
                    category = it
                }
                if (type == "EXPENSE") {
                    ConfigSwitch("加入订阅日历", subscription) { subscription = it }
                    if (subscription) ConfigSwitch("试用结束后扣费", trial) { trial = it }
                }
                DateField(
                    if (type == "EXPENSE" && subscription && trial) "试用截止 / 首次扣费"
                    else if (original == null) "首次入账日期" else "下次入账日期",
                    date,
                ) {
                    date = it
                }
                PickerField("周期单位", frequency, frequencyNames) { frequency = it }
                OutlinedTextField(
                    interval,
                    { interval = it.take(3) },
                    Modifier.fillMaxWidth(),
                    label = { Text("间隔周期数（1–365）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    note,
                    { note = it.take(1000) },
                    Modifier.fillMaxWidth(),
                    label = { Text("备注") },
                )
                if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    feedback()
                    try {
                        val rule =
                            RecurringBill(
                                id = original?.id ?: 0,
                                name = name.trim(),
                                type = type,
                                amount = Money.parse(amount, currency) ?: kotlin.error("金额无效"),
                                currencyCode = currency,
                                categoryId = category.toLongOrNull() ?: kotlin.error("请选择分类"),
                                note = note,
                                nextDate = date.toString(),
                                frequency = frequency,
                                interval = interval.toIntOrNull() ?: kotlin.error("周期无效"),
                                anchorDay =
                                    if (
                                        original != null &&
                                            original.nextDate == date.toString() &&
                                            original.frequency == frequency
                                    )
                                        original.anchorDay
                                    else date.dayOfMonth,
                                anchorMonth =
                                    if (
                                        original != null &&
                                            original.nextDate == date.toString() &&
                                            original.frequency == frequency
                                    )
                                        original.anchorMonth
                                    else date.monthValue,
                                enabled = original?.enabled ?: true,
                                accountId = account,
                                syncId =
                                    original?.let(::recurringSyncId)
                                        ?: java.util.UUID.randomUUID().toString(),
                            )
                        validateRecurring(rule, cats)
                        saving = true
                        vm.action("周期账单") {
                            try {
                                vm.bills.saveRecurring(rule)
                                if (prior != null || subscription)
                                    vm.updateTools { t ->
                                        val remaining =
                                            t.renewals.filterNot { it.id == rule.syncId }
                                        val item =
                                            Renewal(
                                                rule.syncId,
                                                seed?.name ?: prior?.brand.orEmpty(),
                                                if (trial) rule.nextDate else "",
                                            )
                                        t.copy(
                                            renewals =
                                                if (subscription && type == "EXPENSE")
                                                    remaining + item
                                                else remaining
                                        )
                                    }
                                dismiss()
                            } catch (e: Exception) {
                                error = e.message ?: "保存失败"
                                throw e
                            } finally {
                                saving = false
                            }
                        }
                    } catch (e: Exception) {
                        error = e.message ?: "输入无效"
                    }
                },
            ) {
                Text("保存")
            }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = dismiss) { Text("取消") } },
    )
}
