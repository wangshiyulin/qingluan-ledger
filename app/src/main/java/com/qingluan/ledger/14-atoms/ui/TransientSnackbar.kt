package com.qingluan.ledger

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import kotlinx.coroutines.withTimeoutOrNull

/** Keep the undo action, but don't let its presence make the message indefinite. */
internal suspend fun showTransientSnackbar(
    host: SnackbarHostState,
    message: String,
    actionLabel: String? = null,
    withDismissAction: Boolean = false,
): SnackbarResult =
    withTimeoutOrNull(3000L) {
        host.showSnackbar(message, actionLabel, withDismissAction, SnackbarDuration.Indefinite)
    } ?: SnackbarResult.Dismissed
