package com.qingluan.ledger

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.longPreferencesKey
import java.time.*

@Composable
fun BackupSchedulePage(vm: LedgerViewModel, back: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val prefs = context.autoPrefs()
    val settings = LocalLedgerPrefs.current
    var days by remember { mutableStateOf(prefs.getInt("days", 0).toString()) }
    var dest by remember { mutableStateOf(prefs.getString("destination", "本地")!!) }
    var folder by remember { mutableStateOf(prefs.getString("folder", "")!!) }
    var secret by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var wifi by remember { mutableStateOf(prefs.getBoolean("wifi", true)) }
    var keep by remember { mutableStateOf(prefs.getInt("keep", 0).toString()) }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null)
                vm.action {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                    )
                    folder = uri.toString()
                }
        }
    Column(Modifier.fillMaxSize()) {
        FeatureHeader("自动备份", back, 16.dp)
        Column(
            Modifier.verticalScroll(rememberPageScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SyncCard("加密备份") {
                val last = settings.get(longPreferencesKey("lastBackup"))
                Text(
                    last?.let {
                        "最近成功 · " +
                            Instant.ofEpochMilli(it)
                                .atZone(ZoneId.systemDefault())
                                .toLocalDateTime()
                                .withNano(0)
                                .toString()
                                .replace("T", " ")
                    } ?: "尚无成功备份",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(prefs.getString("status", "")!!, style = MaterialTheme.typography.bodySmall)
                ConfigChoice(
                    "频率",
                    days,
                    linkedMapOf("0" to "关闭", "1" to "每天", "7" to "每周", "30" to "每30天"),
                ) {
                    days = it
                }
                if (days != "0") {
                    ConfigChoice("位置", dest, listOf("本地", "WebDAV", "S3").associateWith { it }) {
                        dest = it
                    }
                    if (dest == "本地")
                        TextButton(onClick = { picker.launch(null) }) {
                            Text(
                                if (folder.isBlank()) "选择目录"
                                else "更换目录 · " + android.net.Uri.parse(folder).lastPathSegment
                            )
                        }
                    else ConfigSwitch("仅非计费网络", wifi) { wifi = it }
                    ConfigChoice(
                        "自动备份保留",
                        keep,
                        linkedMapOf("0" to "不限", "5" to "5 份", "10" to "10 份", "20" to "20 份"),
                    ) {
                        keep = it
                    }
                    OutlinedTextField(
                        secret,
                        { secret = it.take(128) },
                        label = { Text("备份密码") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        confirm,
                        { confirm = it.take(128) },
                        label = { Text("确认密码") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                    Text(
                        "请自行保存密码，换机恢复时需要输入。远程自动备份仅使用已保存的 HTTPS 连接。",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Button(
                    onClick = {
                        vm.action {
                            val enabled = days != "0"
                            if (enabled) {
                                require(secret == confirm) { "密码不一致" }
                                when (dest) {
                                    "本地" -> require(folder.isNotBlank()) { "请选择目录" }
                                    "WebDAV" ->
                                        require(
                                            WebDavStore(context).load()?.collection()?.protocol ==
                                                "https"
                                        ) {
                                            "请先保存 HTTPS WebDAV 连接"
                                        }
                                    else ->
                                        require(S3Store(context).load() != null) { "请先保存 S3 连接" }
                                }
                            }
                            val saved = if (enabled) sealPassword(secret) else null
                            prefs
                                .edit()
                                .putInt("days", days.toInt())
                                .putString("destination", dest)
                                .putString("folder", folder)
                                .putBoolean("wifi", wifi)
                                .putInt("keep", keep.toInt())
                                .putString("secret", saved)
                                .apply()
                            schedule(context, days.toInt(), wifi, dest == "本地")
                            secret = ""
                            confirm = ""
                            back()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("保存")
                }
            }
        }
    }
}
