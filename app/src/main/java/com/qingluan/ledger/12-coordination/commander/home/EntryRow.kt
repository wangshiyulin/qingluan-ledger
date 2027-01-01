package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.*

@Composable
fun EntryRow(e: Entry, cats: List<Category>, onClick: (() -> Unit)?) =
    EntryRow(e, cats, onClick, null)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EntryRow(
    e: Entry,
    cats: List<Category>,
    onClick: (() -> Unit)?,
    onLongClick: (() -> Unit)?,
    groupShape: Shape? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val display = LocalExperience.current
    val feedback = rememberAppFeedback()
    val c = LocalCategoryIndex.current[e.categoryId] ?: cats.find { it.id == e.categoryId }
    Surface(
        modifier =
            Modifier.fillMaxWidth()
                .testTag("bill-row-${e.id}")
                .padding(vertical = if (groupShape == null) 2.dp else 0.dp)
                .clip(groupShape ?: RoundedCornerShape(18.dp))
                .then(
                    if (onClick != null)
                        Modifier.combinedClickable(
                            onClick = {
                                feedback()
                                onClick()
                            },
                            onLongClick =
                                onLongClick?.let { action ->
                                    {
                                        feedback()
                                        action()
                                    }
                                },
                        )
                    else Modifier
                ),
        shape = groupShape ?: RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        val largeText =
            androidx.compose.ui.platform.LocalDensity.current.fontScale *
                LocalAppearance.current.scale >= 1.4f
        val amountText =
            (if (e.currencyCode != "CNY") currencyLabel(e.currencyCode) + " " else "") +
                (if (e.type == "INCOME") "+" else "−") +
                visibleMoney(e.amount, e.currencyCode, display.hideAmounts)
        val guide = MaterialTheme.colorScheme.outlineVariant.copy(.42f)
        Column(
            Modifier.drawBehind {
                    // Connect each day's category markers without crossing the first or last
                    // marker.
                    if (groupShape is RoundedCornerShape) {
                        val x =
                            if (layoutDirection == LayoutDirection.Ltr) 34.dp.toPx()
                            else size.width - 34.dp.toPx()
                        val r = 20.dp.toPx()
                        fun line(y1: Float, y2: Float) =
                            drawLine(
                                guide,
                                androidx.compose.ui.geometry.Offset(x, y1),
                                androidx.compose.ui.geometry.Offset(x, y2),
                                1.dp.toPx(),
                            )
                        if (groupShape.topStart.toPx(size, this) == 0f) line(0f, center.y - r)
                        if (groupShape.bottomStart.toPx(size, this) == 0f)
                            line(center.y + r, size.height)
                    }
                }
                .heightIn(min = if (display.density == "comfortable") 72.dp else 52.dp)
                .padding(
                    horizontal = 14.dp,
                    vertical = if (display.density == "comfortable") 12.dp else 6.dp,
                ),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val tones =
                    categoryTones(
                        c?.colorKey ?: "auto",
                        MaterialTheme.colorScheme,
                        LocalDarkAppearance.current,
                    )
                Surface(shape = CircleShape, color = tones.onContainer.copy(.115f)) {
                    Icon(
                        icon(c?.iconKey ?: "circle"),
                        null,
                        Modifier.padding(10.dp).size(20.dp),
                        tint = tones.onContainer,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        c?.name ?: "分类",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                    val subtitle = entrySubtitle(e, display)
                    if (subtitle.isNotBlank())
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (largeText) 2 else 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                }
                if (!largeText)
                    Text(
                        amountText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        color =
                            if (e.type == "INCOME") entryAccent(1)
                            else if (e.type == "EXPENSE") entryAccent(0)
                            else MaterialTheme.colorScheme.onSurface,
                    )
                trailing?.invoke()
            }
            if (largeText)
                Text(
                    amountText,
                    Modifier.align(Alignment.End),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    color =
                        if (e.type == "INCOME") entryAccent(1)
                        else if (e.type == "EXPENSE") entryAccent(0)
                        else MaterialTheme.colorScheme.onSurface,
                )
        }
    }
}
