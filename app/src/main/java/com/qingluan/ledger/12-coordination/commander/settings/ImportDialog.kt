package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun ImportDialog(vm: LedgerViewModel, data: ImportPreview, dismiss: () -> Unit) {
    val rows by remember(vm) { vm.bills.exportRows() }.collectAsState(initial = emptyList())
    val categories by vm.categories.collectAsState()
    val restoreDetails by
        produceState<Triple<Int, Int, Boolean>?>(null, data.fullJson) {
            val raw = data.fullJson
            if (raw != null) {
                value =
                    withContext(Dispatchers.Default) {
                        // decodeTransfer already validated the complete document; inspect metadata
                        // only.
                        val json = org.json.JSONObject(raw)
                        Triple(
                            json.optJSONArray("trash")?.length() ?: 0,
                            json.optJSONArray("recurring")?.length() ?: 0,
                            !json.has("trash") || !json.has("recurring"),
                        )
                    }
            }
        }
    var acceptValidRows by remember(data) { mutableStateOf(false) }
    var showSamples by remember(data) { mutableStateOf(false) }
    var showErrors by remember(data) { mutableStateOf(false) }
    var scope by remember { mutableStateOf("all") }
    var from by remember { mutableStateOf(data.from ?: LocalDate.now()) }
    var to by remember { mutableStateOf(data.to ?: LocalDate.now()) }
    var type by remember { mutableStateOf("all") }
    var currency by remember { mutableStateOf("all") }
    var mode by
        remember(data) {
            mutableStateOf(if (data.selectionOnly || data.hasJournal) "merge" else "append")
        }
    var skip by remember { mutableStateOf(true) }
    var review by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    val valid = from <= to
    val range =
        if (valid)
            TransferRange(
                if (scope == "dates") from else null,
                if (scope == "dates") to else null,
                type,
                currency,
            )
        else null
    val tools = currentTools()
    var applyRules by remember(data) { mutableStateOf(false) }
    val changed =
        remember(data, tools.rules, categories, applyRules) {
            if (data.fullJson != null || !applyRules) data
            else
                data.copy(
                    bills =
                        data.bills.map { bill ->
                            val name = tools.match(bill.note, bill.type)
                            if (
                                name != null &&
                                    categories.any { it.type == bill.type && it.name == name }
                            )
                                bill.copy(category = name)
                            else bill
                        }
                )
        }
    val bills =
        remember(range, changed) {
            if (range == null) emptyList() else changed.bills.filter { range.contains(it) }
        }
    val counts =
        remember(changed, categories, rows, range, mode) {
            range?.let { importCounts(changed, categories, rows, it, mode == "replace") }
        }
    val modes = linkedMapOf("append" to "追加账单", "replace" to "替换所选范围")
    if (
        !data.selectionOnly &&
            data.fullJson != null &&
            scope == "all" &&
            type == "all" &&
            currency == "all"
    )
        modes["full"] = "完整恢复（覆盖本地数据）"
    if (data.fullJson != null && scope == "all" && type == "all" && currency == "all")
        modes["merge"] = "跨设备合并恢复"
    if (data.selectionOnly) {
        modes.clear()
        modes["merge"] = "跨设备合并恢复"
    }
    LaunchedEffect(modes.keys) { if (mode !in modes) mode = "append" }
    fun runImport() {
        working = true
        val chosenMode = mode
        val chosenRange = range!!
        val chosenBills = bills.toList()
        val skipExisting = skip
        vm.action("导入") {
            try {
                vm.clearUndo()
                if (chosenMode == "full") {
                    vm.restoreData(data.fullJson!!)
                    vm.message.value = "完整恢复完成"
                } else {
                    val result =
                        vm.localData.importBills(
                            chosenBills,
                            chosenRange,
                            chosenMode == "replace",
                            skipExisting,
                        )
                    vm.message.value = "已导入 ${result.added} 笔，跳过 ${result.skipped} 笔"
                }
                dismiss()
            } finally {
                working = false
            }
        }
    }
    GlassAlertDialog(
        onDismissRequest = { if (!working) dismiss() },
        title = { Text("导入预览") },
        text = {
            Column(
                Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("文件 ${data.totalRows} 笔 · 有效 ${data.bills.size} · 无效 ${data.errors.size}")
                Text(
                    "${data.from ?: "—"} 至 ${data.to ?: "—"}",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (data.fullJson == null && tools.rules.isNotEmpty()) {
                    ConfigSwitch("应用本地分类规则", applyRules) { applyRules = it }
                    if (applyRules) {
                        val hits =
                            remember(changed, range) {
                                changed.bills.filterIndexed { i, b ->
                                    b.category != data.bills[i].category &&
                                        range?.contains(b) == true
                                }
                            }
                        Text("将调整 ${hits.size} 笔分类")
                        hits.take(5).forEach {
                            Text(
                                it.note.take(24) + " → " + it.category,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
                if (data.errors.isNotEmpty()) {
                    TextButton(onClick = { showErrors = !showErrors }) {
                        Text(if (showErrors) "收起无效行" else "查看无效行")
                    }
                    if (showErrors) {
                        data.errors.take(20).forEach {
                            Text(
                                "第${it.line}行：${it.reason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        if (data.errors.size > 20)
                            Text("仅显示前20条错误", style = MaterialTheme.typography.labelSmall)
                    }
                    ConfigSwitch("仅导入有效行（${data.bills.size}笔）", acceptValidRows) {
                        acceptValidRows = it
                    }
                }
                if (!data.selectionOnly)
                    RangeControls(
                        scope,
                        { scope = it },
                        from,
                        to,
                        { from = it },
                        { to = it },
                        type,
                        { type = it },
                        currency,
                        { currency = it },
                        data.bills.map { it.currency }.distinct(),
                        false,
                    )
                counts?.let {
                    if (mode == "full") {
                        Text("完整恢复 ${data.bills.size} 笔")
                        restoreDetails?.let { details ->
                            Text(
                                "回收站 ${details.first} 笔 · 周期记账 ${details.second} 项",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            if (details.third)
                                Text(
                                    "旧备份未包含的回收站或周期记账将清空本地对应数据。",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                        }
                    } else {
                        Text("新增 ${it.new} · 重复 ${it.duplicates} · 筛选排除 ${it.excluded}")
                        Text("将导入 ${it.importing(skip)} 笔")
                        if (mode == "replace")
                            Text(
                                "将替换本地 ${rows.count { row -> range?.contains(row) == true }} 笔",
                                style = MaterialTheme.typography.bodySmall,
                            )
                    }
                }
                if (bills.isNotEmpty()) {
                    TextButton(onClick = { showSamples = !showSamples }) {
                        Text(if (showSamples) "收起账单预览" else "查看账单预览")
                    }
                    if (showSamples) {
                        bills.take(5).forEach { bill ->
                            HorizontalDivider()
                            Text(
                                "${java.time.Instant.ofEpochMilli(bill.occurredAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate()} · ${if (bill.type == "INCOME") "收入" else "支出"}",
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Text(
                                "${bill.category.take(40)} · ${bill.currency} ${Money.text(bill.amount, bill.currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                            )
                            if (bill.note.isNotBlank())
                                Text(
                                    bill.note.take(80),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                )
                        }
                        if (bills.size > 5)
                            Text("仅显示前5笔", style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (!valid) Text("开始日期不能晚于结束日期", color = MaterialTheme.colorScheme.error)
                ConfigChoice("导入方式", mode, modes) { mode = it }
                if (data.hasJournal && mode in setOf("append", "replace"))
                    Text("仅导入账单不会恢复资金流水及退款报销。需要保留关联时，请使用合并或完整恢复。")
                if (mode !in setOf("full", "merge"))
                    ConfigChoice(
                        "重复记录",
                        if (skip) "skip" else "keep",
                        linkedMapOf("skip" to "跳过已有", "keep" to "保留全部"),
                    ) {
                        skip = it == "skip"
                    }
            }
        },
        confirmButton = {
            TextButton(
                enabled =
                    valid &&
                        !working &&
                        (data.errors.isEmpty() || acceptValidRows) &&
                        (mode in setOf("full", "merge") || bills.isNotEmpty()),
                onClick = {
                    when (mode) {
                        "merge" -> review = true
                        "append" -> runImport()
                        else -> confirm = true
                    }
                },
            ) {
                Text(if (working) "处理中" else "导入")
            }
        },
        dismissButton = { TextButton(enabled = !working, onClick = dismiss) { Text("取消") } },
    )
    if (review && data.fullJson != null)
        RestoreReviewDialog(
            vm,
            data.fullJson,
            dismiss = { review = false },
            restored = {
                review = false
                vm.message.value = "备份已合并恢复"
                dismiss()
            },
        )
    if (confirm)
        GlassAlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(if (mode == "full") "覆盖全部本地数据？" else "替换所选范围的账单？") },
            text = {
                Text(
                    if (mode == "full")
                        "资金账户、转账、借贷、退款报销、当前账单、分类、回收站、周期与分期计划、预算、标签模板及备份包含的资料设置将被替换。旧备份未包含的回收站、周期或分期计划、预算或标签模板会清空对应数据，未包含主币种时恢复为CNY。"
                    else "范围外账单将保留。"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirm = false
                        runImport()
                    }
                ) {
                    Text("确认替换")
                }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("取消") } },
        )
}
