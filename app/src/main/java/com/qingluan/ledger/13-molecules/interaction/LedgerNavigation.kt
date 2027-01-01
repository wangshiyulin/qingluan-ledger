package com.qingluan.ledger

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

internal val LocalDockInset = compositionLocalOf { 0.dp }
internal val mainRoutes = listOf("明细", "洞察", "资产管理", "我的")
private val tabIcons =
    listOf(
        Icons.AutoMirrored.Outlined.ReceiptLong,
        Icons.Outlined.Insights,
        Icons.Outlined.AccountBalanceWallet,
        Icons.Outlined.Person,
    )

@Composable
internal fun LedgerNavigation(
    route: String,
    canAdd: Boolean,
    add: () -> Unit,
    select: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val motion = motionAllowed(LocalEffects.current)
    val feedback = rememberAppFeedback("navigation")
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == LayoutDirection.Rtl
    var dragX by remember { mutableFloatStateOf(Float.NaN) }
    var landing by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(route, landing) {
        if (landing != null) {
            kotlinx.coroutines.delay(
                if (mainRoutes.getOrNull(landing ?: -1) == route) UiMotion.PageMillis.toLong()
                else 450L
            )
            landing = null
        }
    }
    var hovered by remember { mutableStateOf<Int?>(null) }
    val choose by
        rememberUpdatedState<(Int) -> Unit> { index ->
            feedback()
            select(mainRoutes[index])
        }
    Box(Modifier.fillMaxWidth().testTag("ledger-navigation")) {
        Box(
            Modifier.matchParentSize()
                .padding(start = 10.dp, end = 10.dp, top = 10.dp)
                .navigationBarsPadding()
                .padding(bottom = 4.dp)
                .background(colors.surfaceContainerLow, RoundedCornerShape(34.dp))
                .border(1.dp, colors.primary.copy(.12f), RoundedCornerShape(34.dp))
        )
        Row(
            Modifier.fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 4.dp)
                .selectableGroup()
                .drawWithContent {
                    val x = dragX
                    if (x.isFinite()) {
                        val w = (size.width - 68.dp.toPx()) / 4f
                        if (w > 0f) {
                            val h = size.height - 14.dp.toPx()
                            val origin =
                                androidx.compose.ui.geometry.Offset(
                                    (x - w / 2).coerceIn(0f, size.width - w),
                                    10.dp.toPx(),
                                )
                            val rect = androidx.compose.ui.geometry.Size(w, h)
                            val corner = androidx.compose.ui.geometry.CornerRadius(h / 2)
                            val ink =
                                tabAccent(
                                    hovered ?: mainRoutes.indexOf(route),
                                    colors.background.luminance() < .5f,
                                )
                            drawRoundRect(ink.copy(.23f), origin, rect, corner)
                            drawRoundRect(
                                ink.copy(.64f),
                                origin,
                                rect,
                                corner,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()),
                            )
                        }
                    }
                    drawContent()
                    if (x.isFinite()) {
                        val half = 12.dp.toPx()
                        val cx = x.coerceIn(half, size.width.coerceAtLeast(2 * half) - half)
                        drawLine(
                            tabAccent(
                                hovered ?: mainRoutes.indexOf(route),
                                colors.background.luminance() < .5f,
                            ),
                            androidx.compose.ui.geometry.Offset(cx - half, 4.dp.toPx()),
                            androidx.compose.ui.geometry.Offset(cx + half, 4.dp.toPx()),
                            strokeWidth = 3.dp.toPx(),
                            cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        )
                    }
                }
                .pointerInput(rtl) {
                    fun slot(position: Float): Int? {
                        val middle = 68.dp.toPx()
                        val tab = (size.width - middle) / 4f
                        if (tab <= 0f) return null
                        val x = if (rtl) size.width - position else position
                        return when {
                            x < tab -> 0
                            kotlin.math.abs(x - size.width / 2f) < 8.dp.toPx() && hovered in 1..2 ->
                                hovered
                            x < size.width / 2f -> 1
                            x < size.width - tab -> 2
                            else -> 3
                        }
                    }
                    detectHorizontalDragGestures(
                        onDragStart = {
                            landing = null
                            dragX = it.x
                            hovered = slot(it.x)
                        },
                        onDragCancel = {
                            dragX = Float.NaN
                            hovered = null
                        },
                        onDragEnd = {
                            dragX = Float.NaN
                            val dest = hovered
                            landing = dest
                            hovered = null
                            dest?.let { choose(it) }
                        },
                    ) { change, _ ->
                        dragX = change.position.x
                        hovered = slot(change.position.x)
                    }
                },
            verticalAlignment = Alignment.Top,
        ) {
            mainRoutes.forEachIndexed { i, label ->
                if (i == 2) {
                    val source = remember { MutableInteractionSource() }
                    val pressed by source.collectIsPressedAsState()
                    val scale by
                        animateFloatAsState(
                            if (pressed) .91f else 1f,
                            if (motion) spring(.72f, 580f) else snap(),
                            label = "entry press",
                        )
                    Box(Modifier.width(68.dp), contentAlignment = Alignment.TopCenter) {
                        Box(
                            Modifier.size(68.dp)
                                .testTag("entry-button")
                                .background(colors.background, CircleShape)
                                .clickable(
                                    source,
                                    null,
                                    enabled = canAdd,
                                    role = Role.Button,
                                    onClick = add,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier.size(54.dp)
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                        alpha = if (canAdd) 1f else .4f
                                        rotationZ = if (motion) (1f - scale) * -185f else 0f
                                    }
                                    .background(colors.primary, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Outlined.Add,
                                    "记账",
                                    Modifier.size(32.dp),
                                    tint = colors.onPrimary,
                                )
                            }
                        }
                    }
                }
                val accent = tabAccent(i, colors.background.luminance() < .5f)
                val active = route == label
                val highlighted = (hovered ?: landing)?.let { it == i } ?: active
                val tint by
                    animateColorAsState(
                        if (highlighted) accent else colors.onSurfaceVariant,
                        if (motion) tween(UiMotion.PageMillis) else snap(),
                        label = "tab tint",
                    )
                val emphasis =
                    animateFloatAsState(
                        if (highlighted) 1f else 0f,
                        if (motion) tween(UiMotion.PageMillis, easing = LinearOutSlowInEasing)
                        else snap(),
                        label = "navigation selection",
                    )
                Column(
                    Modifier.weight(1f)
                        .padding(top = 10.dp, bottom = 4.dp)
                        .heightIn(min = 54.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .drawWithContent {
                            val f =
                                if (dragX.isFinite()) 0f
                                else if (!highlighted) 0f
                                else if (landing != null) 1f else emphasis.value.coerceIn(0f, 1f)
                            val width = size.width
                            drawRoundRect(
                                accent.copy(alpha = f * .16f),
                                androidx.compose.ui.geometry.Offset((size.width - width) / 2, 0f),
                                androidx.compose.ui.geometry.Size(width, size.height),
                                androidx.compose.ui.geometry.CornerRadius(size.height / 2),
                            )
                            drawContent()
                        }
                        .selectable(
                            active,
                            remember { MutableInteractionSource() },
                            null,
                            role = Role.Tab,
                        ) {
                            choose(i)
                        }
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                ) {
                    Icon(
                        tabIcons[i],
                        null,
                        Modifier.size(23.dp).graphicsLayer {
                            val progress = emphasis.value
                            scaleX = .94f + .06f * progress
                            scaleY = scaleX
                        },
                        tint = tint,
                    )
                    Text(
                        when (label) {
                            "资产管理" -> "钱包"
                            "洞察" -> "统计"
                            else -> label
                        },
                        color = tint,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}
