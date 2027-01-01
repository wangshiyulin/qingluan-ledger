package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.*
import kotlinx.coroutines.launch

internal fun previousSpan(date: LocalDate, today: LocalDate, year: Boolean): DateSpan {
    val current = if (year) date.withDayOfYear(1) else date.withDayOfMonth(1)
    val begin = if (year) current.minusYears(1) else current.minusMonths(1)
    val end =
        if (
            today >= current && today < (if (year) current.plusYears(1) else current.plusMonths(1))
        ) {
            (if (year) today.minusYears(1) else today.minusMonths(1)).plusDays(1)
        } else current
    return DateSpan(begin, end, "comparison")
}

@Composable
fun Comparison(
    rows: List<Entry>,
    cats: List<Category>,
    code: String,
    type: String,
    date: LocalDate,
    year: Boolean,
    total: Long,
) {
    val today = LocalDate.now()
    val span = previousSpan(date, today, year)
    val old =
        remember(rows, cats, code, span) {
            totals(rows.filter { it.currencyCode == code && span.contains(it) }, cats)
        }
    val amount =
        when (type) {
            "INCOME" -> old.income
            "EXPENSE" -> old.expense
            else -> old.balance
        }
    val delta = total.toBigInteger() - amount.toBigInteger()
    val change =
        if (LocalExperience.current.hideAmounts) "••••"
        else
            (if (delta.signum() > 0) "+" else "") +
                delta.toBigDecimal(Currencies.get(code).digits).toPlainString() +
                if (amount != 0L)
                    "  (%+.1f%%)"
                        .format(100 * delta.toDouble() / kotlin.math.abs(amount.toDouble()))
                else ""
    Text(
        (if (year) "较去年同期  " else "较上月同期  ") + change,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 12.dp),
    )
}

@Composable
fun Monthly(
    rows: List<Entry>,
    cats: List<Category>,
    initial: LocalDate,
    rules: List<BudgetRule>,
    close: () -> Unit,
) {
    val main = LocalMainCurrency.current
    var month by remember { mutableStateOf(initial.withDayOfMonth(1)) }
    var code by remember { mutableStateOf(main) }
    var pick by remember { mutableStateOf(false) }
    val data =
        remember(rows, cats, month, code) {
            val filtered = rows.filter {
                DateSpan.month(month).contains(it) && it.currencyCode == code
            }
            val report = annualReport(filtered, month.year, code, categories = cats)
            val weeks = statisticsEntries(filtered, cats).groupBy { (it.date().dayOfMonth - 1) / 7 }
            report.copy(
                months =
                    List((month.lengthOfMonth() + 6) / 7) { i ->
                        val t = totals(weeks[i].orEmpty())
                        AnnualMonth(i + 1, t.income, t.expense)
                    }
            )
        }
    val budget =
        effectiveBudgetRules(rules, month).find { it.currency == code && it.categoryId == 0L }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = MaterialTheme.colorScheme.primary.toArgb()
    val hidden = LocalExperience.current.hideAmounts
    var error by remember { mutableStateOf(false) }
    GlassAlertDialog(
        onDismissRequest = close,
        title = { Text("月度报告") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row {
                    Box {
                        TextButton(onClick = { pick = true }) {
                            Text(YearMonth.from(month).toString())
                        }
                        if (pick)
                            PeriodPicker(month, "month", { pick = false }) {
                                month = it.withDayOfMonth(1)
                                pick = false
                            }
                    }
                    CurrencyButton(code) { code = it }
                }
                Text(
                    "结余  " + cash(data.total.balance, code),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text("收入  " + cash(data.total.income, code))
                Text("支出  " + cash(data.total.expense, code))
                Comparison(rows, cats, code, "EXPENSE", month, false, data.total.expense)
                if (budget != null) Text("预算剩余  " + cash(budget.limit - data.total.expense, code))
                HorizontalDivider()
                Text("每七天收支", style = MaterialTheme.typography.titleSmall)
                data.months.forEach { w ->
                    Text(
                        "${w.month*7-6}–${minOf(w.month*7,month.lengthOfMonth())}日    收 ${displayMoney(w.income,code)}   支 ${displayMoney(w.expense,code)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Text("消费排行", style = MaterialTheme.typography.titleSmall)
                data.categories.take(5).forEach { (id, value) ->
                    Text(
                        cats.find { it.id == id }?.name.orEmpty() +
                            "   " +
                            displayMoney(value, code)
                    )
                }
                if (error) Text("图片分享失败，请重试")
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    scope.launch {
                        try {
                            shareAnnualReport(
                                context,
                                annualReportImage(
                                    context,
                                    data,
                                    cats.associateBy { it.id },
                                    !hidden,
                                    true,
                                    accent,
                                    month.monthValue,
                                ),
                            )
                        } catch (e: Exception) {
                            error = true
                        }
                    }
                }
            ) {
                Text("分享图片")
            }
        },
        dismissButton = { TextButton(onClick = close) { Text("关闭") } },
    )
}
