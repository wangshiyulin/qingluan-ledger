package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
fun ConfigChoice(
    label: String,
    value: String,
    choices: Map<String, String>,
    columns: Int = 1,
    update: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val feedback = rememberAppFeedback()
    if (LocalFormDialog.current || label.endsWith("分类")) {
        PickerField(label, value, choices) {
            if (it != value) {
                feedback()
                update(it)
            }
        }
        return
    }
    val compact = choices.size in 1..7
    Box {
        Surface(
            shape = settingsItemShape(),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            ListItem(
                modifier =
                    Modifier.clickable {
                        feedback()
                        open = true
                    },
                headlineContent = { Text(label) },
                trailingContent = {
                    Text(choices[value] ?: value, style = MaterialTheme.typography.labelMedium)
                },
                colors =
                    ListItemDefaults.colors(
                        containerColor = androidx.compose.ui.graphics.Color.Transparent
                    ),
            )
        }
        if (compact)
            OptionMenu(open, choices, value, { open = false }) { key ->
                if (key != value) {
                    feedback()
                    update(key)
                }
            }
    }
    if (open && !compact)
        GlassAlertDialog(
            onDismissRequest = { open = false },
            title = { Text(label) },
            text = {
                Column(
                    Modifier.heightIn(max = minOf(380.dp, dialogContentMaxHeight()))
                        .verticalScroll(rememberScrollState())
                ) {
                    choices.entries.toList().chunked(columns.coerceAtLeast(1)).forEach { group ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            group.forEach { (key, name) ->
                                val selected = key == value
                                Surface(
                                    modifier =
                                        Modifier.weight(1f).padding(vertical = 3.dp).selectable(
                                            selected,
                                            role = Role.RadioButton,
                                        ) {
                                            if (!selected) feedback()
                                            update(key)
                                            open = false
                                        },
                                    shape =
                                        androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                    color =
                                        if (selected) MaterialTheme.colorScheme.secondaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border =
                                        if (columns > 1)
                                            BorderStroke(
                                                1.dp,
                                                if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.outlineVariant,
                                            )
                                        else null,
                                ) {
                                    Row(
                                        Modifier.heightIn(min = 48.dp)
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement =
                                            if (columns > 1) Arrangement.Center
                                            else Arrangement.Start,
                                    ) {
                                        if (columns == 1) RadioButton(selected, null)
                                        Text(name, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                            repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("取消") } },
        )
}

@Composable
fun ConfigSwitch(
    label: String,
    value: Boolean,
    modifier: Modifier = Modifier,
    image: androidx.compose.ui.graphics.vector.ImageVector? = null,
    update: (Boolean) -> Unit,
) {
    val feedback = rememberAppFeedback()
    Surface(shape = settingsItemShape(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        ListItem(
            modifier =
                modifier.toggleable(
                    value,
                    role = Role.Switch,
                    onValueChange = {
                        feedback()
                        update(it)
                    },
                ),
            headlineContent = { Text(label) },
            leadingContent =
                if (image == null) null
                else {
                    { Icon(image, null, tint = settingsIconColor()) }
                },
            trailingContent = { Switch(value, null) },
            colors =
                ListItemDefaults.colors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent
                ),
        )
    }
}
