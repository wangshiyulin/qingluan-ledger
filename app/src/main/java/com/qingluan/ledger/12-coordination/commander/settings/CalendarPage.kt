package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import java.time.*

@Composable
internal fun ServiceIcon(name: String) {
    val brand = services.find { it.name.equals(name, true) } ?: return
    Image(painterResource(brand.icon), null, Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)))
}

@Composable
internal fun ServicePicker(back: () -> Unit, choose: (ServiceBrand) -> Unit) {
    var query by remember { mutableStateOf("") }
    val groups =
        remember(query) {
            services
                .filter {
                    it.name.contains(query.trim(), true) || it.group.contains(query.trim(), true)
                }
                .groupBy { it.group }
        }
    Column(Modifier.fillMaxSize().pageArrival(Unit)) {
        FeatureHeader("服务目录", back)
        Column(Modifier.padding(horizontal = 16.dp)) { ToolField("搜索服务", query) { query = it } }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (groups.isEmpty()) item { Empty("未找到服务，可返回新增自定义账单") }
            groups.forEach { (group, brands) ->
                item {
                    Text(
                        group,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                items(brands.chunked(4)) { line ->
                    Row(Modifier.fillMaxWidth()) {
                        line.forEach { brand ->
                            Column(
                                Modifier.weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { choose(brand) }
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Image(
                                    painterResource(brand.icon),
                                    null,
                                    Modifier.size(48.dp).clip(RoundedCornerShape(13.dp)),
                                )
                                Text(
                                    brand.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 2,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                )
                            }
                        }
                        if (line.size < 4) Spacer(Modifier.weight((4 - line.size).toFloat()))
                    }
                }
            }
        }
    }
}

@Composable
internal fun CalendarPage(vm: LedgerViewModel, back: () -> Unit, open: (String) -> Unit) {
    val rules by vm.recurring.collectAsState()
    val today by vm.today.collectAsState()
    val meta = currentTools().renewals
    val index = remember(meta) { meta.associateBy { it.id } }
    val plans =
        remember(rules, index) {
            rules
                .filter { it.enabled && it.type == "EXPENSE" && recurringSyncId(it) in index }
                .sortedBy { it.nextDate }
        }
    var month by
        androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(YearMonth.from(today)) }
    val start = month.atDay(1)
    val events =
        remember(month, plans) {
            plans
                .flatMap { plan ->
                    renewalDates(plan, start, start.plusMonths(1)).map { it to plan }
                }
                .sortedBy { it.first }
        }
    val marked = remember(events) { events.map { it.first.dayOfMonth }.toSet() }
    val annual =
        remember(plans, today) {
            plans
                .groupBy { it.currencyCode }
                .mapValues { (_, group) ->
                    group.sumOf {
                        it.amount.toBigInteger() *
                            renewalDates(it, today, today.plusYears(1)).size.toBigInteger()
                    }
                }
        }
    Column {
        FeatureHeader("订阅日历", back) { TextButton({ open("周期账单") }) { Text("管理") } }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                ToolCard {
                    Text("未来 12 个月预计扣费", style = MaterialTheme.typography.labelLarge)
                    annual.forEach { (code, total) ->
                        Text(
                            if (total.bitLength() > 63) "$code · 超出显示范围"
                            else cash(total.toLong(), code),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    plans.firstOrNull()?.let {
                        Text(
                            (if (it.nextDate < today.toString()) "待确认 " else "下次扣费 ") +
                                it.nextDate +
                                " · " +
                                it.name
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton({ month = month.minusMonths(1) }) {
                            Icon(Icons.Outlined.ChevronLeft, "上月")
                        }
                        TextButton({ month = YearMonth.from(today) }) {
                            Text("${month.year} 年 ${month.monthValue} 月")
                        }
                        IconButton({ month = month.plusMonths(1) }) {
                            Icon(Icons.Outlined.ChevronRight, "下月")
                        }
                    }
                    Row {
                        "一二三四五六日"
                            .forEach {
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    Text(it.toString(), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                    }
                    val offset = start.dayOfWeek.value - 1
                    repeat((offset + month.lengthOfMonth() + 6) / 7) { week ->
                        Row {
                            repeat(7) { col ->
                                val day = week * 7 + col - offset + 1
                                Box(
                                    Modifier.weight(1f)
                                        .height(32.dp)
                                        .background(
                                            if (day in marked)
                                                MaterialTheme.colorScheme.primaryContainer
                                            else androidx.compose.ui.graphics.Color.Transparent,
                                            RoundedCornerShape(12.dp),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (day in 1..month.lengthOfMonth())
                                        Text(
                                            day.toString(),
                                            color =
                                                if (day in marked)
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                else LocalContentColor.current,
                                        )
                                }
                            }
                        }
                    }
                }
            }
            if (events.isEmpty())
                item { Empty(if (plans.isEmpty()) "在周期账单中开启「加入订阅日历」" else "本月无计划扣费") }
            items(events) { (date, plan) ->
                val info = index.getValue(recurringSyncId(plan))
                ToolCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ServiceIcon(info.brand.ifBlank { plan.name })
                        Column(Modifier.weight(1f)) {
                            Text(plan.name)
                            Text(
                                date.toString() +
                                    if (info.trial == date.toString()) " · 试用截止" else "",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Text(
                            cash(plan.amount, plan.currencyCode),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}
