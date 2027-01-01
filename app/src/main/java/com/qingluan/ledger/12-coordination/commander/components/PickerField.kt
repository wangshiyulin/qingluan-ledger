package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
internal fun PickerField(
    label: String,
    value: String,
    choices: Map<String, String>,
    selected: Set<String>? = null,
    display: String = choices[value] ?: value,
    change: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    Box(Modifier.fillMaxWidth()) {
        FormValue(label, display) {
            focus.clearFocus()
            keyboard?.hide()
            open = true
        }
        if (label.endsWith("分类") && open) {
            CategoryDrop(
                choices,
                selected ?: setOf(value),
                { open = false },
                selected != null,
            ) {
                if (selected == null) open = false
                change(it)
            }
        } else if (!label.endsWith("分类") && choices.size <= 8 && selected == null) {
            OptionMenu(open, choices, value, { open = false }, onSelect = change)
        } else if (open) {
            var query by remember { mutableStateOf("") }
            val filtered =
                remember(query, choices) {
                    choices.entries.filter { it.value.contains(query, true) }
                }
            val colors = MaterialTheme.colorScheme
            AnchoredMenu(
                true,
                { open = false },
                modifier = Modifier.width(242.dp).testTag("field-menu"),
                shape = RoundedCornerShape(20.dp),
                containerColor = colors.surfaceContainerHigh,
            ) {
                if (choices.size > 16)
                    OutlinedTextField(
                        query,
                        { query = it },
                        Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                        placeholder = { Text("搜索$label") },
                        singleLine = true,
                    )
                if (filtered.isEmpty()) Text("无匹配项", Modifier.padding(16.dp))
                else
                    LazyColumn(Modifier.size(242.dp, minOf(222.dp, 44.dp * filtered.size))) {
                        items(filtered, key = { it.key }) { (key, name) ->
                            val active = selected?.contains(key) ?: (value == key)
                            Row(
                                Modifier.fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (active) colors.secondaryContainer
                                        else colors.surfaceContainerHigh
                                    )
                                    .selectable(
                                        active,
                                        role =
                                            if (selected == null) Role.RadioButton
                                            else Role.Checkbox,
                                    ) {
                                        if (selected == null) open = false
                                        change(key)
                                    }
                                    .heightIn(min = 42.dp)
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    name,
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                if (active) Icon(Icons.Outlined.Check, null, Modifier.size(18.dp))
                            }
                        }
                    }
                if (selected != null)
                    TextButton(
                        onClick = { open = false },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text("完成")
                    }
            }
        }
    }
}

@Composable
internal fun CurrencyField(
    code: String,
    all: Boolean = false,
    codes: List<String>? = null,
    change: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    Box(Modifier.fillMaxWidth()) {
        FormValue("币种", if (code == "all") "所有币种" else currencyLabel(code)) {
            focus.clearFocus()
            open = true
        }
        if (open) CurrencyPicker(code, { open = false }, all, codes, choose = change)
    }
}

@Composable
internal fun DateField(label: String, date: LocalDate, change: (LocalDate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FormValue(label, date.toString()) { open = true }
        if (open)
            AppDateDialog(date, { open = false }) {
                change(it)
                open = false
            }
    }
}

@Composable
internal fun CategoryDrop(
    choices: Map<String, String>,
    active: Set<String>,
    dismiss: () -> Unit,
    multi: Boolean,
    width: androidx.compose.ui.unit.Dp = 268.dp,
    change: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }
    val rows =
        remember(query, choices) {
            choices.entries.filter { it.value.contains(query, true) }.chunked(2)
        }
    AnchoredMenu(
        true,
        dismiss,
        modifier = Modifier.width(width).testTag("field-menu"),
        shape = RoundedCornerShape(22.dp),
        containerColor = colors.surfaceContainerHigh,
    ) {
        if (choices.size > 16)
            OutlinedTextField(
                query,
                { query = it },
                Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                singleLine = true,
                placeholder = { Text("搜索分类") },
            )
        if (rows.isEmpty()) Text("无匹配项", Modifier.padding(14.dp))
        else
            key(query) {
                LazyColumn(Modifier.size(width, 48.dp * minOf(5, rows.size))) {
                    items(rows) { pair ->
                        Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 6.dp)) {
                            pair.forEach { (id, name) ->
                                val checked = id in active
                                Row(
                                    Modifier.weight(1f)
                                        .fillMaxHeight()
                                        .padding(2.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (checked) colors.primaryContainer
                                            else colors.surfaceContainer
                                        )
                                        .selectable(
                                            checked,
                                            role = if (multi) Role.Checkbox else Role.RadioButton,
                                        ) {
                                            change(id)
                                        }
                                        .padding(horizontal = if (width < 220.dp) 4.dp else 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        name,
                                        Modifier.weight(1f),
                                        color =
                                            if (checked) colors.onPrimaryContainer
                                            else colors.onSurface,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = if (width < 220.dp) 2 else 1,
                                        overflow =
                                            androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    )
                                    if (checked && width >= 220.dp)
                                        Icon(
                                            Icons.Outlined.Check,
                                            null,
                                            Modifier.size(16.dp),
                                            tint = colors.onPrimaryContainer,
                                        )
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        if (multi) TextButton(dismiss, Modifier.align(Alignment.End)) { Text("完成") }
    }
}
