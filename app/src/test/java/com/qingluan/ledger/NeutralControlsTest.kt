package com.qingluan.ledger

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test

class NeutralControlsTest {
    private fun contrast(a: Color, b: Color): Float {
        val first = a.luminance()
        val second = b.luminance()
        return (maxOf(first, second) + .05f) / (minOf(first, second) + .05f)
    }

    @Test
    fun functionalRolesShareNeutralReadableSurfacesAcrossPalettesAndModes() {
        for (key in paletteNames.keys - "system") for (dark in listOf(false, true)) {
            val scheme = ledgerColorScheme(key, dark)
            val roles = ConnectedRole.entries.map { it.colors(scheme) }
            assertEquals(1, roles.distinct().size)
            assertEquals(scheme.surfaceContainerHigh, roles.first().container)
            assertEquals(scheme.surfaceContainerHighest, roles.first().accent)
            assertEquals(scheme.onSurface, roles.first().onContainer)
            assertTrue(contrast(scheme.surface, scheme.onSurfaceVariant) >= 4.5f)
            for (role in roles) {
                assertTrue("$key/$dark normal", contrast(role.container, role.onContainer) >= 4.5f)
                assertTrue("$key/$dark selected", contrast(role.accent, role.onAccent) >= 4.5f)
            }
            assertEquals(scheme.primaryContainer, scheme.secondaryContainer)
            assertEquals(scheme.secondaryContainer, scheme.tertiaryContainer)
        }
    }

    @Test
    fun systemSchemesReceiveTheSameControlPolicyWithoutChangingAccents() {
        for (source in listOf(lightColorScheme(), darkColorScheme())) {
            val neutral = neutralControlScheme(source)
            assertEquals(source.primary, neutral.primary)
            assertEquals(source.secondary, neutral.secondary)
            assertEquals(source.tertiary, neutral.tertiary)
            assertEquals(source.surfaceContainerHighest, neutral.secondaryContainer)
            assertEquals(source.onSurface, neutral.onSecondaryContainer)
        }
    }

    @Test
    fun userCategoryPresetsAreDistinctAndReadableWhileAutoIgnoresIconFamilies() {
        val keys =
            listOf(
                "rose",
                "coral",
                "orange",
                "amber",
                "lime",
                "green",
                "teal",
                "cyan",
                "blue",
                "indigo",
                "purple",
                "pink",
            )
        for (dark in listOf(false, true)) {
            val scheme = ledgerColorScheme("iris", dark)
            val presets = keys.map { categoryTones(it, scheme, dark) }
            assertEquals(keys.size, presets.map { it.container }.distinct().size)
            for ((key, colors) in keys.zip(presets)) {
                assertTrue(
                    "$key/$dark category",
                    contrast(colors.container, colors.onContainer) >= 4.5f,
                )
                assertTrue(
                    "$key/$dark selected category",
                    contrast(colors.accent, colors.onAccent) >= 4.5f,
                )
            }
            assertEquals(ConnectedRole.Primary.colors(scheme), categoryTones("auto", scheme, dark))
            assertEquals(
                categoryTones("auto", scheme, dark),
                categoryTones("unknown", scheme, dark),
            )
        }
    }
}
