package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.*

/** Place inside the same Box as the trigger so the menu follows its anchor. */
@Composable
internal fun OptionMenu(
    expanded: Boolean,
    options: Map<String, String>,
    current: String?,
    dismiss: () -> Unit,
    anchorWidth: Dp? = null,
    onSelect: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    AnchoredMenu(
        expanded = expanded,
        onDismissRequest = dismiss,
        modifier =
            (if (anchorWidth != null) Modifier.width(anchorWidth)
                else Modifier.widthIn(min = 152.dp, max = 264.dp))
                .heightIn(max = 296.dp)
                .testTag("option-menu"),
        shape = RoundedCornerShape(20.dp),
        containerColor = colors.surfaceContainerHigh,
    ) {
        options.forEach { (key, label) ->
            val choose = feedbackClick {
                dismiss()
                onSelect(key)
            }
            val active = key == current
            Row(
                Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        if (active) colors.primary.copy(.14f)
                        else androidx.compose.ui.graphics.Color.Transparent
                    )
                    .selectable(active, role = Role.RadioButton) {
                        choose()
                    }
                    .heightIn(min = 42.dp)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    label,
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (active) colors.primary else colors.onSurface,
                )
                if (active)
                    Icon(
                        Icons.Outlined.Check,
                        null,
                        Modifier.size(18.dp),
                        tint = colors.primary,
                    )
            }
        }
    }
}
