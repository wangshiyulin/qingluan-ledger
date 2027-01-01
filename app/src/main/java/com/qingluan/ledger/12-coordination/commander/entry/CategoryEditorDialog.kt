package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

/** One draft form for both creating and editing a category. No changes are applied before Save. */
@Composable
internal fun CategoryEditorDialog(
    category: Category,
    dismiss: () -> Unit,
    save: (Category) -> Unit,
) {
    var name by rememberSaveable(category) { mutableStateOf(category.name) }
    var iconKey by rememberSaveable(category) { mutableStateOf(category.iconKey) }
    var excludeStats by rememberSaveable(category) { mutableStateOf(category.excludeStats) }
    var colorKey by rememberSaveable(category) { mutableStateOf(category.colorKey) }
    var palette by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < .5f
    val tones = categoryTones(colorKey, scheme, dark)
    val icons = CategoryIcons.labels.keys.toList()
    GlassAlertDialog(
        onDismissRequest = dismiss,
        title = { Text("分类") },
        text = {
            Column(
                Modifier.heightIn(max = dialogContentMaxHeight())
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        Modifier.size(56.dp),
                        RoundedCornerShape(16.dp),
                        color = tones.accent,
                        contentColor = tones.onAccent,
                    ) {
                        Icon(icon(iconKey), "分类预览", Modifier.padding(12.dp))
                    }
                    OutlinedTextField(
                        name,
                        { name = it },
                        Modifier.weight(1f)
                            .heightIn(min = 56.dp)
                            .testTag("category-name")
                            .semantics { contentDescription = "名称" },
                        placeholder = { Text("名称") },
                        singleLine = true,
                    )
                }
                if (category.type == "EXPENSE") {
                    Surface(shape = RoundedCornerShape(16.dp), color = scheme.surfaceContainerLow) {
                        Row(
                            Modifier.fillMaxWidth()
                                .testTag("category-exclude-stats")
                                .toggleable(
                                    excludeStats,
                                    role = Role.Switch,
                                    onValueChange = { excludeStats = it },
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(
                                Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text("不计入支出统计", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "保留明细，不计统计与预算",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            Switch(excludeStats, onCheckedChange = null)
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { palette = true }
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("背景颜色", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Surface(
                        Modifier.size(24.dp),
                        CircleShape,
                        tones.accent,
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                    ) {}
                    Text(
                        CategoryColorKeys.labels.getValue(colorKey),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Icon(Icons.Outlined.ExpandMore, null, Modifier.size(18.dp))
                }
                Text(
                    "图标 · ${icons.size} 个，可滚动选择",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
                key(category.id) {
                    LazyVerticalGrid(
                        GridCells.Fixed(4),
                        Modifier.fillMaxWidth()
                            .heightIn(max = minOf(240.dp, dialogContentMaxHeight() / 2))
                            .testTag("category-icon-grid"),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(icons, key = { it }) { key ->
                            val selected = iconKey == key
                            Surface(
                                modifier =
                                    Modifier.height(48.dp)
                                        .testTag("category-icon-$key")
                                        .selectable(
                                            selected,
                                            role = Role.RadioButton,
                                            onClick = { iconKey = key },
                                        ),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) tones.accent else scheme.surfaceContainerLow,
                                border =
                                    if (selected) BorderStroke(1.dp, scheme.onSurface) else null,
                            ) {
                                Icon(
                                    icon(key),
                                    CategoryIcons.labels.getValue(key),
                                    Modifier.padding(12.dp),
                                    tint = if (selected) tones.onAccent else tones.onContainer,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    save(
                        category.copy(
                            name = name.trim(),
                            iconKey = iconKey,
                            excludeStats = category.type == "EXPENSE" && excludeStats,
                            colorKey = colorKey,
                        )
                    )
                },
            ) {
                Text("保存")
            }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("取消") } },
    )
    if (palette) {
        var draft by remember { mutableStateOf(colorKey) }
        GlassAlertDialog(
            onDismissRequest = { palette = false },
            title = { Text("背景颜色") },
            text = {
                LazyVerticalGrid(
                    GridCells.Fixed(3),
                    Modifier.heightIn(max = dialogContentMaxHeight()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(CategoryColorKeys.labels.keys.toList(), key = { it }) { key ->
                        val color = categoryTones(key, scheme, dark)
                        Column(
                            Modifier.heightIn(min = 64.dp)
                                .testTag("category-color-$key")
                                .selectable(
                                    draft == key,
                                    role = Role.RadioButton,
                                    onClick = { draft = key },
                                )
                                .padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Surface(
                                Modifier.size(36.dp),
                                CircleShape,
                                color.accent,
                                border =
                                    BorderStroke(
                                        if (draft == key) 2.dp else 1.dp,
                                        if (draft == key) scheme.onSurface
                                        else scheme.outlineVariant,
                                    ),
                            ) {}
                            Text(
                                CategoryColorKeys.labels.getValue(key),
                                Modifier.padding(top = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        colorKey = draft
                        palette = false
                    }
                ) {
                    Text("完成")
                }
            },
            dismissButton = { TextButton(onClick = { palette = false }) { Text("取消") } },
        )
    }
}
