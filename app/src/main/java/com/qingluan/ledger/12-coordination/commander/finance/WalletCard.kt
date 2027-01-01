package com.qingluan.ledger

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
internal fun WalletCard(
    a: Movement,
    balance: Long?,
    expanded: Boolean,
    front: Boolean,
    modifier: Modifier,
    stacked: Boolean,
    depth: Int,
    active: Boolean,
    flip: ((Int) -> Unit)?,
    open: (() -> Unit)?,
) {
    val metadata =
        listOfNotNull(
                if (a.closed) "已停用" else null,
                a.accountType.takeIf { it.isNotBlank() } ?: if (expanded || front) "账户余额" else null,
                if (!expanded && !front) a.currency else null,
                a.lastFour.takeIf { it.isNotBlank() }?.let { "•• $it" },
            )
            .joinToString(" · ")
    val card = a.finish()
    val ink = card.ink
    val motion = motionAllowed(LocalEffects.current)
    val shape = RoundedCornerShape(23.dp)
    val tucked = stacked && depth > 0
    val shrink =
        animateFloatAsState(
            if (tucked) 1f else 0f,
            if (motion) spring(.92f, 395f) else snap(),
            label = "stack",
        )
    val overlap =
        animateDpAsState(
            if (expanded || front || stacked && !tucked) 0.dp else 32.dp,
            if (motion) spring(.92f, 435f) else snap(),
            label = "card overlap",
        )
    val latestFlip by rememberUpdatedState(flip)
    val swipe = remember { mutableFloatStateOf(0f) }
    val shift =
        animateFloatAsState(
            swipe.floatValue,
            if (motion) spring(.86f, 950f) else snap(),
            label = "swipe",
        )
    val gesture =
        if (flip == null) Modifier
        else
            Modifier.pointerInput(a.uid) {
                var distance = 0f
                try {
                    detectHorizontalDragGestures(
                        onDragStart = { distance = 0f },
                        onDragCancel = { swipe.floatValue = 0f },
                        onDragEnd = {
                            swipe.floatValue = 0f
                            if (kotlin.math.abs(distance) > size.width * .17f)
                                latestFlip?.invoke(if (distance < 0) 1 else -1)
                        },
                    ) { _, dx ->
                        distance += dx
                        if (motion) swipe.floatValue = (distance / size.width).coerceIn(-1f, 1f)
                    }
                } finally {
                    swipe.floatValue = 0f
                }
            }
    val lift =
        animateFloatAsState(
            if (expanded || front) 1f else 0f,
            if (motion) spring(.88f, 405f) else snap(),
            label = "wallet reveal",
        )
    val inset =
        animateDpAsState(
            if (stacked) (5 + depth * 3).dp else 0.dp,
            if (motion) spring(.92f, 415f) else snap(),
            label = "perspective",
        )
    val value =
        balance?.let { visibleMoney(it, a.currency, LocalExperience.current.hideAmounts) } ?: "—"
    val finish = remember(card, a.pearl) { card.brush(a.pearl) }
    Box(
        modifier
            .fillMaxWidth()
            .then(gesture)
            .graphicsLayer {
                translationX = size.width * shift.value * .24f
                rotationZ = shift.value * 4f
            }
            .then(
                if (tucked) Modifier.clearAndSetSemantics {}
                else if (open == null) Modifier
                else Modifier.testTag("wallet-" + a.uid).elasticClickable(open)
            )
            .layout { measurable, constraints ->
                val side = inset.value.roundToPx()
                val card =
                    measurable.measure(
                        constraints.copy(
                            minWidth = 0,
                            maxWidth = (constraints.maxWidth - 2 * side).coerceAtLeast(1),
                        )
                    )
                // Keep the physical lower corners on the moving card throughout the animation.
                val shown = card.height - overlap.value.coerceIn(0.dp, 32.dp).roundToPx()
                val height = shown.coerceAtLeast(1)
                layout(constraints.maxWidth, height) { card.placeRelative(side, 0) }
            }
    ) {
        Column(
            Modifier.fillMaxWidth()
                .clip(shape)
                .background(finish)
                .layout { measurable, constraints ->
                    val content = measurable.measure(constraints)
                    val collapse = shrink.value.coerceIn(0f, 1f)
                    val lip = overlap.value.coerceIn(0.dp, 32.dp).roundToPx() + 1
                    val height = (content.height * (1f - collapse) + lip * collapse).roundToInt()
                    layout(content.width, height) { content.placeRelative(0, 0) }
                }
                .graphicsLayer { alpha = (1f - shrink.value * 1.45f).coerceIn(0f, 1f) }
                .padding(horizontal = 16.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                AccountMark(a, ink)
                Column(Modifier.weight(1f)) {
                    Text(
                        a.name.ifBlank { "我的账户" },
                        color = ink,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!expanded && !front)
                        Text(
                            metadata,
                            style = MaterialTheme.typography.labelSmall,
                            color = ink.copy(.86f),
                        )
                }
                if (!expanded && !front && !stacked)
                    Text(
                        value,
                        Modifier.widthIn(max = 136.dp),
                        color = ink,
                        style = MaterialTheme.typography.titleSmall,
                    )
                else if (!stacked)
                    Text(
                        a.currency,
                        Modifier.background(ink.copy(.13f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        color = ink,
                        style = MaterialTheme.typography.labelLarge,
                    )
            }
            Box(
                Modifier.fillMaxWidth()
                    .height(
                        111.dp * lift.value.coerceIn(0f, 1f) + overlap.value.coerceIn(0.dp, 32.dp)
                    )
                    .clipToBounds()
                    .graphicsLayer { alpha = lift.value.coerceIn(0f, 1f) }
            ) {
                Column(
                    Modifier.fillMaxWidth().requiredHeight(103.dp).padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        value,
                        style =
                            if (value.length > 16) MaterialTheme.typography.titleLarge
                            else MaterialTheme.typography.headlineMedium,
                        color = ink,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            metadata,
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.labelLarge,
                            color = ink.copy(.9f),
                        )
                        if (card.mark != 0) card.Mark(Modifier.size(52.dp, 28.dp))
                        else
                            Icon(
                                if (active) Icons.Outlined.KeyboardArrowUp
                                else Icons.Outlined.KeyboardArrowDown,
                                null,
                                tint = ink,
                            )
                    }
                }
            }
        }
    }
}

@Composable
internal fun RowScope.WalletAction(label: String, icon: ImageVector, action: () -> Unit) {
    Column(
        Modifier.weight(1f)
            .clip(RoundedCornerShape(19.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .elasticClickable(action)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, null, Modifier.size(21.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}
