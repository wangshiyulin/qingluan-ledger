package com.qingluan.ledger

import android.content.Context
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily

// Accept theme identifiers from older exports while using a single default palette.
val paletteNames = mapOf("jade" to "默认")
internal val legacyPalettes =
    setOf(
        "system",
        "blue",
        "violet",
        "mint",
        "sky",
        "lilac",
        "peach",
        "oat",
        "sakura",
        "iris",
        "ocean",
        "rose",
        "amber",
        "slate",
    )

internal fun normalizePalette(key: String) = "jade"

val fontSizes = linkedMapOf("system" to "跟随系统", "custom" to "自定义")

data class AppAppearance(
    val palette: String = "jade",
    val fontSize: String = "system",
    val customFontPercent: Int = 100,
    val fontFamily: String = "system",
    val customFontId: String = "",
) {
    init {
        require(customFontPercent in 75..160)
    }

    val scale
        get() =
            when (fontSize) {
                "custom" -> customFontPercent / 100f
                "small" -> .9f
                "large" -> 1.15f
                "extra" -> 1.3f
                else -> 1f
            }
}

fun appearanceFromPreferences(
    prefs: androidx.datastore.preferences.core.Preferences
): AppAppearance {
    val palette =
        normalizePalette(
            prefs[androidx.datastore.preferences.core.stringPreferencesKey("palette")] ?: "jade"
        )
    val font =
        prefs[androidx.datastore.preferences.core.stringPreferencesKey("fontSize")].takeIf {
            it in fontSizes || it in legacyFontPercents
        } ?: "system"
    val (mode, percent) =
        normalizeFontSize(
            font,
            prefs[androidx.datastore.preferences.core.intPreferencesKey("customFontPercent")]
                ?: 100,
        )
    val family =
        prefs[androidx.datastore.preferences.core.stringPreferencesKey("fontFamily")]?.takeIf {
            it in fontFamilies
        } ?: "system"
    val fontId =
        prefs[androidx.datastore.preferences.core.stringPreferencesKey("customFontId")]?.takeIf {
            it.matches(Regex("[a-f0-9]{32}"))
        } ?: ""
    return AppAppearance(
        palette,
        mode,
        percent,
        family,
        fontId,
    )
}

val LocalAppearance = staticCompositionLocalOf { AppAppearance() }
internal val LocalDarkAppearance = staticCompositionLocalOf { false }

internal fun ledgerColorScheme(key: String, dark: Boolean): ColorScheme {
    val seed = Color(0xFF5059AE)
    val primary = if (dark) Color(0xFFA9B1FF) else seed
    fun tone(color: Long, amount: Float = .035f) = lerp(Color(color), seed, amount)
    val surface = if (dark) Color(0xFF0D0D10) else Color(0xFFF6F6FA)
    val container = if (dark) lerp(Color(0xFF20242B), seed, .16f) else lerp(Color.White, seed, .13f)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val colors =
        base.copy(
            primary = primary,
            onPrimary = if (dark) Color(0xFF111820) else Color.White,
            primaryContainer = container,
            onPrimaryContainer =
                if (dark) lerp(Color.White, primary, .16f) else lerp(Color(0xFF151B22), seed, .28f),
            secondary = if (dark) Color(0xFFC0C8D4) else Color(0xFF58616F),
            onSecondary = if (dark) Color(0xFF26303D) else Color.White,
            secondaryContainer = container,
            onSecondaryContainer = if (dark) Color(0xFFE4E9F3) else Color(0xFF273442),
            tertiary = if (dark) Color(0xFFB5C8FF) else Color(0xFF435CA9),
            onTertiary = if (dark) Color(0xFF102655) else Color.White,
            tertiaryContainer = if (dark) Color(0xFF293C67) else Color(0xFFDEE6FF),
            onTertiaryContainer = if (dark) Color(0xFFE0E8FF) else Color(0xFF172A58),
            background = surface,
            onBackground = if (dark) Color(0xFFF6F5FA) else Color(0xFF1A1D24),
            surface = surface,
            onSurface = if (dark) Color(0xFFF6F5FA) else Color(0xFF1A1D24),
            onSurfaceVariant = if (dark) Color(0xFFC0C6D1) else Color(0xFF535C69),
            surfaceDim = if (dark) tone(0xFF0D1015) else tone(0xFFDFE2E9),
            surfaceBright = if (dark) tone(0xFF353B45) else surface,
            surfaceContainerLowest = if (dark) tone(0xFF0B0E12) else Color.White,
            surfaceContainerLow = if (dark) Color(0xFF1D1D20) else Color.White,
            surfaceContainer = if (dark) Color(0xFF1D1D20) else Color.White,
            surfaceContainerHigh = if (dark) Color(0xFF26262B) else tone(0xFFE7EBF2),
            surfaceContainerHighest = if (dark) Color(0xFF333338) else tone(0xFFE1E6EF),
            outline = if (dark) Color(0xFF65707F) else Color(0xFFA8B0BD),
            outlineVariant = if (dark) tone(0xFF3D4653) else tone(0xFFD6DDE6),
        )
    return neutralControlScheme(colors)
}

/** M3 controls share neutral surfaces, including widgets that use container roles internally. */
internal fun neutralControlScheme(scheme: ColorScheme): ColorScheme =
    scheme.copy(
        primaryContainer = scheme.surfaceContainerHighest,
        onPrimaryContainer = scheme.onSurface,
        secondaryContainer = scheme.surfaceContainerHighest,
        onSecondaryContainer = scheme.onSurface,
        tertiaryContainer = scheme.surfaceContainerHighest,
        onTertiaryContainer = scheme.onSurface,
    )

@Composable
fun appearanceColors(context: Context, dark: Boolean, appearance: AppAppearance): ColorScheme {
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    return remember(context, dark, appearance.palette, configuration) {
        val key = normalizePalette(appearance.palette)
        ledgerColorScheme(key, dark)
    }
}

fun appearanceTypography(
    appearance: AppAppearance,
    family: FontFamily = systemFontFamily(appearance.fontFamily),
): Typography {
    val base = Typography()
    fun font(style: TextStyle) =
        style.copy(
            fontFamily = family,
            fontSize = style.fontSize * appearance.scale,
            lineHeight = style.lineHeight * appearance.scale,
        )
    return Typography(
        displayLarge = font(base.displayLarge),
        displayMedium = font(base.displayMedium),
        displaySmall = font(base.displaySmall),
        headlineLarge = font(base.headlineLarge),
        headlineMedium = font(base.headlineMedium),
        headlineSmall = font(base.headlineSmall),
        titleLarge = font(base.titleLarge),
        titleMedium = font(base.titleMedium),
        titleSmall = font(base.titleSmall),
        bodyLarge = font(base.bodyLarge),
        bodyMedium = font(base.bodyMedium),
        bodySmall = font(base.bodySmall),
        labelLarge = font(base.labelLarge),
        labelMedium = font(base.labelMedium),
        labelSmall = font(base.labelSmall),
    )
}
