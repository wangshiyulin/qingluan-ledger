package com.qingluan.ledger

import androidx.compose.runtime.compositionLocalOf
import androidx.datastore.preferences.core.*

internal enum class FlowTone(val label: String, val dark: Long, val light: Long) {
    Coral("珊瑚橙", 0xffffac90, 0xffae4225),
    Mint("薄荷绿", 0xff80e1be, 0xff006b50),
    Red("玫瑰红", 0xffff899f, 0xffac2345),
    Sky("天蓝", 0xff88caff, 0xff095d9c),
    Amber("琥珀黄", 0xffffd36f, 0xff875600),
    Violet("紫罗兰", 0xffc1b4ff, 0xff5840a3),
}

internal val incomeTone = stringPreferencesKey("incomeTone")
internal val expenseTone = stringPreferencesKey("expenseTone")

internal fun Preferences.tone(income: Boolean) =
    FlowTone.entries.find { it.name == this[if (income) incomeTone else expenseTone] }
        ?: if (income) FlowTone.Mint else FlowTone.Coral

internal val LocalLedgerPrefs = compositionLocalOf<Preferences> { emptyPreferences() }
