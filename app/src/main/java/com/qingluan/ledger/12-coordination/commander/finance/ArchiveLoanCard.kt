package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.dp
import java.time.*

@Composable
internal fun ArchiveLoanCard(
    loan: Movement,
    payments: List<Movement>,
    edit: (Movement) -> Unit,
    unarchive: () -> Unit,
    delete: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val accent = decorAccent(if (loan.kind == "lend") 1 else 0)
    fun date(m: Movement) =
        Instant.ofEpochMilli(m.time).atZone(ZoneId.systemDefault()).toLocalDate()
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceContainerLow,
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth().elasticClickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier.size(42.dp).background(accent.copy(.13f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (loan.kind == "lend") Icons.Outlined.NorthEast
                        else Icons.Outlined.SouthWest,
                        null,
                        tint = accent,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        loan.name.ifBlank { movementNames.getValue(loan.kind) },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        movementNames.getValue(loan.kind) +
                            " · " +
                            date(payments.maxByOrNull { it.time } ?: loan) +
                            " 结清",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Icon(
                    if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    "还款明细",
                    tint = colors.onSurfaceVariant,
                )
            }
            Text(
                cash(loan.amount, loan.currency),
                Modifier.padding(top = 16.dp, bottom = 8.dp),
                style = MaterialTheme.typography.headlineSmall,
            )
            if (expanded) {
                Column(Modifier.pageArrival(loan.uid)) {
                    TextButton({ edit(loan) }) { Text("${date(loan)} · 编辑原借贷") }
                    payments
                        .sortedBy { it.time }
                        .forEach { p ->
                            Row(
                                Modifier.fillMaxWidth().elasticClickable { edit(p) }.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(date(p).toString(), color = colors.onSurfaceVariant)
                                Text(cash(p.amount, p.currency))
                            }
                        }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton({ expanded = !expanded }) { Text("${payments.size} 笔归还") }
                Spacer(Modifier.weight(1f))
                TextButton(unarchive) { Text("移出归档") }
                IconButton({ confirm = true }) {
                    Icon(Icons.Outlined.DeleteOutline, "删除借贷", tint = colors.error)
                }
            }
        }
    }
    if (confirm)
        GlassAlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("删除这笔借贷？") },
            text = { Text("将永久删除「${loan.name}」及 ${payments.size} 笔关联还款，并重新计算涉及的账户余额。此操作无法撤销。") },
            confirmButton = {
                TextButton({
                    confirm = false
                    delete()
                }) {
                    Text("确认删除", color = colors.error)
                }
            },
            dismissButton = { TextButton({ confirm = false }) { Text("取消") } },
        )
}
