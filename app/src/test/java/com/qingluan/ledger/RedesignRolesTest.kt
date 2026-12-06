package com.qingluan.ledger

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.datastore.preferences.core.emptyPreferences
import org.junit.Assert.*
import org.junit.Test

class RedesignRolesTest {
    private fun contrast(first: Color, second: Color): Float {
        val a = first.luminance()
        val b = second.luminance()
        return (maxOf(a, b) + .05f) / (minOf(a, b) + .05f)
    }

    @Test
    fun freshAppearanceUsesJadeWhileDynamicAndLegacyChoicesRemainAvailable() {
        assertEquals("jade", AppAppearance().palette)
        assertEquals("jade", appearanceFromPreferences(emptyPreferences()).palette)
        assertEquals("system", normalizePalette("system"))
        assertEquals("iris", normalizePalette("violet"))
        assertTrue(
            paletteNames.keys.containsAll(
                listOf("system", "jade", "iris", "ocean", "rose", "amber", "slate")
            )
        )
    }

    @Test
    fun everyConnectedRoleHasReadableStrongAndContainerColorsInBothModes() {
        for (key in paletteNames.keys - "system") {
            for (dark in listOf(false, true)) {
                for (role in ConnectedRole.entries) {
                    val colors = role.colors(ledgerColorScheme(key, dark))
                    assertTrue(
                        "$key/$dark/$role strong",
                        contrast(colors.accent, colors.onAccent) >= 4.5f,
                    )
                    assertTrue(
                        "$key/$dark/$role container",
                        contrast(colors.container, colors.onContainer) >= 4.5f,
                    )
                }
            }
        }
    }

    @Test
    fun irisKeepsAccentFamiliesWithUnifiedControlContainers() {
        for (dark in listOf(false, true)) {
            val colors = ledgerColorScheme("iris", dark)
            assertEquals(3, setOf(colors.primary, colors.secondary, colors.tertiary).size)
            assertEquals(
                1,
                setOf(colors.primaryContainer, colors.secondaryContainer, colors.tertiaryContainer)
                    .size,
            )
        }
    }
}
