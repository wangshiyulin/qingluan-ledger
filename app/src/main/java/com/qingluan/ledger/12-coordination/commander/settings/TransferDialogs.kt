package com.qingluan.ledger

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun TransferTools(vm: LedgerViewModel) {
    var export by rememberSaveable { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var kind by rememberSaveable { mutableStateOf("json") }
    var password by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<ImportPreview?>(null) }
    val context = LocalContext.current
    var mapping by remember { mutableStateOf(false) }
    var table by remember { mutableStateOf<List<CsvImport.ParsedRow>?>(null) }
    table?.let {
        MappingDialog(vm, it, kind, { table = null }) {
            preview = it
            table = null
        }
    }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                val format = kind
                val secret = password.toCharArray()
                password = ""
                importing = false
                vm.action("导入") {
                    try {
                        val raw =
                            withContext(Dispatchers.IO) {
                                (context.contentResolver.openInputStream(uri) ?: error("无法读取文件"))
                                    .use { readTransferBytes(it) }
                            }
                        if (mapping && format in listOf("xlsx", "csv")) {
                            table =
                                withContext(Dispatchers.Default) {
                                    val csv =
                                        if (format == "xlsx") XlsxTransfer.asCsv(raw)
                                        else
                                            raw.decodeToString().let {
                                                if (it.contains('�'))
                                                    String(raw, charset("GB18030"))
                                                else it
                                            }
                                    CsvImport.parse(csv).also { require(it.size > 1) { "未找到表格数据" } }
                                }
                        } else
                            preview =
                                withContext(Dispatchers.Default) {
                                    decodeTransfer(raw, format, secret)
                                }
                    } finally {
                        secret.fill('\u0000')
                    }
                }
            }
        }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsTile("导出", Icons.Outlined.UploadFile, { export = true })
        SettingsTile("导入", Icons.Outlined.FileDownload, { importing = true }, true)
    }
    if (export) ExportDialog(vm, dismiss = { export = false })
    if (importing)
        GlassAlertDialog(
            onDismissRequest = {
                importing = false
                password = ""
            },
            title = { Text("导入") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ConfigChoice("文件格式", kind, formats) { kind = it }
                    if (kind in listOf("xlsx", "csv"))
                        ConfigSwitch("自定义列 · 微信 / 支付宝", mapping) { mapping = it }
                    if (kind == "encrypted")
                        OutlinedTextField(
                            password,
                            { password = it.take(128) },
                            label = { Text("备份密码") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions =
                                androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType =
                                        androidx.compose.ui.text.input.KeyboardType.Password
                                ),
                        )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = kind != "encrypted" || password.length >= 8,
                    onClick = {
                        picker.launch(
                            if (kind == "xlsx")
                                arrayOf(
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "application/octet-stream",
                                )
                            else if (kind == "csv")
                                arrayOf(
                                    "text/*",
                                    "application/csv",
                                    "application/vnd.ms-excel",
                                    "application/octet-stream",
                                )
                            else
                                arrayOf(
                                    "application/json",
                                    "application/octet-stream",
                                    "text/plain",
                                )
                        )
                    },
                ) {
                    Text("选择文件")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        importing = false
                        password = ""
                    }
                ) {
                    Text("取消")
                }
            },
        )
    preview?.let { data -> ImportDialog(vm, data) { preview = null } }
}
