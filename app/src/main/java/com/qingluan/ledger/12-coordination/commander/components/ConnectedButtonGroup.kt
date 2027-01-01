package com.qingluan.ledger

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun ConnectedButtonGroup(
    options: List<Pair<String, String>>,
    selected: String,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "",
    role: ConnectedRole = ConnectedRole.Primary,
) {
    val colors = MaterialTheme.colorScheme

    val (fill, ink) =
        when (role) {
            ConnectedRole.Primary -> colors.primary to colors.onPrimary
            ConnectedRole.Secondary -> colors.secondary to colors.onSecondary
            ConnectedRole.Tertiary -> colors.tertiary to colors.onTertiary
        }
    val feedback = rememberAppFeedback()
    Row(
        modifier.selectableGroup().tonalSegments(
            options.size,
            options.indexOfFirst { it.first == selected },
            fill,
        ) {
            feedback()
            onSelected(options[it].first)
        }
    ) {
        options.forEach { (key, label) ->
            val active = selected == key
            Box(
                Modifier.weight(1f)
                    .heightIn(min = 48.dp)
                    .then(if (tagPrefix.isEmpty()) Modifier else Modifier.testTag("$tagPrefix$key"))
                    .clip(RoundedCornerShape(50))
                    .selectable(
                        active,
                        role = Role.Tab,
                        interactionSource = null,
                        indication = null,
                        onClick = feedbackClick { onSelected(key) },
                    )
                    .padding(horizontal = 7.dp, vertical = 8.dp),
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (active) ink else colors.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
