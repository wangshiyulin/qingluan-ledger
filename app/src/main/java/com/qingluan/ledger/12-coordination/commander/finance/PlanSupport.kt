package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import java.math.*
import java.time.*
import kotlinx.coroutines.*

internal val moneyPages = listOf("净资产历史", "现金流预测", "银行对账", "信用卡账期", "应急金")

@Composable
internal fun TrackWorth(vm: LedgerViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val rows by vm.rawRows.collectAsState()
    val records by vm.journal.collectAsState()
    val today by vm.today.collectAsState()
    val main = LocalMainCurrency.current
    val rates = LocalRates.current.rates
    LaunchedEffect(context) { runCatching { context.scheduleWorth() } }
    LaunchedEffect(vm, rows, records, today, main, rates) {
        delay(350)
        try {
            vm.recordToday()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            vm.message.value = "净资产快照保存失败"
        }
    }
}

@Composable
internal fun planning(): Planning {
    val raw = LocalLedgerPrefs.current[planKey]
    return remember(raw) { Planning.decode(raw) }
}

internal fun LedgerViewModel.savePlan(update: (Planning) -> Planning) =
    action("资金管理") {
        withContext(Dispatchers.IO) {
            getApplication<android.app.Application>().writePlanning(update)
        }
    }

@Composable
internal fun bigMoney(n: BigInteger, code: String): String =
    if (LocalExperience.current.hideAmounts) "$code ••••"
    else code + " " + n.toBigDecimal(Currencies.get(code).digits).toPlainString()

internal fun nonNegative(text: String, code: String): Long? =
    if (text.isBlank() || text.matches(Regex("0+([.]0+)?"))) 0L else Money.parse(text, code)
