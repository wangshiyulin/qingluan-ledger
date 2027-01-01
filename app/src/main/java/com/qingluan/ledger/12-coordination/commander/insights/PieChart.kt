package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.dp

fun categoryColor(index: Int): Color {
    val palette =
        listOf(
            Color(0xFF5B8FF9),
            Color(0xFF61C9A8),
            Color(0xFFF6BD62),
            Color(0xFFEF8298),
            Color(0xFF9275DD),
            Color(0xFF52B8CC),
            Color(0xFFF08C56),
            Color(0xFF91B85A),
        )
    return if (index < palette.size) palette[index]
    else Color.hsl((index * 137.5f) % 360f, .55f, .6f)
}

@Composable
fun Pie(
    values: List<Long>,
    labels: List<String> = values.indices.map { (it + 1).toString() },
    select: ((Int) -> Unit)? = null,
) {
    val currency = LocalCurrency.current
    val total = values.sum()
    Column {
        Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(200.dp).padding(16.dp)) {
                var start = -90f
                val width = 28.dp.toPx()
                val box = androidx.compose.ui.geometry.Size(size.width - width, size.height - width)
                val origin = Offset(width / 2, width / 2)
                if (total > 0)
                    values.forEachIndexed { i, v ->
                        val sweep = (v.toDouble() / total * 360).toFloat()
                        val gap = minOf(2f, sweep * .08f)
                        drawArc(
                            categoryColor(i),
                            start + gap / 2,
                            sweep - gap,
                            false,
                            topLeft = origin,
                            size = box,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width),
                        )
                        start += sweep
                    }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "总计",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "${currencyPrefix(currency)} ${displayMoney(total,currency)}",
                    style = MaterialTheme.typography.titleLarge,
                )
            }
        }
        values.indices.chunked(2).forEach { line ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                line.forEach { i ->
                    Row(
                        Modifier.weight(1f)
                            .then(
                                if (select != null) Modifier.clickable { select(i) } else Modifier
                            )
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            color = categoryColor(i),
                            shape = CircleShape,
                            modifier = Modifier.size(8.dp),
                        ) {}
                        Text(
                            labels.getOrElse(i) { "分类" },
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                        Text(
                            if (total == 0L) "0.0%"
                            else "%.1f%%".format(values[i].toDouble() / total * 100),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                if (line.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
