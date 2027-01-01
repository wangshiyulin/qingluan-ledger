package com.qingluan.ledger

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract as Docs
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withLock

private data class FolderFile(val name: String, val uri: Uri)

@Composable
internal fun FolderSyncPage(vm: LedgerViewModel, back: () -> Unit) {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val prefs = remember { context.getSharedPreferences("sync-folder", 0) }
    var tree by remember { mutableStateOf(prefs.getString("tree", null)?.let(Uri::parse)) }
    var files by remember { mutableStateOf(listOf<FolderFile>()) }
    var refresh by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<Pair<String, CharArray>?>(null) }
    val recovery = remember { WebDavStore(context.applicationContext) }
    var hasRecovery by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { pending?.second?.fill(' ') } }
    val scope = rememberCoroutineScope()
    fun unlink() {
        val old = tree ?: return
        // Automatic backup can share this persisted Android permission.
        if (context.autoPrefs().getString("folder", "") != old.toString()) {
            runCatching {
                resolver.releasePersistableUriPermission(
                    old,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
        pass = ""
        files = emptyList()
        prefs.edit().remove("tree").apply()
        tree = null
        status = "已断开，原文件保留"
    }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null)
                try {
                    resolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                    )
                    if (tree != uri) unlink()
                    prefs.edit().putString("tree", uri.toString()).apply()
                    tree = uri
                    refresh++
                    status = ""
                } catch (_: Exception) {
                    status = "此文件服务不支持持续读写，请更换文件夹"
                }
        }
    val exportCopy =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/octet-stream")
        ) { uri ->
            if (uri != null)
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            val bytes = recovery.recoveryBytes()
                            requireNotNull(resolver.openOutputStream(uri, "wt")).use {
                                it.write(bytes)
                            }
                        }
                        status = "已导出恢复前副本"
                    } catch (_: Exception) {
                        status = "副本导出失败"
                    }
                }
        }
    LaunchedEffect(tree, refresh) {
        files = emptyList()
        hasRecovery = runCatching { recovery.hasRecovery() }.getOrDefault(false)
        val folder = tree ?: return@LaunchedEffect
        try {
            files =
                withContext(Dispatchers.IO) {
                    val children =
                        Docs.buildChildDocumentsUriUsingTree(folder, Docs.getTreeDocumentId(folder))
                    val columns =
                        arrayOf(Docs.Document.COLUMN_DOCUMENT_ID, Docs.Document.COLUMN_DISPLAY_NAME)
                    requireNotNull(resolver.query(children, columns, null, null, null)).use { cursor
                        ->
                        buildList {
                            while (cursor.moveToNext()) {
                                val name = cursor.getString(1) ?: continue
                                if (WebDavHistory.allowed(name))
                                    add(
                                        FolderFile(
                                            name,
                                            Docs.buildDocumentUriUsingTree(
                                                folder,
                                                cursor.getString(0),
                                            ),
                                        )
                                    )
                            }
                        }
                            .sortedByDescending { it.name }
                    }
                }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            status = "读取失败，请检查同步盘连接或重新授权"
        }
    }
    fun transfer(file: FolderFile?) {
        val folder = tree ?: return
        if (busy) return
        busy = true
        val secret = pass.toCharArray()
        pass = ""
        status = if (file == null) "正在加密并写入…" else "正在读取并校验…"
        scope.launch {
            try {
                fun read(uri: Uri) =
                    requireNotNull(resolver.openInputStream(uri))
                        .use { readTransferBytes(it) }
                        .decodeToString()
                if (file == null) {
                    val raw = ledgerMutex.withLock { vm.localData.export() }
                    withContext(Dispatchers.IO) {
                        val data = BackupCipher.encrypt(raw, secret)
                        val dir =
                            Docs.buildDocumentUriUsingTree(folder, Docs.getTreeDocumentId(folder))
                        val uri =
                            requireNotNull(
                                Docs.createDocument(
                                    resolver,
                                    dir,
                                    "application/octet-stream",
                                    WebDavHistory.filename(),
                                )
                            )
                        requireNotNull(resolver.openOutputStream(uri, "wt")).use {
                            it.write(data.toByteArray())
                        }
                        check(read(uri) == data)
                    }
                    status = "已写入并校验，请等待同步盘完成传输"
                    refresh++
                } else {
                    val raw =
                        withContext(Dispatchers.IO) {
                            BackupCipher.decrypt(read(file.uri), secret).also {
                                require(CompleteBackup.decode(it).personal != null)
                            }
                        }
                    pending = raw to secret.copyOf()
                    status = "已校验，等待确认"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                status = if (file == null) "写入或回读校验失败，请检查文件服务及可用空间" else "读取失败，请检查密码和文件完整性"
            } finally {
                secret.fill(' ')
                busy = false
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        FeatureHeader("共享文件夹", back)
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "选择由 Syncthing、FolderSync 等工具同步的目录，或系统文件选择器支持的云盘。先在另一台设备写入，再在此刷新、预览并合并。不会自动覆盖账本。",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            item {
                Row {
                    Button({ picker.launch(tree) }, enabled = !busy) {
                        Text(if (tree == null) "选择文件夹" else "更换文件夹")
                    }
                    if (tree != null)
                        TextButton(
                            {
                                refresh++
                                status = ""
                            },
                            enabled = !busy,
                        ) {
                            Text("刷新")
                        }
                    if (tree != null) TextButton({ unlink() }, enabled = !busy) { Text("断开") }
                }
            }
            if (tree != null) {
                item {
                    Text(
                        tree?.let { Docs.getTreeDocumentId(it).substringAfterLast('/') }.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                item {
                    OutlinedTextField(
                        pass,
                        { pass = it.take(128) },
                        Modifier.fillMaxWidth(),
                        label = { Text("备份密码（8–128 位）") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    )
                }
                item {
                    Button(
                        { transfer(null) },
                        Modifier.fillMaxWidth(),
                        enabled = !busy && pass.length >= 8,
                    ) {
                        Text("加密写入新副本")
                    }
                }
            }
            if (status.isNotEmpty())
                item { Text(status, color = MaterialTheme.colorScheme.primary) }
            if (hasRecovery)
                item {
                    TextButton({ exportCopy.launch("ledger-before-restore.qlb") }) {
                        Text("导出恢复前副本")
                    }
                }
            if (tree != null) item { SettingsHeading("可合并副本 · ${files.size}") }
            items(files, key = { it.uri.toString() }) { file ->
                val stamp =
                    java.time.Instant.ofEpochMilli(WebDavHistory.timestamp(file.name))
                        .atZone(java.time.ZoneId.systemDefault())
                        .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                OutlinedButton(
                    { transfer(file) },
                    Modifier.fillMaxWidth(),
                    enabled = !busy && pass.length >= 8,
                ) {
                    Text(if (file.name == WebDavHistory.LEGACY) "预览旧版备份" else "$stamp · 预览合并")
                }
            }
        }
    }
    pending?.let { snapshot ->
        fun clear() {
            snapshot.second.fill(' ')
            pending = null
        }
        RestoreReviewDialog(
            vm,
            snapshot.first,
            dismiss = {
                clear()
                status = ""
            },
            beforeRestore = {
                val raw = vm.localData.export()
                val key = snapshot.second.copyOf()
                try {
                    recovery.preserve(
                        withContext(Dispatchers.Default) { BackupCipher.encrypt(raw, key) }
                    )
                    hasRecovery = true
                } finally {
                    key.fill(' ')
                }
            },
            restored = {
                clear()
                status = "已恢复，保留恢复前副本"
            },
        )
    }
}
