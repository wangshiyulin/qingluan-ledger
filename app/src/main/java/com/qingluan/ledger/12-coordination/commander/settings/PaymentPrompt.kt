package com.qingluan.ledger

import android.app.NotificationManager
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
internal fun PaymentSwitch() {
    val c = LocalContext.current
    val manager = c.getSystemService(NotificationManager::class.java)!!
    var on by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    fun refresh() {
        on = c.paymentEnabled() && c.listenerGranted() && manager.areNotificationsEnabled()
    }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        refresh()
        onPauseOrDispose {}
    }
    fun authorize() {
        if (!manager.areNotificationsEnabled()) {
            error = "请先允许青鸾记账发送通知"
            return
        }
        c.setPaymentEnabled(true)
        if (!c.listenerGranted())
            runCatching { c.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                .onFailure {
                    c.setPaymentEnabled(false)
                    error = "请在系统设置中打开通知使用权"
                }
        refresh()
    }
    val ask =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (it) authorize() else error = "需要允许发送记账提醒"
        }
    ConfigSwitch("支付后询问记账", on) { value ->
        error = ""
        if (value) confirm = true
        else {
            c.setPaymentEnabled(false)
            refresh()
        }
    }
    if (error.isNotBlank())
        Text(error, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
    if (confirm)
        GlassAlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("开启支付后记账？") },
            text = {
                Text(
                    "系统通知使用权允许读取所有通知。青鸾仅在本机识别微信、支付宝的付款成功通知，不上传或保存通知原文。识别到人民币金额后发送提醒，确认后才入账。\n\n关闭开关即停止识别。可在系统设置中撤销通知使用权。"
                )
            },
            confirmButton = {
                TextButton({
                    confirm = false
                    if (manager.areNotificationsEnabled()) authorize()
                    else ask.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }) {
                    Text("继续授权")
                }
            },
            dismissButton = { TextButton({ confirm = false }) { Text("取消") } },
        )
}

@Composable
internal fun PaymentPrompt(
    vm: LedgerViewModel,
    cats: List<Category>,
    ticket: String,
    busy: Boolean,
    close: () -> Unit,
) {
    val c = LocalContext.current
    val draft = remember(ticket) { c.paymentDraft(ticket) }
    if (draft == null) {
        LaunchedEffect(ticket) {
            vm.message.value = "付款提醒已失效"
            close()
        }
        return
    }
    val options =
        remember(cats) {
            cats.filter { it.type == "EXPENSE" }.associate { it.id.toString() to it.name }
        }
    var category by remember(ticket) { mutableStateOf("") }
    var account by remember(ticket) { mutableStateOf<String?>(null) }
    val history by vm.rawRows.collectAsState()
    var amount by remember(ticket) { mutableStateOf(Money.text(draft.amount, "CNY")) }
    val cents = Money.parse(amount, "CNY")
    val duplicate =
        remember(history, cents, draft.time) {
            history.any {
                it.currencyCode == "CNY" &&
                    it.type == "EXPENSE" &&
                    it.amount == cents &&
                    it.occurredAt in draft.time - 300000L..draft.time + 300000L
            }
        }
    fun dismiss() {
        c.discardPayment(ticket)
        close()
    }
    GlassAlertDialog(
        onDismissRequest = { if (!busy) dismiss() },
        title = { Text("确认支出") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    draft.source +
                        " · " +
                        java.time.Instant.ofEpochMilli(draft.time)
                            .atZone(java.time.ZoneId.systemDefault())
                            .format(java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm"))
                )
                OutlinedTextField(
                    amount,
                    { amount = it.take(18) },
                    Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("金额（元）") },
                    enabled = !busy,
                    isError = cents == null,
                )
                if (duplicate) Text("前后 5 分钟内有同金额支出，请核对。", color = MaterialTheme.colorScheme.error)
                AccountSelector(vm, "CNY", account, "账户") { account = it }
                PickerField("分类", category, options, display = options[category] ?: "请选择") {
                    category = it
                }
            }
        },
        dismissButton = { TextButton({ dismiss() }, enabled = !busy) { Text("忽略") } },
        confirmButton = {
            Button(
                {
                    if (!busy && cents != null) {
                        if (c.paymentDraft(ticket) == null) {
                            vm.message.value = "付款提醒已失效"
                            dismiss()
                        } else {
                            vm.save(
                                Entry(
                                    amount = cents,
                                    accountId = account,
                                    categoryId = category.toLong(),
                                    occurredAt = draft.time,
                                    note = draft.source,
                                    syncId = draft.id,
                                )
                            ) {
                                dismiss()
                                vm.message.value = "已记入支出"
                            }
                        }
                    }
                },
                enabled = !busy && category in options && cents != null,
            ) {
                Text("确认记账")
            }
        },
    )
}
