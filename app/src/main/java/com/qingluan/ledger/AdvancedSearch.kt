package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.DeleteOutline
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
import java.math.BigDecimal
import java.time.LocalDate
import org.json.*

data class BillSearch(
    val keyword: String = "",
    val type: String = "all",
    val categoryId: Long = 0,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    val currency: String = "all",
    val minimum: String = "",
    val maximum: String = "",
    val receipt: String = "any",
    val tagNames: List<String> = emptyList(),
    val tagMode: String = "any",
) {
    fun validate() {
        require(
            keyword.length <= 200 && type in listOf("all", "INCOME", "EXPENSE") && categoryId >= 0
        ) {
            "搜索条件无效"
        }
        require(from == null || to == null || !from.isAfter(to)) { "开始日期不能晚于结束日期" }
        require(currency == "all" || Currencies.contains(currency)) { "币种无效" }
        require(receipt in listOf("any", "yes", "no")) { "票据条件无效" }
        require(tagMode in listOf("any", "all")) { "标签匹配方式无效" }
        require(
            tagNames.size <= 30 &&
                tagNames.distinct().size == tagNames.size &&
                tagNames.all { name ->
                    name == name.trim() &&
                        name.length in 1..300 &&
                        name.none { it.isISOControl() || it in ",，、;；" }
                }
        ) {
            "标签筛选无效"
        }
        listOf(minimum, maximum).forEach {
            require(it.isEmpty() || it.matches(Regex("[0-9]{1,18}(\\.[0-9]{1,8})?"))) { "金额格式无效" }
        }
        require(
            minimum.isEmpty() || maximum.isEmpty() || BigDecimal(minimum) <= BigDecimal(maximum)
        ) {
            "最小金额不能大于最大金额"
        }
    }

    fun predicate(categories: Map<Long, Category> = emptyMap()): (Entry) -> Boolean {
        val min = minimum.takeIf { it.isNotEmpty() }?.let(::BigDecimal)
        val max = maximum.takeIf { it.isNotEmpty() }?.let(::BigDecimal)
        return { entry ->
            val priceMatches =
                if (min == null && max == null) true
                else {
                    val amount =
                        BigDecimal.valueOf(entry.amount, Currencies.get(entry.currencyCode).digits)
                    (min == null || amount >= min) && (max == null || amount <= max)
                }
            val entryTags = TagCatalog.names(entry.tags).toSet()
            val tagsMatch =
                tagNames.isEmpty() ||
                    if (tagMode == "all") tagNames.all { it in entryTags }
                    else tagNames.any { it in entryTags }
            (type == "all" || entry.type == type) &&
                priceMatches &&
                tagsMatch &&
                (from == null || !entry.date().isBefore(from)) &&
                (to == null || !entry.date().isAfter(to)) &&
                (categoryId == 0L || entry.categoryId == categoryId) &&
                (currency == "all" || entry.currencyCode == currency) &&
                (receipt == "any" || entry.receipt.isNotEmpty() == (receipt == "yes")) &&
                (keyword.isBlank() ||
                    entry.note.contains(keyword, true) ||
                    entry.tags.contains(keyword, true) ||
                    categories[entry.categoryId]?.name?.contains(keyword, true) == true)
        }
    }

    fun matches(entry: Entry, category: Category?): Boolean =
        predicate(category?.let { mapOf(it.id to it) } ?: emptyMap())(entry)

    fun json() =
        JSONObject()
            .put("keyword", keyword)
            .put("type", type)
            .put("categoryId", categoryId)
            .put("from", from?.toString() ?: "")
            .put("to", to?.toString() ?: "")
            .put("currency", currency)
            .put("minimum", minimum)
            .put("maximum", maximum)
            .put("receipt", receipt)
            .put("tagNames", JSONArray(tagNames))
            .put("tagMode", tagMode)

    companion object {
        fun decode(j: JSONObject) =
            BillSearch(
                    j.getString("keyword"),
                    j.getString("type"),
                    ArchiveJson.long(j, "categoryId"),
                    j.getString("from").takeIf { it.isNotEmpty() }?.let(LocalDate::parse),
                    j.getString("to").takeIf { it.isNotEmpty() }?.let(LocalDate::parse),
                    j.getString("currency"),
                    j.getString("minimum"),
                    j.getString("maximum"),
                    j.getString("receipt"),
                    if (j.has("tagNames"))
                        j.getJSONArray("tagNames").let { tags ->
                            require(tags.length() <= 30) { "标签筛选过多" }
                            (0 until tags.length()).map { tags.getString(it) }
                        }
                    else emptyList(),
                    j.optString("tagMode", "any"),
                )
                .also { it.validate() }
    }
}

