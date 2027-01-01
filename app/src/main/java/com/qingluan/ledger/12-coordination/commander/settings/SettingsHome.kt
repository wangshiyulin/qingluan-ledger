package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable
fun SettingsHome(vm: LedgerViewModel, rows: List<Entry>, open: (String) -> Unit) {
    val aiEnabled = LocalLedgerPrefs.current[disableAi] != true
    Column(
        Modifier.fillMaxSize()
            .testTag("profile-scroll")
            .verticalScroll(rememberPageScrollState())
            .padding(bottom = LocalDockInset.current)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            Modifier.heightIn(min = 56.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "我的",
                Modifier.weight(1f),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            )
            IconButton(onClick = { open("设置") }) { Icon(Icons.Outlined.Settings, "设置") }
        }
        val categories by vm.categories.collectAsState()
        val colors = MaterialTheme.colorScheme
        val dark = LocalDarkAppearance.current
        val accent = tabAccent(3, dark)
        val base = colors.surfaceContainerLow
        Column(
            Modifier.fillMaxWidth()
                .padding(top = 8.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(lerp(base, accent, .07f))
                .padding(horizontal = 18.dp)
        ) {
            ProfileHeader(vm, rows, categories)
        }
        val today by vm.today.collectAsState()
        val counts =
            remember(rows, today) {
                val week = IntArray(7)
                rows.forEach {
                    val index = java.time.temporal.ChronoUnit.DAYS.between(it.date(), today)
                    if (index in 0L..6L) week[6 - index.toInt()]++
                }
                week
            }
        Row(
            Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("近七天", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(
                "${counts.count{it>0}} 天   ·   ${counts.sum()} 笔",
                color = accent,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Row(
            Modifier.fillMaxWidth()
                .background(base, RoundedCornerShape(24.dp))
                .padding(horizontal = 17.dp, vertical = 16.dp)
        ) {
            counts.forEachIndexed { i, n ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    val tint = if (i == 6) accent else tabAccent(1, dark)
                    Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize().padding(2.dp)) {
                            val stroke =
                                androidx.compose.ui.graphics.drawscope.Stroke(
                                    3.dp.toPx(),
                                    cap = StrokeCap.Round,
                                )
                            drawCircle(tint.copy(.12f), style = stroke)
                            if (n > 0)
                                drawArc(
                                    tint,
                                    -90f,
                                    360f * n / (counts.maxOrNull() ?: 1),
                                    false,
                                    style = stroke,
                                )
                        }
                        Text(
                            if (n == 0) "–" else if (n > 99) "99+" else n.toString(),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    Text(
                        if (i == 6) "今天" else today.minusDays(6L - i).dayOfMonth.toString(),
                        Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (i == 6) accent else colors.onSurfaceVariant,
                    )
                }
            }
        }
        Text(
            "常用功能",
            Modifier.padding(top = 24.dp, bottom = 12.dp),
            style = MaterialTheme.typography.titleMedium,
        )
        val tiles =
            listOf(
                "账单待办" to Icons.AutoMirrored.Outlined.EventNote,
                "预算管理" to Icons.Outlined.AccountBalanceWallet,
                "账单管理" to Icons.AutoMirrored.Outlined.ReceiptLong,
                "标签统计" to Icons.Outlined.QueryStats,
                "分类规则" to Icons.Outlined.Tune,
                if (aiEnabled) "AI记账" to Icons.Outlined.AutoAwesome
                else "报销管理" to Icons.Outlined.Receipt,
            )
        tiles.chunked(2).forEachIndexed { r, group ->
            Row(
                Modifier.fillMaxWidth().padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                group.forEachIndexed { c, (label, image) ->
                    val tint = tabAccent(listOf(0, 2, 1, 3, 0, 2)[2 * r + c], dark)
                    Column(
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(lerp(base, tint, if (dark) .095f else .07f))
                            .elasticClickable { open(label) }
                            .heightIn(min = 110.dp)
                            .padding(horizontal = 17.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Icon(image, null, Modifier.size(28.dp), tint = tint)
                            Icon(
                                Icons.Outlined.NorthEast,
                                null,
                                Modifier.size(16.dp),
                                tint = tint.copy(.68f),
                            )
                        }
                        Text(label, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

private data class SettingLink(val name: String, val icon: ImageVector, val summary: String)

@Composable
internal fun SettingsDirectory(vm: LedgerViewModel, open: (String) -> Unit, back: () -> Unit) {
    val aiEnabled = LocalLedgerPrefs.current[disableAi] != true
    val context = androidx.compose.ui.platform.LocalContext.current
    val groups =
        listOf(
            "数据与同步" to
                listOf(
                        SettingLink("数据管理", Icons.Outlined.FolderOpen, "导入、导出、备份与回收站"),
                        SettingLink("同步", Icons.Outlined.CloudSync, "WebDAV、S3 与共享文件夹"),
                        if (aiEnabled)
                            SettingLink("AI记账", Icons.Outlined.AutoAwesome, "票据识别、账本问答与模型设置")
                        else null,
                    )
                    .filterNotNull(),
            "账单与预算" to
                listOf(
                    SettingLink("账单管理", Icons.AutoMirrored.Outlined.EventNote, "周期、分期、报销与标签统计"),
                    SettingLink("预算管理", Icons.Outlined.AccountBalanceWallet, "月度总预算与分类预算"),
                    SettingLink("分类管理", Icons.Outlined.Category, "收支分类、图标与排序"),
                    SettingLink("标签管理", Icons.Outlined.Sell, "编辑常用标签"),
                ),
            "偏好设置" to
                listOf(
                    SettingLink("个性化", Icons.Outlined.Palette, "外观、字体、主币种与操作反馈"),
                    SettingLink("通知设置", Icons.Outlined.Notifications, "记账提醒与到期通知"),
                    SettingLink("其他设置", Icons.Outlined.MoreHoriz, "删除选项、桌面快捷方式与小组件"),
                ),
            "帮助与信息" to
                listOf(
                    SettingLink("关于", Icons.Outlined.Info, "版本更新、反馈与开源许可"),
                    SettingLink("使用说明", Icons.AutoMirrored.Outlined.MenuBook, "快速入门与常见问题"),
                    SettingLink("给项目 Star", Icons.Outlined.StarOutline, "在 GitHub 上支持青鸾记账"),
                ),
        )
    Column(Modifier.fillMaxSize()) {
        FeatureHeader("设置", back)
        Column(
            Modifier.testTag("settings-scroll")
                .verticalScroll(rememberPageScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            groups.forEachIndexed { index, (title, items) ->
                Text(
                    title,
                    Modifier.padding(start = 10.dp, top = 8.dp, bottom = 9.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = tabAccent(listOf(2, 1, 3, 0)[index], LocalDarkAppearance.current),
                )
                SettingsGroup(Modifier.padding(bottom = 14.dp)) {
                    items.forEachIndexed { i, link ->
                        if (i > 0)
                            HorizontalDivider(
                                Modifier.padding(start = 56.dp, end = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(.36f),
                            )
                        ListItem(
                            modifier =
                                Modifier.fillMaxWidth().elasticClickable {
                                    if (link.name == "给项目 Star") {
                                        if (!openAboutLink(context, AboutLinks.github))
                                            vm.message.value = "无法打开仓库链接"
                                    } else open(link.name)
                                },
                            headlineContent = { Text(link.name) },
                            supportingContent = {
                                Text(link.summary, style = MaterialTheme.typography.bodySmall)
                            },
                            leadingContent = { SettingsBadge(link.icon) },
                            trailingContent = {
                                Icon(
                                    if (link.name == "给项目 Star") Icons.Outlined.NorthEast
                                    else Icons.Outlined.ChevronRight,
                                    null,
                                    Modifier.size(18.dp),
                                )
                            },
                            colors =
                                ListItemDefaults.colors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                        )
                    }
                }
            }
        }
    }
}
