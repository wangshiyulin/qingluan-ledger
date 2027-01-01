package com.qingluan.ledger

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

val settingsSectionPages = listOf("账单管理")

// Accept saved navigation destinations from earlier builds, then redirect to current pages.
internal val legacySettingsRoutes =
    mapOf("AI" to "AI记账", "分类与标签" to "我的", "本地数据" to "数据管理", "账单计划" to "账单管理", "统计与预算" to "账单管理")

@Composable
fun SettingsSectionPage(page: String, back: () -> Unit, open: (String) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        FeatureHeader(page, back)
        Column(
            Modifier.verticalScroll(rememberPageScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsTile("账单待办", Icons.Outlined.PendingActions, { open("账单待办") })
                SettingsTile(
                    "报销管理",
                    Icons.AutoMirrored.Outlined.ReceiptLong,
                    { open("报销管理") },
                    true,
                )
            }
            SettingsHeading("账单计划")
            SettingsGroup {
                SettingsActionCard("周期账单", Icons.Outlined.EventRepeat, { open("周期账单") })
                SettingsActionCard("分期账单", Icons.Outlined.Payments, { open("分期账单") })
            }
            SettingsHeading("记账工具")
            SettingsGroup {
                SettingsActionCard("分类规则", Icons.AutoMirrored.Outlined.Rule, { open("分类规则") })
                SettingsActionCard("重复账单", Icons.Outlined.ContentCopy, { open("重复账单") })
                SettingsActionCard("订阅日历", Icons.Outlined.CalendarMonth, { open("订阅日历") })
                SettingsActionCard("储蓄目标", Icons.Outlined.Savings, { open("储蓄目标") })
            }
            SettingsHeading("统计与显示")
            SettingsGroup {
                SettingsActionCard("标签统计", Icons.Outlined.QueryStats, { open("标签统计") })
                SettingsActionCard("列表显示", Icons.Outlined.ViewAgenda, { open("列表显示") })
            }
        }
    }
}

@Composable
internal fun RowScope.SettingsTile(
    label: String,
    image: ImageVector,
    click: () -> Unit,
    alternate: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        Modifier.weight(1f).elasticClickable(click),
        shape = RoundedCornerShape(20.dp),
        color =
            androidx.compose.ui.graphics.lerp(
                scheme.surfaceContainerLow,
                decorAccent(if (alternate) 1 else 2),
                .12f,
            ),
        contentColor = if (alternate) scheme.onTertiaryContainer else scheme.onPrimaryContainer,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Icon(image, null, Modifier.size(26.dp), tint = decorAccent(if (alternate) 1 else 2))
                Icon(
                    Icons.Outlined.ArrowOutward,
                    null,
                    Modifier.size(17.dp),
                    tint = LocalContentColor.current.copy(alpha = .72f),
                )
            }
            Text(label, style = MaterialTheme.typography.titleSmall)
        }
    }
}
