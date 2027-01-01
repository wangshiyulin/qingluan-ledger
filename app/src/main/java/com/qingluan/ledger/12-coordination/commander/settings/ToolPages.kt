package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.*

@Composable
internal fun currentTools(): LedgerTools {
    val raw = LocalLedgerPrefs.current[toolKey]
    return remember(raw) { LedgerTools.decode(raw) }
}

@Composable
internal fun ToolCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
internal fun ToolDialog(
    title: String,
    close: () -> Unit,
    save: (() -> Unit)?,
    action: String = "保存",
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassAlertDialog(
        onDismissRequest = close,
        title = { Text(title) },
        text = {
            Column(
                Modifier.heightIn(max = dialogContentMaxHeight())
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        },
        confirmButton = {
            TextButton(enabled = save != null, onClick = { save?.invoke() }) { Text(action) }
        },
        dismissButton = { TextButton(close) { Text("取消") } },
    )
}

@Composable
internal fun ToolField(
    label: String,
    value: String,
    decimal: Boolean = false,
    change: (String) -> Unit,
) {
    OutlinedTextField(
        value,
        { change(it.take(if (decimal) 24 else 48)) },
        Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label) },
        keyboardOptions =
            KeyboardOptions(
                keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Text
            ),
    )
}

@Composable
internal fun TemplateButton(
    vm: LedgerViewModel,
    draft: BillTemplate,
    canUse: Boolean,
    use: (BillTemplate) -> Unit,
) {
    var show by remember { mutableStateOf(false) }
    IconButton({ show = true }, Modifier.size(36.dp)) {
        Icon(Icons.Outlined.Bookmarks, "常用模板", Modifier.size(20.dp))
    }
    if (!show) return
    val templates = currentTools().templates
    var title by remember { mutableStateOf("") }
    var include by remember { mutableStateOf(draft.amount > 0) }
    val valid =
        title.isNotBlank() &&
            draft.category.isNotBlank() &&
            templates.none { it.title == title.trim() }
    ToolDialog(
        "常用模板",
        { show = false },
        if (!valid) null
        else {
            {
                val item =
                    draft.copy(title = title.trim(), amount = if (include) draft.amount else 0)
                vm.changeTools { it.copy(templates = listOf(item) + it.templates) }
                show = false
            }
        },
        "存为模板",
    ) {
        templates.forEach { item ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier.weight(1f)
                        .clickable(enabled = canUse) {
                            show = false
                            use(item)
                        }
                        .padding(vertical = 8.dp)
                ) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        item.category +
                            " · " +
                            if (item.amount > 0) cash(item.amount, item.code) else item.code,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                IconButton({ vm.changeTools { it.copy(templates = it.templates - item) } }) {
                    Icon(Icons.Outlined.Delete, "删除" + item.title)
                }
            }
        }
        ToolField("新模板名称", title) { title = it }
        if (title.isNotBlank() && !valid) Text("请检查分类和模板名称是否重复")
        if (draft.amount > 0) ConfigSwitch("保存金额", include) { include = it }
    }
}

@Composable
internal fun RulesPage(vm: LedgerViewModel, cats: List<Category>, back: () -> Unit) {
    val rules = currentTools().rules
    var create by remember { mutableStateOf(false) }
    Column {
        FeatureHeader("分类规则", back) { TextButton({ create = true }) { Text("新增") } }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Text("按备注匹配，较长的关键词优先。手动选择分类后停止匹配。", style = MaterialTheme.typography.bodySmall) }
            if (rules.isEmpty()) item { Empty("暂无分类规则") }
            items(rules) { rule ->
                ToolCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(rule.keyword, style = MaterialTheme.typography.titleMedium)
                            Text(
                                (if (rule.type == "EXPENSE") "支出" else "收入") +
                                    " · " +
                                    rule.category +
                                    if (
                                        cats.none {
                                            it.type == rule.type && it.name == rule.category
                                        }
                                    )
                                        "（分类不存在）"
                                    else "",
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton({ vm.changeTools { it.copy(rules = it.rules - rule) } }) {
                            Icon(Icons.Outlined.Delete, "删除规则")
                        }
                    }
                }
            }
        }
    }
    if (create) {
        var keyword by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("EXPENSE") }
        val names = cats.filter { it.type == type }.map { it.name }
        var category by remember(type) { mutableStateOf(names.firstOrNull().orEmpty()) }
        val valid = keyword.isNotBlank() && category in names
        ToolDialog(
            "新增规则",
            { create = false },
            if (!valid) null
            else {
                {
                    val rule = MatchRule(keyword.trim(), type, category)
                    vm.changeTools { t ->
                        t.copy(
                            rules =
                                listOf(rule) +
                                    t.rules.filterNot {
                                        it.type == rule.type &&
                                            it.keyword.equals(rule.keyword, true)
                                    }
                        )
                    }
                    create = false
                }
            },
        ) {
            ToolField("备注关键词", keyword) { keyword = it }
            PickerField("类型", type, mapOf("EXPENSE" to "支出", "INCOME" to "收入")) { type = it }
            PickerField("分类", category, names.associateWith { it }) { category = it }
            if (rules.any { it.type == type && it.keyword.equals(keyword.trim(), true) })
                Text("保存将替换同名规则")
        }
    }
}

@Composable
internal fun DuplicatesPage(vm: LedgerViewModel, cats: List<Category>, back: () -> Unit) {
    val rows by vm.rawRows.collectAsState()
    val kept = currentTools().kept
    val pairs by
        produceState(emptyList<DuplicatePair>(), rows, kept) {
            value =
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    duplicatePairs(rows, kept)
                }
        }
    var delete by remember { mutableStateOf<Entry?>(null) }
    val records by vm.journal.collectAsState()
    val accounts = remember(records) { records.accounts().associateBy { it.uid } }
    Column {
        FeatureHeader("重复账单", back) {
            if (kept.isNotEmpty())
                TextButton({ vm.changeTools { it.copy(kept = emptySet()) } }) { Text("重查全部") }
        }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Text("同币种、同方向、同金额，间隔不超过 5 分钟。", style = MaterialTheme.typography.bodySmall) }
            if (pairs.isEmpty()) item { Empty("未发现疑似重复账单") }
            items(pairs) { pair ->
                ToolCard {
                    Text(
                        (if (pair.first.type == "EXPENSE") "支出 " else "收入 ") +
                            cash(pair.first.amount, pair.first.currencyCode),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    listOf(pair.first, pair.second).forEach { entry ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    listOfNotNull(
                                            cats.find { it.id == entry.categoryId }?.name,
                                            accounts[entry.accountId]?.name,
                                            entry.note.ifBlank { null },
                                        )
                                        .joinToString(" · ")
                                )
                                Text(
                                    Instant.ofEpochMilli(entry.occurredAt)
                                        .atZone(ZoneId.systemDefault())
                                        .format(
                                            java.time.format.DateTimeFormatter.ofPattern(
                                                "yyyy-MM-dd HH:mm:ss"
                                            )
                                        ),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            TextButton({ delete = entry }) { Text("移除") }
                        }
                    }
                    TextButton({ vm.changeTools { it.copy(kept = it.kept + pair.key) } }) {
                        Text("保留两笔")
                    }
                }
            }
        }
    }
    delete?.let { entry ->
        ToolDialog(
            "移入回收站？",
            { delete = null },
            {
                if (entry in rows) vm.deleteEntries(listOf(entry))
                delete = null
            },
            "移除",
        ) {
            Text(
                entry.date().toString() +
                    " · " +
                    cash(entry.amount, entry.currencyCode) +
                    " " +
                    entry.note
            )
        }
    }
}
