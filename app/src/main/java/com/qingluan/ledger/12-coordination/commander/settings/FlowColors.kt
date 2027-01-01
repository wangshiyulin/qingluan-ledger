package com.qingluan.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit

@Composable
internal fun FlowColors(vm: LedgerViewModel) {
    val prefs = LocalLedgerPrefs.current
    val context = LocalContext.current
    SettingsGroup {
        for (income in listOf(false, true)) {
            val title = if (income) "收入" else "支出"
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, Modifier.padding(end = 6.dp), color = prefs.tone(income).color())
                FlowTone.entries.forEach { tone ->
                    val active = prefs.tone(income) == tone
                    IconButton(
                        onClick = {
                            vm.action {
                                context.preferences.edit {
                                    if (it.tone(!income) == tone)
                                        it[if (income) expenseTone else incomeTone] =
                                            it.tone(income).name
                                    it[if (income) incomeTone else expenseTone] = tone.name
                                }
                            }
                        },
                        modifier =
                            Modifier.weight(1f).semantics {
                                selected = active
                                contentDescription = title + tone.label
                            },
                    ) {
                        val tint = tone.color()
                        Box(
                            Modifier.size(28.dp).background(tint, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (active)
                                Icon(
                                    Icons.Outlined.Check,
                                    null,
                                    Modifier.size(19.dp),
                                    if (tint.luminance() > .45f) Color.Black else Color.White,
                                )
                        }
                    }
                }
            }
        }
    }
}