fun searchPresets(raw: String): Map<String, BillSearch> = runCatching {
    require(raw.length <= 32000)
    val j = JSONObject(raw)
    require(j.length() <= 10)
    j.keys().asSequence().associateWith { key ->
        require(key.length in 1..24)
        BillSearch.decode(j.getJSONObject(key))
    }
}
    .getOrDefault(emptyMap())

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
    var save by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var currencies by remember { mutableStateOf(false) }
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
    val prefs by context.preferences.data.collectAsState(initial = emptyPreferences())
    val presets =
        remember(prefs) { searchPresets(prefs[stringPreferencesKey("searchPresets")] ?: "{}") }
    SearchDialog(
        onDismissRequest = dismiss,
        title = { Text("高级搜索") },
        text = {
            Column(
                Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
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
                SearchSection {
                    ConnectedButtonGroup(
                        options = listOf("all" to "全部", "EXPENSE" to "支出", "INCOME" to "收入"),
                        selected = state.type,
                        onSelected = { key ->
                            state = state.copy(type = key, categoryId = 0, tagNames = emptyList())
                        },
                        role = ConnectedRole.Tertiary,
                    )
                }
                SearchSection {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "限制日期范围",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Switch(
                            state.from != null || state.to != null,
                            onCheckedChange = { limited ->
                                state =
                                    if (limited)
                                        state.copy(
                                            from = LocalDate.now().withDayOfMonth(1),
                                            to = LocalDate.now(),
                                        )
                                    else state.copy(from = null, to = null)
                            },
                        )
                    }
                    if (state.from != null || state.to != null)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DateButton(state.from ?: LocalDate.now().withDayOfMonth(1)) {
                                state = state.copy(from = it)
                            }
                            DateButton(state.to ?: LocalDate.now()) { state = state.copy(to = it) }
                        }
                }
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { currencies = true }) {
                            Text(
                                if (state.currency == "all") "所有币种"
                                else currencyLabel(state.currency)
                            )
                        }
                        if (state.currency != "all")
                            TextButton(onClick = { state = state.copy(currency = "all") }) {
                                Text("取消币种限制")
                            }
                    }
                    Text(
                        "金额按原币数值筛选，不进行换算。",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                SearchSection {
                    SearchChoice(
                        "票据",
                        state.receipt,
                        linkedMapOf("any" to "不限", "yes" to "有票据", "no" to "无票据"),
                    ) {
                        state = state.copy(receipt = it)
                    }
                }
                HorizontalDivider()
                SearchSection {
                    Text("分类", style = MaterialTheme.typography.labelMedium)
                    LazyVerticalGrid(
                        GridCells.Adaptive(84.dp),
                        Modifier.heightIn(max = 160.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            cats.filter { state.type == "all" || it.type == state.type },
                            key = { it.id },
                        ) { c ->
                            FilterChip(
                                state.categoryId == c.id,
                                {
                                    state =
                                        state.copy(
                                            categoryId = if (state.categoryId == c.id) 0 else c.id,
                                            tagNames = emptyList(),
                                        )
                                },
                                label = {
                                    Text(
                                        c.name,
                                        maxLines = 1,
                                        style = MaterialTheme.typography.labelLarge,
                                        overflow =
                                            androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }
                    }
                }
                HorizontalDivider()
                SearchSection {
                    Text("标签", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("any" to "任一标签", "all" to "全部标签").forEach { (mode, label) ->
                            FilterChip(
                                state.tagMode == mode,
                                { state = state.copy(tagMode = mode) },
                                label = { Text(label) },
                            )
                        }
                    }
                    if (tagChoices.isEmpty())
                        Text("当前分类暂无标签", style = MaterialTheme.typography.bodySmall)
                    else
                        LazyVerticalGrid(
                            GridCells.Adaptive(84.dp),
                            Modifier.heightIn(max = 160.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(tagChoices, key = { it }) { tag ->
                                val selected = tag in state.tagNames
                                FilterChip(
                                    selected,
                                    {
                                        if (selected || state.tagNames.size < 30) {
                                            state =
                                                state.copy(
                                                    tagNames =
                                                        if (selected) state.tagNames - tag
                                                        else state.tagNames + tag
                                                )
                                        } else error = "最多选择30个标签"
                                    },
                                    label = {
                                        Text(
                                            tag,
                                            maxLines = 2,
                                            overflow =
                                                androidx.compose.ui.text.style.TextOverflow
                                                    .Ellipsis,
                                        )
                                    },
                                )
                            }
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
                                    state =
                                        value.copy(
                                            categoryId =
                                                if (
                                                    cats.any {
                                                        it.id == value.categoryId &&
                                                            it.type == value.type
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
                                Icon(Icons.Rounded.DeleteOutline, "删除筛选$label")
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
            Row {
                TextButton(
                    onClick = {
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
    if (currencies)
        CurrencyPicker(state.currency, { currencies = false }) {
            state = state.copy(currency = it)
            currencies = false
        }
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
        ApplyDialogGlass()
        CompositionLocalProvider(LocalSettingsGroup provides false) {
            Surface(
                modifier =
                    Modifier.padding(horizontal = 16.dp)
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .fillMaxHeight(.92f)
                        .testTag("advanced-search-dialog"),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Column {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp)) {
                        ProvideTextStyle(MaterialTheme.typography.titleLarge, title)
                    }
                    HorizontalDivider()
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        ProvideTextStyle(MaterialTheme.typography.bodyMedium, text)
                    }
                    HorizontalDivider()
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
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

@Composable
private fun SearchChoice(
    label: String,
    value: String,
    choices: Map<String, String>,
    update: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { open = true },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(choices[value] ?: value, style = MaterialTheme.typography.bodyMedium)
        Icon(Icons.Rounded.ArrowDropDown, null)
    }
    if (open)
        GlassAlertDialog(
            onDismissRequest = { open = false },
            title = { Text(label) },
            text = {
                Column {
                    choices.forEach { (key, name) ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                                selected = value == key,
                                role = androidx.compose.ui.semantics.Role.RadioButton,
                            ) {
                                update(key)
                                open = false
                            },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(value == key, onClick = null)
                            Text(name)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("取消") } },
        )
}
