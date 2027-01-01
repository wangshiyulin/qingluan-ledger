package com.qingluan.ledger

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/** Settings illustrations stay neutral; dark mode uses white, light mode stays readable. */
@Composable
internal fun settingsIconColor(): androidx.compose.ui.graphics.Color =
    if (LocalDarkAppearance.current) androidx.compose.ui.graphics.Color.White
    else MaterialTheme.colorScheme.onSurface
