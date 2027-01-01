package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.dp

@Composable
fun FeatureHeader(
    title: String,
    back: (() -> Unit)?,
    inset: androidx.compose.ui.unit.Dp = 16.dp,
    action: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = if (back == null) 72.dp else 48.dp)
            .padding(start = inset, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (back != null) PageBackButton(onClick = back)
        Text(
            title,
            Modifier.weight(1f).offset(x = if (back != null) 6.dp else 0.dp),
            style =
                if (back == null) MaterialTheme.typography.headlineSmall
                else MaterialTheme.typography.titleMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
        )
        action?.invoke(this)
    }
}
