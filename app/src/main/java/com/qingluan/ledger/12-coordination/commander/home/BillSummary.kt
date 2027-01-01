package com.qingluan.ledger

import android.app.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*
import java.time.*

@Composable
fun Summary(rows: List<Entry>, cats: List<Category> = emptyList()) {
    val fallback = LocalCurrency.current
    val groups =
        remember(rows, cats, fallback) {
            currencyGroups(rows, fallback).mapValues { (_, entries) ->
                statisticsEntries(entries, cats)
            }
        }
    Column {
        groups.forEach { (code, entries) ->
            CompositionLocalProvider(LocalCurrency provides code) {
                if (code != "CNY" || groups.size > 1)
                    Text(currencyLabel(code), style = MaterialTheme.typography.labelSmall)
                CurrencySummary(entries)
            }
        }
    }
}

@Composable
private fun CurrencySummary(rows: List<Entry>) {
    val currency = LocalCurrency.current
    val t = totals(rows)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(
                Triple("收入", displayMoney(t.income, currency), entryAccent(1)),
                Triple("支出", displayMoney(t.expense, currency), spendingColor()),
                Triple(
                    "结余",
                    displayMoney(t.balance, currency),
                    MaterialTheme.colorScheme.onSurface,
                ),
            )
            .forEach { (label, value, color) ->
                Column(Modifier.weight(1f)) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        value,
                        style = MaterialTheme.typography.titleMedium,
                        color = color,
                        maxLines =
                            if (
                                androidx.compose.ui.platform.LocalDensity.current.fontScale *
                                    LocalAppearance.current.scale >= 1.4f
                            )
                                Int.MAX_VALUE
                            else 1,
                    )
                }
            }
    }
}

@Composable
fun DateButton(date: LocalDate, onChange: (LocalDate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) {
            Text(date.toString())
            Icon(Icons.Outlined.ExpandMore, null)
        }
        if (open) AppDateDialog(date, { open = false }, onChange)
    }
}
