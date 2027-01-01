package com.qingluan.ledger

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*

@Composable
fun SwipeEntryRow(
    entry: Entry,
    categories: List<Category>,
    open: Boolean,
    setOpen: (Boolean) -> Unit,
    edit: () -> Unit,
    delete: () -> Unit,
    groupShape: androidx.compose.ui.graphics.Shape? = null,
    longPress: (() -> Unit)? = null,
) {
    val motion = motionAllowed(LocalEffects.current)
    val feedback = rememberAppFeedback()
    val reveal = with(LocalDensity.current) { 76.dp.toPx() }
    var dragging by remember { mutableStateOf(false) }
    var offset by remember { mutableFloatStateOf(0f) }
    val settled = remember { Animatable(if (open) -reveal else 0f) }
    var releasing by remember { mutableStateOf(false) }
    val position by remember {
        derivedStateOf { if (dragging || releasing) offset else settled.value }
    }
    val revealed by remember { derivedStateOf { position < -1f } }
    LaunchedEffect(open, dragging, releasing, reveal, motion) {
        if (dragging) return@LaunchedEffect
        if (releasing) {
            settled.snapTo(offset)
            releasing = false
            return@LaunchedEffect
        }
        val target = if (open) -reveal else 0f
        if (motion && settled.value != target) settled.animateTo(target, spring(stiffness = 1200f))
        else if (settled.value != target) settled.snapTo(target)
    }
    Box(
        Modifier.fillMaxWidth()
            .clip(groupShape ?: RoundedCornerShape(12.dp))
            .semantics {
                customActions =
                    listOf(
                        CustomAccessibilityAction("删除账单") {
                            delete()
                            true
                        }
                    )
            }
            .pointerInput(reveal, open) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        offset = position
                        dragging = true
                    },
                    onHorizontalDrag = { change, delta ->
                        change.consume()
                        offset = (offset + delta).coerceIn(-reveal, 0f)
                    },
                    onDragEnd = {
                        val next = offset < -reveal / 2
                        if (next && !open) feedback()
                        setOpen(next)
                        releasing = true
                        dragging = false
                        if (next) delete()
                    },
                    onDragCancel = {
                        releasing = true
                        dragging = false
                    },
                )
            }
    ) {
        if (open || revealed) {
            Surface(
                Modifier.matchParentSize().padding(vertical = 3.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
            ) {}
            androidx.compose.material3.IconButton(
                onClick = delete,
                modifier = Modifier.align(Alignment.CenterEnd).width(76.dp),
            ) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    "删除账单",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
        Box(Modifier.graphicsLayer { translationX = position }) {
            EntryRow(
                entry,
                categories,
                onClick = {
                    setOpen(false)
                    edit()
                },
                onLongClick = longPress,
                groupShape = groupShape,
            )
        }
    }
}
