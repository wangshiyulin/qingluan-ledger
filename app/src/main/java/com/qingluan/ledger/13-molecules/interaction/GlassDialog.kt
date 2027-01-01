package com.qingluan.ledger

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

internal val LocalFormDialog = compositionLocalOf { false }
internal val LocalDialogConfirm = compositionLocalOf { false }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlassAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    text: (@Composable () -> Unit)? = null,
    leadingAction: (@Composable () -> Unit)? = null,
    dismissButton: (@Composable () -> Unit)? = null,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CompositionLocalProvider(LocalSettingsGroup provides false, LocalFormDialog provides true) {
            val indication = androidx.compose.foundation.LocalIndication.current
            val colors = MaterialTheme.colorScheme
            MaterialTheme(
                shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(14.dp))
            ) {
                CompositionLocalProvider(
                    androidx.compose.foundation.LocalIndication provides indication
                ) {
                    Surface(
                        modifier =
                            Modifier.padding(horizontal = 30.dp, vertical = 12.dp)
                                .widthIn(max = 372.dp)
                                .clearFocusOnBlankTap()
                                .fillMaxWidth()
                                .then(modifier)
                                .pageArrival(Unit),
                        shape = RoundedCornerShape(26.dp),
                        color = colors.surfaceContainer,
                        contentColor = colors.onSurface,
                    ) {
                        Column(
                            Modifier.padding(start = 18.dp, top = 15.dp, end = 18.dp, bottom = 8.dp)
                        ) {
                            ProvideTextStyle(
                                MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                                ),
                                title,
                            )
                            if (text != null) {
                                Spacer(Modifier.height(8.dp))
                                Box(Modifier.weight(1f, fill = false).fillMaxWidth()) {
                                    ProvideTextStyle(MaterialTheme.typography.bodyMedium, text)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                leadingAction?.invoke()
                                FlowRow(
                                    Modifier.weight(1f),
                                    horizontalArrangement =
                                        Arrangement.spacedBy(10.dp, Alignment.End),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    dismissButton?.invoke()
                                    CompositionLocalProvider(LocalDialogConfirm provides true) {
                                        confirmButton()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
