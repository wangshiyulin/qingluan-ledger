package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*

@Composable
fun Choice(
    label: String,
    options: Map<String, String>,
    field: String? = null,
    choose: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        if (field != null) FormValue(field, label) { expanded = true }
        else
            TextButton(onClick = { expanded = true }) {
                Text(label, maxLines = 1)
                Icon(Icons.Outlined.ArrowDropDown, null)
            }
        OptionMenu(
            expanded,
            options,
            options.entries.firstOrNull { it.value == label }?.key,
            { expanded = false },
            onSelect = choose,
        )
    }
}

@Composable
fun AccountSelector(
    vm: LedgerViewModel,
    currency: String,
    id: String?,
    field: String? = null,
    choose: (String?) -> Unit,
) {
    val records by vm.journal.collectAsState()
    val available =
        records.accounts().filter { it.currency == currency && (!it.closed || it.uid == id) }
    if (available.isNotEmpty() && field != null)
        PickerField(
            field,
            id.orEmpty(),
            mapOf("" to "无账户") + available.associate { it.uid to it.name },
        ) {
            choose(it.ifBlank { null })
        }
    else if (available.isNotEmpty())
        Choice(
            available.find { it.uid == id }?.name ?: "无账户",
            mapOf("" to "无账户") + available.associate { it.uid to it.name },
            field = field,
        ) {
            choose(it.ifBlank { null })
        }
}

@Composable
fun cash(amount: Long, code: String) =
    code + " " + visibleMoney(amount, code, LocalExperience.current.hideAmounts)
