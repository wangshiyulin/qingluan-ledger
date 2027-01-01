package com.qingluan.ledger

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector

@Composable
internal fun AppearanceMenu(
    label: String,
    icon: ImageVector,
    value: String,
    options: Map<String, String>,
    modifier: Modifier = Modifier,
    select: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        PreferenceCard(
            label,
            icon,
            options[value].orEmpty(),
            iconModifier = modifier,
            dropdown = true,
        ) {
            expanded = true
        }
        OptionMenu(expanded, options, value, { expanded = false }, onSelect = select)
    }
}
