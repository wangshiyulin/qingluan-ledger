package com.qingluan.ledger

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.dp

internal val LocalEntryClose = staticCompositionLocalOf<() -> Unit> { {} }

@Composable
fun EntrySheet(dismiss: () -> Unit, content: @Composable () -> Unit) {
    androidx.activity.compose.BackHandler(onBack = dismiss)
    CompositionLocalProvider(
        LocalEntryClose provides dismiss,
        androidx.compose.material3.LocalContentColor provides
            androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
    ) {
        Box(
            Modifier.fillMaxSize().ledgerBackdrop().clearFocusOnBlankTap().safeDrawingPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(Modifier.widthIn(max = 600.dp).fillMaxSize().pageArrival(Unit)) {
                content()
            }
        }
    }
}
