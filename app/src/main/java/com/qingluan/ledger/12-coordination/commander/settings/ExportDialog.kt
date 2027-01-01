package com.qingluan.ledger

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ExportDialog(vm: LedgerViewModel, fixedIds: Set<Long>? = null, dismiss: () -> Unit) {
    val rows by vm.rawRows.collectAsState()
    val cats by vm.categories.collectAsState()
    val current by vm.currentExportIds.collectAsState()
    val context = LocalContext.current
    var scope by remember { mutableStateOf("all") }
    var from by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }
    var to by remember { mutableStateOf(LocalDate.now()) }
    var type by remember { mutableStateOf("all") }
    var currency by remember { mutableStateOf("all") }
    var kind by rememberSaveable { mutableStateOf("json") }
    var name by remember { mutableStateOf("青鸾记账-${LocalDate.now()}") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var includePersonal by remember { mutableStateOf(true) }
    var customExport by remember { mutableStateOf(false) }
    var exportSections by remember { mutableStateOf(setOf(BackupSection.BILLS)) }
    var notes by remember { mutableStateOf(true) }
    var tags by remember { mutableStateOf(true) }
    var receipt by remember { mutableStateOf(true) }
    var working by remember { mutableStateOf(false) }
    val valid = from <= to
    val range =
        if (valid)
            TransferRange(
                if (scope == "dates") from else null,
                if (scope == "dates") to else null,
                type,
                currency,
                fixedIds ?: if (scope == "current") current else null,
            )
        else null
    val selected =
        remember(rows, range) {
            if (range == null) emptyList() else rows.filter { range.contains(it) }
        }
    val complete = fixedIds == null && scope == "all" && type == "all" && currency == "all"
    val canExportBackup = complete && kind !in setOf("csv", "xlsx")
    val custom = canExportBackup && customExport
    val picker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/octet-stream")
        ) { uri ->
            if (uri == null) {
                vm.pendingExport = null
                working = false
            } else
                vm.action("导出") {
                    try {
                        val raw = vm.pendingExport ?: error("导出已失效，请重新选择")
                        withContext(Dispatchers.IO) {
                            (context.contentResolver.openOutputStream(uri, "wt") ?: error("无法写入文件"))
                                .use { it.write(raw) }
                        }
                        if (vm.pendingFullBackup) vm.markBackup()
                        vm.message.value = "已导出 ${vm.pendingExportCount} 笔"
                        dismiss()
                    } finally {
                        vm.pendingExport = null
                        working = false
                    }
                }
        }
    GlassAlertDialog(
        onDismissRequest = { if (!working) dismiss() },
        title = { Text(if (fixedIds == null) "导出" else "导出所选账单") },
        text = {
            Column(
                Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ConfigChoice("文件格式", kind, formats) { kind = it }
                if (fixedIds == null)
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
                        rows.map { it.currencyCode }.distinct(),
                        true,
                    )
                if (!custom || BackupSection.BILLS in exportSections)
                    Text(
                        "${selected.size} 笔 · ${selected.map { it.currencyCode }.distinct().joinToString(" / ") { currencyLabel(it) }}"
                    )
                if (!valid) Text("开始日期不能晚于结束日期", color = MaterialTheme.colorScheme.error)
                if (canExportBackup) {
                    ConfigSwitch("完整备份", includePersonal && !custom) {
                        includePersonal = it
                        if (it) customExport = false
                    }
                    ConfigSwitch("自选导出内容", custom) { customExport = it }
                    if (custom) {
                        BackupSection.entries.forEach { section ->
                            ConfigSwitch(section.label, section in exportSections) { enabled ->
                                exportSections =
                                    if (enabled) exportSections + section
                                    else exportSections - section
                            }
                        }
                        Text(
                            "选择账单时同时包含资金账户和关联流水。自选备份仅支持合并恢复。",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                if (kind !in setOf("csv", "xlsx") && !custom && (!complete || !includePersonal))
                    Text(
                        "仅导出所选账单及分类（不含资金账户及关联流水），不包含回收站、周期或分期计划、预算和标签模板。",
                        style = MaterialTheme.typography.bodySmall,
                    )
                if (kind in setOf("csv", "xlsx")) {
                    Text("日期、时间、收支、分类、币种、金额为必需列", style = MaterialTheme.typography.labelSmall)
                    ConfigSwitch("备注列", notes) { notes = it }
                    ConfigSwitch("标签列", tags) { tags = it }
                    ConfigSwitch("票据列", receipt) { receipt = it }
                    if (kind == "xlsx")
                        Text(
                            "仅导出账单。较大的票据保存在工作簿辅助表中，导入时自动还原。",
                            style = MaterialTheme.typography.bodySmall,
                        )
                }
                OutlinedTextField(
                    name,
                    { name = it.take(80).replace('/', '-').replace('\\', '-') },
                    label = { Text("文件名") },
                    singleLine = true,
                )
                if (kind == "encrypted") {
                    OutlinedTextField(
                        password,
                        { password = it.take(128) },
                        label = { Text("密码（至少8位）") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions =
                            androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Password
                            ),
                    )
                    OutlinedTextField(
                        confirmPassword,
                        { confirmPassword = it.take(128) },
                        label = { Text("确认密码") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions =
                            androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Password
                            ),
                    )
                    Text("密码无法找回，请妥善保存。", style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled =
                    valid &&
                        name.isNotBlank() &&
                        !working &&
                        (!custom || exportSections.isNotEmpty()) &&
                        (kind != "encrypted" ||
                            password.length >= 8 && password == confirmPassword),
                onClick = {
                    working = true
                    val secret = password.toCharArray()
                    password = ""
                    confirmPassword = ""
                    val selectedRows = selected.toList()
                    val format = kind
                    val personal = canExportBackup && includePersonal && !custom
                    val sections = exportSections.takeIf { custom }
                    val includeNotes = notes
                    val includeTags = tags
                    val includeReceipt = receipt
                    val filename = name
                    val categories = cats.toList()
                    vm.action("导出") {
                        try {
                            val chosen =
                                if (personal || sections != null) selectedRows
                                else if ((format == "csv" || format == "xlsx") && !includeReceipt)
                                    selectedRows.map { it.copy(receipt = "") }
                                else vm.bills.withReceipts(selectedRows)
                            vm.pendingExport =
                                if (format == "xlsx")
                                    withContext(Dispatchers.Default) {
                                        XlsxTransfer.export(
                                            chosen,
                                            categories,
                                            includeNotes,
                                            includeTags,
                                            includeReceipt,
                                        )
                                    }
                                else {
                                    val raw =
                                        if (format == "csv")
                                            withContext(Dispatchers.Default) {
                                                CsvExport.encode(
                                                    categories,
                                                    chosen,
                                                    includeNotes,
                                                    includeTags,
                                                    includeReceipt,
                                                )
                                            }
                                        else if (sections != null)
                                            vm.localData.exportSelection(sections)
                                        else if (personal) vm.localData.export()
                                        else
                                            withContext(Dispatchers.Default) {
                                                Backup.encode(
                                                    categories,
                                                    chosen.map { it.copy(accountId = null) },
                                                )
                                            }
                                    val text =
                                        if (format == "encrypted")
                                            withContext(Dispatchers.Default) {
                                                BackupCipher.encrypt(raw, secret)
                                            }
                                        else raw
                                    text.toByteArray(Charsets.UTF_8)
                                }
                            require(vm.pendingExport!!.size <= CompleteBackup.MAX_BYTES) {
                                "文件超过64MB，请缩小范围"
                            }
                            vm.pendingFullBackup = personal && format !in setOf("csv", "xlsx")
                            vm.pendingExportCount =
                                if (sections != null && BackupSection.BILLS !in sections) 0
                                else chosen.size
                            picker.launch(
                                filename +
                                    when (format) {
                                        "csv" -> ".csv"
                                        "xlsx" -> ".xlsx"
                                        "encrypted" -> ".qlb"
                                        else -> ".json"
                                    }
                            )
                        } catch (e: Exception) {
                            working = false
                            throw e
                        } finally {
                            secret.fill('\u0000')
                        }
                    }
                },
            ) {
                Text(if (working) "处理中" else "选择保存位置")
            }
        },
        dismissButton = { TextButton(enabled = !working, onClick = dismiss) { Text("取消") } },
    )
}
