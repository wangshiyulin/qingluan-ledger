package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun FormValue(label: String, value: String, click: () -> Unit) {
    Surface(
        modifier = Modifier.elasticClickable(click),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            Modifier.fillMaxWidth()
                .heightIn(min = 42.dp)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            Text(
                value,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge,
            )
            Icon(Icons.Outlined.KeyboardArrowDown, null, Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun AssetOverview(
    code: String,
    net: String,
    assets: String,
    debts: String,
    label: String = "$code · 净资产",
    footnote: String = "",
) {
    val colors = MaterialTheme.colorScheme
    val mint = if (colors.surface.luminance() < .5f) Color(0xff79d9bb) else Color(0xff13755c)
    val coral = if (colors.surface.luminance() < .5f) Color(0xffffb590) else Color(0xffa54128)
    val a = assets.toDoubleOrNull() ?: 0.0
    val d = debts.toDoubleOrNull() ?: 0.0
    val fraction = if (a + d > 0) (a / (a + d)).toFloat() else 0f
    Column(
        Modifier.fillMaxWidth()
            .background(
                lerp(colors.surfaceContainerLow, mint, .06f),
                RoundedCornerShape(26.dp),
            )
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    net,
                    Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                )
            }
            Box(Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize().padding(5.dp)) {
                    val stroke = Stroke(7.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(colors.onSurface.copy(.08f), style = stroke)
                    if (a + d > 0) {
                        val gap = if (a * d > 0) 17f else 0f
                        if (a > 0)
                            drawArc(
                                mint,
                                -90f + gap / 2,
                                (360f * fraction - gap).coerceAtLeast(.1f),
                                false,
                                style = stroke,
                            )
                        if (d > 0)
                            drawArc(
                                coral,
                                -90f + 360f * fraction + gap / 2,
                                (360f * (1 - fraction) - gap).coerceAtLeast(.1f),
                                false,
                                style = stroke,
                            )
                    }
                }
                Text(
                    if (a + d > 0) "${kotlin.math.round(fraction*100).toInt()}%" else code,
                    style = MaterialTheme.typography.labelMedium,
                    modifier =
                        Modifier.semantics {
                            contentDescription = if (a + d > 0) "资产占资产与负债合计的比例" else code
                        },
                )
            }
        }
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("资产" to assets, "负债" to debts).forEachIndexed { i, (label, value) ->
                Column(Modifier.weight(1f)) {
                    Text(
                        "●  " + label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (i == 0) mint else coral,
                    )
                    Text(value, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        if (footnote.isNotBlank())
            Text(
                footnote,
                Modifier.padding(top = 10.dp),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
    }
}
