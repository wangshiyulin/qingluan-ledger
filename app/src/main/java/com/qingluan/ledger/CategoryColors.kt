package com.qingluan.ledger

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

private val categorySeeds =
    mapOf(
        "rose" to Color(0xFFB43B60),
        "coral" to Color(0xFFC65142),
        "orange" to Color(0xFFC46A20),
        "amber" to Color(0xFFAD7B13),
        "lime" to Color(0xFF71851F),
        "green" to Color(0xFF278255),
        "teal" to Color(0xFF167F74),
        "cyan" to Color(0xFF137F9A),
        "blue" to Color(0xFF386AB5),
        "indigo" to Color(0xFF575CB0),
        "purple" to Color(0xFF8751AC),
        "pink" to Color(0xFFAD498A),
    )

/** User-selected illustration colors; automatic categories never infer a color from their icon. */
internal fun categoryTones(colorKey: String, scheme: ColorScheme, dark: Boolean): RegionColors {
    val seed = categorySeeds[colorKey] ?: return ConnectedRole.Primary.colors(scheme)
    return if (dark)
        RegionColors(
            accent = lerp(seed, Color.White, .62f),
            onAccent = Color(0xFF101416),
            container = lerp(seed, Color.White, .48f),
            onContainer = Color(0xFF161A20),
        )
    else
        RegionColors(
            accent = lerp(seed, Color.Black, .30f),
            onAccent = Color.White,
            container = lerp(Color.White, seed, .18f),
            onContainer = lerp(Color.Black, seed, .16f),
        )
}
