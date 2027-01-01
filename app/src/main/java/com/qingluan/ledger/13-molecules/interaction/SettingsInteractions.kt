package com.qingluan.ledger

import androidx.compose.foundation.clickable
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier

@Composable
fun Modifier.elasticClickable(onClick: () -> Unit): Modifier {
    val feedback = rememberAppFeedback()
    return clickable {
        feedback()
        onClick()
    }
}
