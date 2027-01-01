package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.dp
import org.json.JSONObject

@Composable
fun TrashPage(vm: LedgerViewModel, back: () -> Unit) {
    val feedback = rememberAppFeedback()
    val records by vm.trash.collectAsState()
    val retention by vm.trashRetentionDays.collectAsState()
    var deleting by remember { mutableStateOf<Set<Long>?>(null) }
    var restoring by remember { mutableStateOf<Set<Long>?>(null) }
    var keep by remember { mutableStateOf<Int?>(null) }
    Column(Modifier.fillMaxSize()) {
        FeatureHeader("回收站", back, 16.dp)
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            item {
                ConfigChoice(
                    "保留期限",
                    retention.toString(),
                    linkedMapOf("7" to "7天", "30" to "30天", "90" to "90天", "0" to "永久保留"),
                ) { days ->
                    val value = days.toInt()
                    if (
                        value > 0 &&
                            records.any {
                                it.deletedAt < System.currentTimeMillis() - value * 86400000L
                            }
                    )
                        keep = value
                    else vm.retention(value)
                }
            }
            if (records.isNotEmpty())
                item {
                    ActionStrip(
                        CardAction("恢复全部") {
                            feedback()
                            restoring = records.map { it.id }.toSet()
                        },
                        CardAction("清空回收站", danger = true) {
                            feedback()
                            deleting = records.map { it.id }.toSet()
                        },
                    )
                }
            if (records.isEmpty())
                item {
                    EmptyPage("回收站为空")
                }
            items(records, key = { it.id }) { record ->
                val entry = remember(record) { ArchiveJson.entry(JSONObject(record.entryJson)) }
                val archivedCategory =
                    remember(record, entry.categoryId) {
                        listOf(
                            Category(
                                id = entry.categoryId,
                                name = record.categoryName,
                                type = entry.type,
                                iconKey = record.iconKey,
                            )
                        )
                    }
                CompositionLocalProvider(LocalCategoryIndex provides emptyMap()) {
                    EntryRow(
                        entry,
                        archivedCategory,
                        onClick = null,
                        onLongClick = null,
                        trailing = {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = {
                                        feedback()
                                        vm.restoreArchived(setOf(record.id))
                                    },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(Icons.Outlined.Restore, "恢复账单", Modifier.size(20.dp))
                                }
                                IconButton(
                                    onClick = {
                                        feedback()
                                        deleting = setOf(record.id)
                                    },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        "彻底删除账单",
                                        Modifier.size(20.dp),
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }
    }
    deleting?.let { ids ->
        GlassAlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("彻底删除 ${ids.size} 笔账单？") },
            text = { Text("此操作无法从回收站恢复，票据也将删除。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        feedback()
                        vm.permanentlyDelete(ids)
                        deleting = null
                    }
                ) {
                    Text("彻底删除")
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
    restoring?.let { ids ->
        GlassAlertDialog(
            onDismissRequest = { restoring = null },
            title = { Text("恢复 ${ids.size} 笔账单？") },
            text = { Text("原分类已删除时会重新创建相应分类。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        feedback()
                        vm.restoreArchived(ids)
                        restoring = null
                    }
                ) {
                    Text("恢复")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        feedback()
                        restoring = null
                    }
                ) {
                    Text("取消")
                }
            },
        )
    }
    keep?.let { days ->
        GlassAlertDialog(
            onDismissRequest = { keep = null },
            title = { Text("保留 $days 天？") },
            text = { Text("超过期限的回收站记录将被彻底删除。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        feedback()
                        vm.retention(days)
                        keep = null
                    }
                ) {
                    Text("应用")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        feedback()
                        keep = null
                    }
                ) {
                    Text("取消")
                }
            },
        )
    }
}
