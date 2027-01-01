package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun PreferenceCard(
    label: String,
    image: ImageVector?,
    value: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    dropdown: Boolean = false,
    iconModifier: Modifier = Modifier,
    click: () -> Unit,
) {
    Surface(
        modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else .38f)
            .then(
                if (enabled) Modifier.elasticClickable(click) else Modifier.semantics { disabled() }
            ),
        shape = settingsItemShape(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        ListItem(
            headlineContent = { Text(label) },
            leadingContent =
                if (image == null) null
                else {
                    { Box(iconModifier) { SettingsBadge(image) } }
                },
            trailingContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (value.isNotBlank())
                        Text(
                            value,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    Icon(
                        if (dropdown) Icons.Outlined.ExpandMore else Icons.Outlined.ChevronRight,
                        null,
                        Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            colors =
                ListItemDefaults.colors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent
                ),
        )
    }
}

@Composable
fun SettingsActionCard(
    label: String,
    image: ImageVector,
    click: () -> Unit,
    danger: Boolean = false,
) {
    Surface(
        Modifier.fillMaxWidth().elasticClickable(click),
        shape = settingsItemShape(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        ListItem(
            headlineContent = {
                Text(
                    label,
                    color =
                        if (danger) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurface,
                )
            },
            leadingContent = {
                SettingsBadge(image)
            },
            trailingContent = { Icon(Icons.Outlined.ChevronRight, null) },
            colors =
                ListItemDefaults.colors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent
                ),
        )
    }
}

@Composable
internal fun SettingsBadge(image: ImageVector) {
    Icon(image, null, Modifier.size(24.dp), tint = settingsIconColor())
}
