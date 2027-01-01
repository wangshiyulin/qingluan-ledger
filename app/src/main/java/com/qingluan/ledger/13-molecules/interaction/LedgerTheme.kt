package com.qingluan.ledger

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector

val LocalCategoryIndex = staticCompositionLocalOf<Map<Long, Category>> { emptyMap() }

@Composable
internal fun FlowTone.color() =
    Color(if (MaterialTheme.colorScheme.background.luminance() < .5f) dark else light)

@Composable fun spendingColor() = LocalLedgerPrefs.current.tone(false).color()

@Composable
internal fun decorAccent(index: Int) =
    when (index) {
        0 -> FlowTone.Coral.color()
        1 -> FlowTone.Mint.color()
        else -> FlowTone.Violet.color()
    }

@Composable
internal fun entryAccent(index: Int) =
    if (index in 0..1) LocalLedgerPrefs.current.tone(index == 1).color() else decorAccent(index)

fun icon(k: String): ImageVector = CategoryIcons.vector(k)
