package com.qingluan.ledger

import android.app.NotificationManager
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
internal fun NotificationSettings(back: () -> Unit) {
    val c = LocalContext.current
    val p = remember { c.reminders() }
    val manager = c.getSystemService(NotificationManager::class.java)!!
    var allowed by remember { mutableStateOf(manager.areNotificationsEnabled()) }
    var data by remember { mutableStateOf(p.all.toMap()) }
    fun update(write: android.content.SharedPreferences.Editor.() -> Unit) {
        p.edit().apply(write).apply()
        data = p.all.toMap()
        c.scheduleReminders()
    }
    val request =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
            allowed = ok && manager.areNotificationsEnabled()
            update { putBoolean("enabled", allowed) }
        }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        allowed = manager.areNotificationsEnabled()
        onPauseOrDispose {}
    }
    Column(Modifier.fillMaxSize()) {
        FeatureHeader("通知设置", back, 16.dp)
        Column(
            Modifier.verticalScroll(rememberPageScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsGroup {
                ConfigSwitch("开启账单提醒", allowed && data["enabled"] == true) { on ->
                    if (on && !allowed)
                        request.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    else update { putBoolean("enabled", on) }
                }
                ConfigChoice("通知方式", data["mode"] as? String ?: "normal", reminderModes) { v ->
                    update { putString("mode", v) }
                }
                ConfigChoice(
                    "提醒时间",
                    (data["hour"] ?: 9).toString(),
                    listOf(7, 9, 12, 15, 18, 20, 22).associate {
                        it.toString() to "%02d:00".format(it)
                    },
                ) { v ->
                    update { putInt("hour", v.toInt()) }
                }
                ConfigChoice(
                    "提前提醒",
                    (data["lead"] ?: 0).toString(),
                    linkedMapOf("0" to "到期当天", "1" to "提前 1 天", "3" to "提前 3 天", "7" to "提前 7 天"),
                ) { v ->
                    update { putInt("lead", v.toInt()) }
                }
            }
            Text(
                "每日汇总一次，含逾期待办。通知仅显示类别和数量。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SettingsHeading("提醒内容")
            SettingsGroup {
                reminderTopics.forEach { (k, label) ->
                    ConfigSwitch(label, data[k] as? Boolean ?: (k != "claim")) { v ->
                        update { putBoolean(k, v) }
                    }
                }
            }
            Text("声音和振动以系统设置为准。", style = MaterialTheme.typography.bodySmall)
            TextButton(
                onClick = {
                    c.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName)
                    )
                }
            ) {
                Text(if (allowed) "系统通知设置" else "尚未授权 · 前往系统设置")
            }
        }
    }
}
