package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import java.math.*

@Composable
internal fun WalletOverview(
    amounts: Map<String, PositionTotal>,
    filter: String?,
    choose: (String) -> Unit,
) {
    val main = LocalMainCurrency.current
    val hidden = LocalExperience.current.hideAmounts
    val rates = LocalRates.current.rates
    val estimate = remember(amounts, main, rates) { estimateWallet(amounts, main, rates) }
    val code = filter ?: main
    val position = amounts[filter] ?: estimate.total
    val empty = filter == null && estimate.missing.size == amounts.size
    fun format(n: BigInteger, c: String) =
        if (hidden) "••••" else n.toBigDecimal(Currencies.get(c).digits).toPlainString()
    fun total(n: BigInteger) = if (empty) "—" else format(n, code)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (amounts.size > 1)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("") + amounts.keys.toList()) { key ->
                    val selected = key == filter.orEmpty()
                    val colors = MaterialTheme.colorScheme
                    Surface(
                        onClick = { choose(key) },
                        shape = RoundedCornerShape(18.dp),
                        color =
                            if (selected) colors.primaryContainer else colors.surfaceContainerLow,
                    ) {
                        Column(Modifier.padding(horizontal = 15.dp, vertical = 9.dp)) {
                            Text(
                                if (key.isEmpty()) "总览" else currencyLabel(key),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                if (key.isEmpty()) "${amounts.size} 个币种"
                                else format(amounts.getValue(key).net, key),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        AssetOverview(
            code,
            total(position.net),
            total(position.assets),
            total(position.debt),
            label =
                when {
                    empty -> "暂无可折算金额"
                    filter != null -> "$code · 净资产"
                    estimate.missing.isNotEmpty() -> "$main · 已计入净资产"
                    else -> "$main · 估算净资产"
                },
            footnote =
                if (filter != null) ""
                else
                    listOfNotNull(
                            estimate.date?.let {
                                (if (rates?.offline == true) "缓存汇率 " else "参考汇率 ") + it
                            },
                            estimate.missing
                                .takeIf { it.isNotEmpty() }
                                ?.let { "缺少汇率，未计入 " + it.joinToString("、") },
                        )
                        .joinToString("   ·   "),
        )
    }
}

@Composable
internal fun ProgressTile(title: String, value: String, progress: Float?, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                title,
                Modifier.weight(1f),
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                value,
                style = MaterialTheme.typography.labelLarge,
                color = if (progress != null && progress > 1f) colors.error else colors.primary,
            )
            Text("›", color = colors.onSurfaceVariant)
        }
        if (progress != null && !LocalExperience.current.hideAmounts)
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(5.dp),
                color = if (progress > 1f) colors.error else decorAccent(1),
            )
    }
}
