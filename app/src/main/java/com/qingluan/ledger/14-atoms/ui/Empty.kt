package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*

@Composable
fun Empty(
    title: String = "暂无账单",
    tint: Color = MaterialTheme.colorScheme.primary,
    symbol: androidx.compose.ui.graphics.vector.ImageVector =
        androidx.compose.material.icons.Icons.Outlined.Inbox,
) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.padding(bottom = 14.dp).size(88.dp, 76.dp),
            contentAlignment = Alignment.Center,
        ) {
            val tile = RoundedCornerShape(18.dp)
            Box(
                Modifier.offset(x = (-8).dp, y = (-2).dp)
                    .rotate(-14f)
                    .size(56.dp, 62.dp)
                    .background(tint.copy(.14f), tile)
            )
            Box(
                Modifier.offset(x = 6.dp, y = 3.dp)
                    .rotate(7f)
                    .size(56.dp, 62.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                lerp(MaterialTheme.colorScheme.surface, tint, .34f),
                                lerp(MaterialTheme.colorScheme.surface, tint, .14f),
                            )
                        ),
                        tile,
                    )
                    .border(1.dp, tint.copy(.35f), tile),
                contentAlignment = Alignment.Center,
            ) {
                Icon(symbol, null, Modifier.size(30.dp), tint = tint)
            }
        }
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun androidx.compose.foundation.lazy.LazyItemScope.EmptyPage(title: String) {
    Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) { Empty(title) }
}
