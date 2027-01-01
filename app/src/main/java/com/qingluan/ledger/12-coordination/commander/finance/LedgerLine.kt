package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

@Composable
fun LedgerLine(
    title: String,
    subtitle: String,
    right: String,
    badge: Movement? = null,
    click: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier =
            Modifier.fillMaxWidth()
                .then(if (click != null) Modifier.clickable(onClick = click) else Modifier),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (badge != null) {
                val scheme = MaterialTheme.colorScheme
                val tones =
                    categoryTones(badge.colorKey, scheme, scheme.background.luminance() < .5f)
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = tones.container,
                    contentColor = tones.onContainer,
                ) {
                    Icon(icon(badge.iconKey), null, Modifier.padding(9.dp).size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title)
                if (subtitle.isNotBlank())
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
            }
            Text(right, style = MaterialTheme.typography.labelLarge)
        }
    }
}
