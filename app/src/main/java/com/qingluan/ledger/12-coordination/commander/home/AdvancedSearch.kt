package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.datastore.preferences.core.*
import java.time.LocalDate
import org.json.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvancedSearchDialog(
    vm: LedgerViewModel,
    cats: List<Category>,
    initial: BillSearch,
    dismiss: () -> Unit,
    apply: (BillSearch) -> Unit,
) {
    var state by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf("") }
    var custom by remember { mutableStateOf(false) }
    var save by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }

    val catalog = LocalTagCatalog.current
    val entries by vm.entries.collectAsState()
    val tagChoices =
        remember(catalog, entries, cats, state.type, state.categoryId, state.tagNames) {
            val ids =
                cats
                    .filter {
                        (state.type == "all" || it.type == state.type) &&
                            (state.categoryId == 0L || it.id == state.categoryId)
                    }
                    .map { it.id }
                    .toSet()
            (state.tagNames +
                    catalog.filter { it.categoryId in ids }.map { it.name } +
                    entries
                        .filter {
                            (state.type == "all" || it.type == state.type) &&
                                (state.categoryId == 0L || it.categoryId == state.categoryId)
                        }
                        .flatMap { TagCatalog.names(it.tags) })
                .distinct()
        }
    val context = LocalContext.current
    val prefs = LocalLedgerPrefs.current
    val presets =
        remember(prefs) { searchPresets(prefs[stringPreferencesKey("searchPresets")] ?: "{}") }
    SearchDialog(
        onDismissRequest = dismiss,
        title = { Text("高级搜索") },
        text = {
            Column(
                Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SearchSection {
                    OutlinedTextField(
                        state.keyword,
                        { state = state.copy(keyword = it.take(200)) },
                        Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp),
                        label = { Text("分类、备注、标签关键词", style = MaterialTheme.typography.bodySmall) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium,
                    )
                }
                PickerField(
                    "收支类型",
                    state.type,
                    linkedMapOf("all" to "全部", "EXPENSE" to "支出", "INCOME" to "收入"),
                ) { key ->
                    if (key != state.type)
                        state = state.copy(type = key, categoryId = 0, tagNames = emptyList())
                }
                val categories =
                    remember(cats, state.type) {
                        buildMap {
                            put("0", "不限")
                            cats
                                .filter { state.type == "all" || it.type == state.type }
                                .forEach {
                                    put(
                                        it.id.toString(),
                                        it.name +
                                            if (state.type == "all")
                                                (if (it.type == "INCOME") " · 收入" else " · 支出")
                                            else "",
                                    )
                                }
                        }
                    }
                PickerField("分类", state.categoryId.toString(), categories) { id ->
                    if (id.toLong() != state.categoryId)
                        state = state.copy(categoryId = id.toLong(), tagNames = emptyList())
                }
                val today = LocalDate.now()
                val dates = dateOptions(today)
                val limited = state.from != null || state.to != null

                val range =
                    if (!limited) "不限"
                    else if (custom) "自定义"
                    else dates.entries.find { it.value == Pair(state.from, state.to) }?.key ?: "自定义"
                PickerField(
                    "日期范围",
                    range,
                    (listOf("不限") + dates.keys + "自定义").associateWith { it },
                ) { key ->
                    custom = key == "自定义"
                    val span = dates[key]
                    state =
                        when {
                            custom ->
                                state.copy(
                                    from = state.from ?: today.withDayOfMonth(1),
                                    to = state.to ?: today,
                                )
                            else -> state.copy(from = span?.first, to = span?.second)
                        }
                }
                if (range == "自定义") {
                    DateField("开始日期", state.from ?: today.withDayOfMonth(1)) {
                        state = state.copy(from = it)
                    }
                    DateField("结束日期", state.to ?: today) { state = state.copy(to = it) }
                }
                CurrencyField(state.currency, all = true) { state = state.copy(currency = it) }
                SearchSection {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            state.minimum,
                            { state = state.copy(minimum = it.take(27)) },
                            Modifier.weight(1f).defaultMinSize(minHeight = 52.dp),
                            label = { Text("最小金额", style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                        OutlinedTextField(
                            state.maximum,
                            { state = state.copy(maximum = it.take(27)) },
                            Modifier.weight(1f).defaultMinSize(minHeight = 52.dp),
                            label = { Text("最大金额", style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                    }
                    if (state.minimum.isNotBlank() || state.maximum.isNotBlank())
                        Text("按原币金额筛选，不折算汇率。", style = MaterialTheme.typography.bodySmall)
                }
                PickerField(
                    "票据",
                    state.receipt,
                    linkedMapOf("any" to "不限", "yes" to "有票据", "no" to "无票据"),
                ) {
                    state = state.copy(receipt = it)
                }
                if (tagChoices.isNotEmpty()) {
                    PickerField(
                        "标签",
                        "",
                        tagChoices.associateWith { it },
                        state.tagNames.toSet(),
                        state.tagNames.joinToString("、").ifBlank { "不限" },
                    ) { tag ->
                        when {
                            tag in state.tagNames ->
                                state = state.copy(tagNames = state.tagNames - tag)
                            state.tagNames.size < 30 ->
                                state = state.copy(tagNames = state.tagNames + tag)
                            else -> error = "最多选择30个标签"
                        }
                    }
                    if (state.tagNames.size > 1)
                        PickerField(
                            "匹配方式",
                            state.tagMode,
                            mapOf("any" to "任一标签", "all" to "全部标签"),
                        ) {
                            state = state.copy(tagMode = it)
                        }
                    if (state.tagNames.isNotEmpty())
                        TextButton(onClick = { state = state.copy(tagNames = emptyList()) }) {
                            Text("清除标签筛选")
                        }
                }
                HorizontalDivider()
                SearchSection {
                    Text("常用条件", style = MaterialTheme.typography.titleSmall)
                    TextButton(
                        onClick = {
                            try {
                                state.validate()
                                save = true
                            } catch (e: Exception) {
                                error = e.message ?: "条件无效"
                            }
                        }
                    ) {
                        Text("保存当前筛选")
                    }
                    presets.forEach { (label, value) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = {
                                    custom = false
                                    state =
                                        value.copy(
                                            categoryId =
                                                if (
                                                    cats.any {
                                                        it.id == value.categoryId &&
                                                            (value.type == "all" ||
                                                                it.type == value.type)
                                                    }
                                                )
                                                    value.categoryId
                                                else 0
                                        )
                                },
                                Modifier.weight(1f),
                            ) {
                                Text(label)
                            }
                            IconButton(
                                onClick = {
                                    vm.action {
                                        context.preferences.edit {
                                            it[stringPreferencesKey("searchPresets")] =
                                                JSONObject()
                                                    .apply {
                                                        presets
                                                            .filterKeys { it != label }
                                                            .forEach { (k, v) -> put(k, v.json()) }
                                                    }
                                                    .toString()
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, "删除筛选$label")
                            }
                        }
                    }
                }
            }
        },
        error = error,
        confirmButton = {
            TextButton(
                onClick = {
                    try {
                        state.validate()
                        apply(state)
                        dismiss()
                    } catch (e: Exception) {
                        error = e.message ?: "条件无效"
                    }
                }
            ) {
                Text("应用")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = {
                        custom = false
                        state = BillSearch()
                        error = ""
                    }
                ) {
                    Text("重置")
                }
                TextButton(onClick = dismiss) { Text("取消") }
            }
        },
    )
    if (save)
        GlassAlertDialog(
            onDismissRequest = { save = false },
            title = { Text("保存筛选") },
            text = {
                OutlinedTextField(
                    name,
                    { name = it.take(24) },
                    label = { Text("名称（同名会替换）") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        val label = name.trim()
                        val value = state
                        vm.action {
                            context.preferences.edit { p ->
                                val existing =
                                    searchPresets(p[stringPreferencesKey("searchPresets")] ?: "{}")
                                        .toMutableMap()
                                require(existing.size < 10 || label in existing) { "最多保存10个筛选" }
                                existing[label] = value
                                p[stringPreferencesKey("searchPresets")] =
                                    JSONObject()
                                        .apply { existing.forEach { (k, v) -> put(k, v.json()) } }
                                        .toString()
                            }
                            save = false
                            vm.message.value = "筛选已保存"
                        }
                    },
                ) {
                    Text("保存")
                }
            },
            dismissButton = { TextButton(onClick = { save = false }) { Text("取消") } },
        )
}

@Composable
private fun SearchSection(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun SearchDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    error: String,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CompositionLocalProvider(LocalSettingsGroup provides false) {
            Surface(
                modifier =
                    Modifier.padding(horizontal = 24.dp)
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .fillMaxHeight(.76f)
                        .testTag("advanced-search-dialog")
                        .clearFocusOnBlankTap(),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Column {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                        ProvideTextStyle(MaterialTheme.typography.titleLarge, title)
                    }
                    HorizontalDivider()
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        ProvideTextStyle(MaterialTheme.typography.bodyMedium, text)
                    }
                    HorizontalDivider()
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (error.isNotEmpty())
                            Text(
                                error,
                                Modifier.padding(horizontal = 8.dp),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            dismissButton()
                            confirmButton()
                        }
                    }
                }
            }
        }
    }
}
