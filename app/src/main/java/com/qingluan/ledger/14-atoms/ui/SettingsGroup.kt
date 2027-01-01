package com.qingluan.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

internal val LocalSettingsGroup = staticCompositionLocalOf { false }

private val settingsOuterShape = RoundedCornerShape(22.dp)
private val settingsInnerShape = RoundedCornerShape(0.dp)

/** The group clips the outside corners. Rows share one continuous surface. */
@Composable
internal fun SettingsGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    CompositionLocalProvider(LocalSettingsGroup provides true) {
        Column(
            modifier
                .fillMaxWidth()
                .clip(settingsOuterShape)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .testTag("settings-group"),
            content = content,
        )
    }
}

@Composable
internal fun SettingsHeading(title: String) {
    androidx.compose.material3.Text(
        title,
        Modifier.padding(start = 12.dp, top = 8.dp, bottom = 2.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
    )
}

@Composable
internal fun settingsItemShape(): Shape =
    if (LocalSettingsGroup.current) settingsInnerShape else settingsOuterShape
