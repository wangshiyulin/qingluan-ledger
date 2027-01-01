package com.qingluan.ledger

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.launch

@Composable
fun OtherSettingsPage(vm: LedgerViewModel, back: () -> Unit) {
    val context = LocalContext.current
    val prefs = LocalLedgerPrefs.current
    val enabled = prefs[DesktopEntry.enabledKey] ?: false
    val busy by vm.saving.collectAsState()

    Column(Modifier.fillMaxSize()) {
        FeatureHeader("其他设置", back, 16.dp)
        Column(
            Modifier.verticalScroll(rememberPageScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsGroup {
                ConfigSwitch("禁用 AI", prefs[disableAi] ?: false) { v ->
                    vm.action { context.preferences.edit { it[disableAi] = v } }
                }
                ConfigSwitch("自动检查更新", prefs[autoUpdateKey] ?: false) { v ->
                    vm.action { context.preferences.edit { it[autoUpdateKey] = v } }
                }
            }
            SettingsGroup {
                ConfigSwitch("删除后可撤销", LocalExperience.current.undoDelete) {
                    vm.experience("undoDelete", it)
                }
                ConfigSwitch("删除账单免确认", LocalExperience.current.skipDeleteConfirmation) {
                    vm.experience("skipDeleteConfirmation", it)
                }
            }
            SettingsGroup {
                PaymentSwitch()
            }
            SettingsGroup {
                ConfigSwitch("桌面快捷记账", enabled) { v ->
                    if (!busy) vm.action { DesktopEntry.setEnabled(context, v) }
                }
                ConfigSwitch("小组件显示金额", prefs[widgetAmounts] == true) { v ->
                    vm.action { context.preferences.edit { it[widgetAmounts] = v } }
                }
                WidgetPinRow(vm)
            }
        }
    }
}

@Composable
private fun WidgetPinRow(vm: LedgerViewModel) {
    val context = LocalContext.current
    val manager = remember(context) { android.appwidget.AppWidgetManager.getInstance(context) }
    var style by
        androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(WidgetStyle.MONTH) }
    var choosing by remember { mutableStateOf(false) }
    val provider = android.content.ComponentName(context, style.receiver)
    var previous by
        androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<IntArray?>(null) }
    var guide by remember { mutableStateOf(false) }
    val pending = previous
    if (pending != null) {
        androidx.lifecycle.compose.LifecycleResumeEffect(pending) {
            val scope =
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate)
            val check = scope.launch {
                repeat(12) {
                    kotlinx.coroutines.delay(250)
                    if (manager.getAppWidgetIds(provider).any { it !in pending }) {
                        refreshWidgets(context)
                        previous = null
                        vm.message.value = "已添加桌面小组件"
                        return@launch
                    }
                }
                previous = null
                guide = true
            }
            onPauseOrDispose { check.cancel() }
        }
    }
    PreferenceCard(
        "添加桌面小组件",
        null,
        if (pending != null) "等待桌面确认" else "",
        enabled = pending == null,
    ) {
        choosing = true
    }
    if (choosing)
        GlassAlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text("选择小组件") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    WidgetStyle.entries.forEach { item ->
                        Row(
                            Modifier.fillMaxWidth()
                                .elasticClickable { style = item }
                                .padding(vertical = 2.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = style == item,
                                onClick = null,
                                modifier = Modifier.padding(10.dp),
                            )
                            Text(item.title, Modifier.weight(1f))
                            Text(
                                item.grid,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { choosing = false }) { Text("取消") } },
            confirmButton = {
                Button(
                    onClick = {
                        choosing = false
                        val requested = runCatching {
                            val ids = manager.getAppWidgetIds(provider)
                            val extras =
                                android.os.Bundle().apply {
                                    putParcelable(
                                        android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_PREVIEW,
                                        android.widget.RemoteViews(
                                            context.packageName,
                                            style.layout,
                                        ),
                                    )
                                }
                            if (
                                manager.isRequestPinAppWidgetSupported &&
                                    manager.requestPinAppWidget(provider, extras, null)
                            ) {
                                previous = ids
                                true
                            } else false
                        }
                            .getOrDefault(false)
                        if (!requested) guide = true
                    }
                ) {
                    Text("添加到桌面")
                }
            },
        )
    if (guide)
        GlassAlertDialog(
            onDismissRequest = { guide = false },
            title = { Text("手动添加小组件") },
            text = {
                Text(
                    "未检测到新增小组件。请在桌面空白处长按或双指捏合，打开「小组件」或「插件」，搜索「青鸾记账」，将「${style.title}」拖到桌面。请预留 ${style.grid} 空位。"
                )
            },
            confirmButton = { TextButton(onClick = { guide = false }) { Text("知道了") } },
        )
}
