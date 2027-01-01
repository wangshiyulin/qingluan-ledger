package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.*

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun EntryKeypad(
    height: Dp,
    accent: androidx.compose.ui.graphics.Color,
    ready: Boolean,
    again: Boolean,
    decimal: Boolean,
    press: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val lines =
        listOf(
            listOf("7", "8", "9", "+"),
            listOf("4", "5", "6", "-"),
            listOf("1", "2", "3", if (again) "再记" else "计算"),
            listOf(".", "0", "⌫", "完成"),
        )
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        lines.forEachIndexed { row, line ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                line.forEachIndexed { index, key ->
                    val enabled =
                        when (key) {
                            "完成",
                            "再记" -> ready
                            "." -> decimal
                            else -> true
                        }
                    val fill =
                        when {
                            key == "完成" && ready -> accent
                            key == "完成" -> accent.copy(.15f)
                            index == 3 -> accent.copy(.09f)
                            else -> colors.surfaceContainerHigh
                        }
                    val ink =
                        if (!enabled) colors.onSurface.copy(alpha = .38f)
                        else if (key == "完成") colors.surface
                        else if (index == 3 || key == "⌫") accent else colors.onSurface
                    val source =
                        androidx.compose.runtime.remember {
                            androidx.compose.foundation.interaction.MutableInteractionSource()
                        }
                    Box(
                        Modifier.weight(1f)
                            .pressResponse(source)
                            .heightIn(min = height)
                            .clip(
                                if (key == "完成") RoundedCornerShape(50)
                                else
                                    RoundedCornerShape(
                                        if (row == 0 && index == 0) 28.dp else 14.dp,
                                        if (row == 0 && index == 3) 28.dp else 14.dp,
                                        14.dp,
                                        if (row == 3 && index == 0) 28.dp else 14.dp,
                                    )
                            )
                            .background(fill)
                            .combinedClickable(
                                interactionSource = source,
                                indication = null,
                                enabled = enabled,
                                role = Role.Button,
                                onClick = { press(key) },
                                onLongClickLabel = if (key == "⌫") "清空金额" else null,
                                onLongClick = if (key == "⌫") ({ press("清空") }) else null,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (key == "⌫")
                            Icon(Icons.AutoMirrored.Outlined.Backspace, "删除一位", tint = ink)
                        else
                            Text(
                                if (key == "-") "−" else key,
                                style =
                                    if (key.length > 1) MaterialTheme.typography.titleMedium
                                    else MaterialTheme.typography.headlineSmall,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                color = ink,
                            )
                    }
                }
            }
        }
    }
}
