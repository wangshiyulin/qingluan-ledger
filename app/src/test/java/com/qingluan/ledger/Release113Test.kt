package com.qingluan.ledger

import androidx.compose.ui.graphics.toArgb
import androidx.datastore.preferences.core.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Release113Test {
    @Test
    fun defaultColorsFollowScheduleReference() {
        assertEquals(
            listOf("默认"),
            paletteNames.values.toList(),
        )
        val dark = ledgerColorScheme(normalizePalette("system"), true)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF0D0D10), dark.background)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF1D1D20), dark.surfaceContainerLow)
        val jade = ledgerColorScheme("jade", false)
        assertEquals(0xFF5059AE.toInt(), jade.primary.toArgb())
        assertEquals(0xFFFFFFFF.toInt(), jade.surfaceContainerLow.toArgb())
    }

    @Test
    fun legacyBackupPaletteRestoresAsNewChoiceWithoutChangingBills() {
        val cats = listOf(Category(1, "餐饮", "EXPENSE"), Category(2, "工资", "INCOME"))
        val entry = Entry(id = 1, amount = 125, categoryId = 1)
        val raw = JSONObject(CompleteBackup.encode(cats, listOf(entry), PersonalBackup()))
        raw.getJSONObject("personal").put("palette", "blue")
        val restored = CompleteBackup.decode(raw.toString())
        assertEquals("jade", restored.personal!!.appearance.palette)
        assertEquals(listOf(entry), restored.entries)
        assertEquals(
            "jade",
            JSONObject(CompleteBackup.encode(cats, listOf(entry), restored.personal))
                .getJSONObject("personal")
                .getString("palette"),
        )
    }
}
