package com.qingluan.ledger

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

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
    val fill = lerp(if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainer, seed, .055f)
    val accent = if (dark) lerp(seed, Color.White, .07f) else seed
    val ink = if (accent.luminance() > .179f) Color.Black else Color.White
    var foreground = seed
    val base = fill.luminance() + .05f
    val target = if (dark) Color.White else Color.Black
    for (step in 1..10) {
        val light = foreground.luminance() + .05f
        if (maxOf(light, base) >= 4.5f * minOf(light, base)) break
        foreground = lerp(seed, target, step / 10f)
    }
    return RegionColors(accent, ink, fill, foreground)
}
