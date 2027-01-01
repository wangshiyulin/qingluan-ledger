package com.qingluan.ledger

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.*

internal class RateState {
    var rates by mutableStateOf<ExchangeRates?>(null)
    var loading by mutableStateOf(false)
    var refresh by mutableIntStateOf(0)
}

internal val LocalRates = staticCompositionLocalOf { RateState() }

@Composable
internal fun rememberRates(day: java.time.LocalDate): RateState {
    val enabled = LocalLedgerPrefs.current[autoRates] != false
    val state = remember(enabled) { RateState() }
    val context = LocalContext.current.applicationContext
    var resume by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resume++
        onPauseOrDispose {}
    }
    val refresh = state.refresh
    var handled by remember(state) { mutableIntStateOf(0) }
    LaunchedEffect(state, day, resume, refresh) {
        if (enabled && resume > 0) {
            state.loading = true
            val force = handled != refresh
            handled = refresh
            try {
                state.rates = withContext(Dispatchers.IO) { fetchRates(context, force) }
            } finally {
                state.loading = false
            }
        }
    }
    return state
}

@Composable
internal fun RateHint(
    from: String,
    amount: Long?,
    to: String = LocalMainCurrency.current,
    apply: ((String) -> Unit)? = null,
) {
    if (from == to || LocalExperience.current.hideAmounts) return
    val table = LocalRates.current.rates ?: return
    val rate = table.quote(from, to) ?: return
    val converted = amount?.let { rate.convert(it, from, to) }?.takeIf { it != 0L }
    val value = converted?.let { Money.text(it, to) }
    val label = if (value != null) "≈ $value $to" else "1 $from ≈ ${rate.unit()} $to"
    val fill = apply != null && value != null
    Text(
        label +
            (if (table.offline) " · 缓存" else "") +
            " · ${rate.date}" +
            (if (fill) " · 填入" else ""),
        if (fill) Modifier.clickable { apply(value) }.padding(vertical = 7.dp) else Modifier,
        style = MaterialTheme.typography.labelMedium,
        color =
            if (fill) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun RateSettings(vm: LedgerViewModel) {
    val enabled = LocalLedgerPrefs.current[autoRates] != false
    val context = LocalContext.current
    val state = LocalRates.current
    val main = LocalMainCurrency.current
    var from by rememberSaveable(main) { mutableStateOf(if (main == "USD") "EUR" else "USD") }
    SettingsGroup {
        ConfigSwitch("自动更新汇率", enabled) { v ->
            vm.action { context.preferences.edit { it[autoRates] = v } }
        }
        if (enabled)
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CurrencyButton(from) { from = it }
                    Spacer(Modifier.weight(1f))
                    TextButton({ state.refresh++ }, enabled = !state.loading) {
                        Text(if (state.loading) "更新中…" else "刷新")
                    }
                }
                val table = state.rates
                val quote = table?.quote(from, main)
                Text(
                    when {
                        from == main -> "请选择其他币种"
                        quote != null -> "1 $from ≈ ${quote.unit()} $main"
                        state.loading -> "正在获取汇率"
                        table == null -> "暂无汇率，请检查网络"
                        else -> "暂无该币种报价"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    "Frankfurter" +
                        (quote?.let { " · ${it.date}" } ?: "") +
                        (if (table?.offline == true) " · 缓存" else ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
    }
}
