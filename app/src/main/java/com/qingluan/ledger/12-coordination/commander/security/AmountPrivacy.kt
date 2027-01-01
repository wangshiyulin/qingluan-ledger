package com.qingluan.ledger

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

internal enum class AmountMethod(val label: String) {
    System("生物识别或锁屏密码"),
    Credential("仅锁屏密码"),
}

internal val LocalAmountPrivacy = compositionLocalOf<AmountPrivacy?> { null }

// Only the policy and concealment flag live on this device. Android manages credentials.
internal class AmountPrivacy(context: Context) {
    private val prefs = context.getSharedPreferences("amount_privacy", Context.MODE_PRIVATE)
    var method by mutableStateOf(prefs.getString("method", null)?.let { AmountMethod.valueOf(it) })
        private set

    var concealed by mutableStateOf(prefs.getBoolean("concealed", false))
        private set

    var temporary by mutableStateOf<Boolean?>(null)
        private set

    private var pending by mutableStateOf<(() -> Unit)?>(null)
    var requested by mutableStateOf<AmountMethod?>(null)
        private set

    fun hidden(default: Boolean) = concealed || (temporary ?: default)

    private fun verify(using: AmountMethod, success: () -> Unit) {
        if (pending != null) return
        pending = success
        requested = using
    }

    fun complete(ok: Boolean) {
        val action = pending
        pending = null
        requested = null
        if (ok) action?.invoke()
    }

    fun configure(next: AmountMethod?, hidden: Boolean) {
        val current = method
        if ((current == null) == (next == null)) return
        verify(current ?: requireNotNull(next)) {
            method = next
            concealed = next != null && hidden
            prefs.edit().putString("method", next?.name).putBoolean("concealed", concealed).apply()
        }
    }

    fun change(hide: Boolean, persist: (() -> Unit)? = null) {
        if (pending != null) return
        val applyChange = {
            temporary = hide
            prefs.edit().putBoolean("widgetConcealed", hide).apply()
            if (method != null) {
                concealed = hide
                prefs.edit().putBoolean("concealed", hide).apply()
            }
            persist?.invoke()
            Unit
        }
        val current = method
        if (!hide && current != null) verify(current, applyChange) else applyChange()
    }
}

@Composable
internal fun rememberAmountPrivacy(vm: LedgerViewModel): AmountPrivacy {
    val context = LocalContext.current.applicationContext
    val privacy = remember(context) { AmountPrivacy(context) }
    val method = privacy.requested
    val authenticate =
        rememberAuthenticate(credentialOnly = method == AmountMethod.Credential) { ok ->
            privacy.complete(ok)
            if (!ok) vm.message.value = "未通过验证，请检查系统锁屏设置"
        }
    LaunchedEffect(method) { if (method != null) authenticate() }
    return privacy
}

@Composable
internal fun AmountPrivacyControl() {
    val privacy = LocalAmountPrivacy.current ?: return
    val hidden = LocalExperience.current.hideAmounts
    var setup by remember { mutableStateOf(false) }
    var method by remember { mutableStateOf(AmountMethod.System) }
    ConfigSwitch("显示金额需验证", privacy.method != null) {
        if (it) setup = true else privacy.configure(null, hidden)
    }
    if (setup)
        GlassAlertDialog(
            onDismissRequest = { setup = false },
            title = { Text("显示金额需验证") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("隐藏金额后，再次显示或关闭此功能都需要验证。验证方式仅保存在本机，密码和生物信息由系统管理。")
                    PickerField(
                        "验证方式",
                        method.name,
                        AmountMethod.entries.associate { it.name to it.label },
                    ) {
                        method = AmountMethod.valueOf(it)
                    }
                }
            },
            dismissButton = { TextButton(onClick = { setup = false }) { Text("取消") } },
            confirmButton = {
                TextButton(
                    onClick = {
                        setup = false
                        privacy.configure(method, hidden)
                    }
                ) {
                    Text("验证并开启")
                }
            },
        )
}
