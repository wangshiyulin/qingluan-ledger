package com.qingluan.ledger

import androidx.compose.animation.core.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal data class CardAction(
    val label: String,
    val danger: Boolean = false,
    val primary: Boolean = false,
    val invoke: () -> Unit,
)

@Composable
internal fun ActionStrip(vararg actions: CardAction, enabled: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        actions.forEachIndexed { index, action ->
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            val inner by
                animateDpAsState(
                    if (pressed) 18.dp else 5.dp,
                    if (motionAllowed(LocalEffects.current)) spring(.8f, 600f) else snap(),
                    label = "action corners",
                )
            val start = if (index == 0) 16.dp else inner
            val end = if (index == actions.lastIndex) 16.dp else inner
            Button(
                onClick = action.invoke,
                enabled = enabled,
                interactionSource = source,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).fillMaxHeight(),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                shape = RoundedCornerShape(start, end, end, start),
                elevation = null,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor =
                            if (action.primary) colors.primaryContainer
                            else colors.surfaceContainerHigh,
                        contentColor =
                            when {
                                action.danger -> colors.error
                                action.primary -> colors.onPrimaryContainer
                                else -> colors.onSurface
                            },
                    ),
            ) {
                Text(action.label, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
internal fun PlanActions(
    enabled: Boolean,
    complete: Boolean = false,
    due: Boolean,
    edit: () -> Unit,
    toggle: () -> Unit,
    delete: () -> Unit,
    confirm: () -> Unit,
    skip: (() -> Unit)? = null,
) {
    Spacer(Modifier.height(4.dp))
    val editAction = CardAction("编辑", invoke = edit)
    val deleteAction = CardAction("删除", danger = true, invoke = delete)
    if (complete) ActionStrip(editAction, deleteAction)
    else
        ActionStrip(
            editAction,
            CardAction(if (enabled) "暂停" else "启用", invoke = toggle),
            deleteAction,
        )
    if (due) {
        if (skip == null) ActionStrip(CardAction("确认本期入账", primary = true, invoke = confirm))
        else
            ActionStrip(
                CardAction("确认入账", primary = true, invoke = confirm),
                CardAction("跳过本期", invoke = skip),
            )
    }
}
