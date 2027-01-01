package com.qingluan.ledger

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp

/** Leave room for dialog insets and the keyboard in compact landscape windows. */
@Composable
fun dialogContentMaxHeight() =
    (with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } - 160.dp)
        .coerceAtLeast(96.dp)
