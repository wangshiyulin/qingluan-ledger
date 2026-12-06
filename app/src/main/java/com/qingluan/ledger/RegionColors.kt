package com.qingluan.ledger

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

internal data class RegionColors(
    val accent: Color,
    val onAccent: Color,
    val container: Color,
    val onContainer: Color,
)

/** Role names remain source-compatible; functional controls share one neutral palette. */
internal fun ConnectedRole.colors(scheme: ColorScheme): RegionColors =
    RegionColors(
        scheme.surfaceContainerHighest,
        scheme.onSurface,
        scheme.surfaceContainerHigh,
        scheme.onSurface,
    )
