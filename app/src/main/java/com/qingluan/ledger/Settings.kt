package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun Settings(
    vm: LedgerViewModel,
    cats: List<Category>,
    page: String,
    back: () -> Unit,
    open: (String) -> Unit = {},
) {
    val theme by vm.theme.collectAsState()
    val style by vm.appearance.collectAsState()
    val mainCurrency by vm.mainCurrency.collectAsState()
    var currencyPicker by remember { mutableStateOf(false) }

    var font by remember { mutableStateOf(false) }
    var palette by remember { mutableStateOf(false) }
    var appearance by remember { mutableStateOf(false) }
    var themeOrigin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val themeReveal = LocalThemeReveal.current
    var clear by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf<Category?>(null) }
    var deleting by remember { mutableStateOf<Category?>(null) }
    var migrating by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf<Long?>(null) }
    if (page in aboutPages) AboutPage(vm, page, back, open)
    else if (page == "同步") SyncPage(vm, back)
    else if (page == "回收站") TrashPage(vm, back)
    else if (page == "存储空间管理") StoragePage(vm, back)
    else if (page == "标签管理") TagManagementPage(vm, cats, back)
    else if (page in settingsSectionPages) SettingsSectionPage(page, back, open)
    else if (page == "标签统计") TagInsightsPage(vm.entries.collectAsState().value, cats, back)
    else if (page == "分期账单") InstallmentPage(vm, cats, back)
    else if (page == "周期账单") RecurringPage(vm, cats, back)
    else if (page == "预算管理") BudgetPage(vm, cats, back)
    else if (page == "其他设置") OtherSettingsPage(vm, back)
    else if (page == "分类管理")
        CategoryManager(
            cats,
            back,
            { edit = it },
            {
                deleting = it
                target = null
            },
            onMigrate = { migrating = true },
        ) { type, ids ->
            vm.action { vm.repository.reorderCategories(type, ids) }
        }
    else
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PageBackButton(back)
            }
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding =
                    PaddingValues(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (page == "个性化") {
                    item { SettingsHeading("外观") }
                    item {
                        SettingsGroup {
                            PreferenceCard(
                                "外观模式",
                                Icons.Rounded.Palette,
                                themeLabel(theme),
                                modifier =
                                    Modifier.onGloballyPositioned { coordinates ->
                                        themeOrigin = coordinates.boundsInWindow().center
                                    },
                            ) {
                                appearance = true
                            }
                            PreferenceCard("字体", Icons.Rounded.TextFields, fontSizeLabel(style)) {
                                font = true
                            }
                            PreferenceCard(
                                "配色",
                                Icons.Rounded.ColorLens,
                                paletteNames.getValue(normalizePalette(style.palette)),
                                enabled = style.palette != "system",
                                modifier = Modifier.testTag("manual-palette"),
                            ) {
                                palette = true
                            }
                            ConfigSwitch(
                                "动态配色",
                                style.palette == "system",
                                modifier = Modifier.testTag("system-dynamic"),
                                image = Icons.Rounded.AutoAwesome,
                            ) {
                                vm.dynamicPalette(it)
                            }
                            PreferenceCard(
                                "主币种",
                                Icons.Rounded.CurrencyExchange,
                                currencyLabel(mainCurrency),
                            ) {
                                currencyPicker = true
                            }
                        }
                    }
                    item { SettingsHeading("操作与统计") }
                    item {
                        SettingsGroup {
                            PreferenceCard("操作反馈", Icons.Rounded.TouchApp, "") { open("操作反馈") }
                            PreferenceCard("统计偏好", Icons.Rounded.QueryStats, "") { open("统计偏好") }
                        }
                    }
                }
                if (page in listOf("操作反馈", "列表显示", "统计偏好"))
                    item { SettingsGroup { ExperienceControls(vm, page) } }
                if (page == "数据保护") item { SettingsGroup { ProtectionControls(vm) } }
                if (page == "数据管理") {
                    item {
                        SettingsGroup {
                            TransferTools(vm)
                            SettingsActionCard("同步", Icons.Rounded.CloudSync, { open("同步") })
                        }
                    }
                    item {
                        SettingsGroup {
                            SettingsActionCard(
                                "数据保护",
                                Icons.Rounded.VerifiedUser,
                                { open("数据保护") },
                            )
                            SettingsActionCard("存储空间管理", Icons.Rounded.Storage, { open("存储空间管理") })
                            SettingsActionCard("回收站", Icons.Rounded.DeleteOutline, { open("回收站") })
                        }
                    }
                    item {
                        SettingsGroup {
                            SettingsActionCard(
                                "清空账单",
                                Icons.Rounded.DeleteOutline,
                                { clear = true },
                                danger = true,
                            )
                        }
                    }
                }
            }
        }
    if (currencyPicker)
        CurrencyPicker(mainCurrency, { currencyPicker = false }) {
            vm.mainCurrency(it)
            currencyPicker = false
        }
    if (migrating) CategoryMigrationDialog(vm, cats) { migrating = false }
    if (font) FontDialog(vm, style) { font = false }
    LaunchedEffect(style.palette) { if (style.palette == "system") palette = false }
    if (palette && style.palette != "system") PaletteDialog(vm, style) { palette = false }
    if (appearance)
        GlassAlertDialog(
            onDismissRequest = { appearance = false },
            title = { Text("外观模式") },
            text = {
                Column {
                    listOf("system", "light", "dark").forEach { value ->
                        Row(
                            Modifier.fillMaxWidth()
                                .selectable(
                                    selected = theme == value,
                                    role = androidx.compose.ui.semantics.Role.RadioButton,
                                    onClick = {
                                        appearance = false
                                        if (value != theme) {
                                            themeReveal?.change?.invoke(themeOrigin, value)
                                                ?: vm.theme(value)
                                        }
                                    },
                                )
                                .heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(theme == value, onClick = null)
                            Text(themeLabel(value))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { appearance = false }) { Text("取消") } },
        )
    if (clear)
        GlassAlertDialog(
            onDismissRequest = { clear = false },
            title = { Text("清空全部账单？") },
            text = { Text("全部账单移入回收站，保留分类与周期规则。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.action {
                            vm.repository.recycle(
                                vm.repository.dao.allEntries().map { it.id }.toSet()
                            )
                            vm.clearUndo()
                            vm.message.value = "全部账单已移入回收站"
                        }
                        clear = false
                    }
                ) {
                    Text("清空")
                }
            },
            dismissButton = { TextButton(onClick = { clear = false }) { Text("取消") } },
        )
    edit?.let { c ->
        CategoryEditorDialog(c, { edit = null }) { updated ->
            vm.action {
                vm.repository.category(updated)
                edit = null
            }
        }
    }
    deleting?.let { c ->
        GlassAlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("删除 ${c.name}？") },
            text = {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.heightIn(max = 320.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(cats.filter { it.type == c.type && it.id != c.id }, key = { it.id }) {
                        other ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { target = other.id }
                                .heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(target == other.id, { target = other.id })
                            Text(
                                other.name,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.action {
                            vm.repository.remove(c, target)
                            deleting = null
                        }
                    }
                ) {
                    Text("迁移并删除")
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("取消") } },
        )
    }
}

private fun themeLabel(value: String) =
    when (value) {
        "light" -> "浅色模式"
        "dark" -> "深色模式"
        else -> "跟随系统"
    }

@Composable
fun SettingsHome(vm: LedgerViewModel, rows: List<Entry>, open: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = LocalFloatingBottomInset.current + 72.dp)
    ) {
        val categories by vm.categories.collectAsState()
        ProfileHeader(vm, rows, categories)
        val groups =
            listOf(
                listOf(
                    "个性化" to Icons.Rounded.Palette,
                    "分类管理" to Icons.Rounded.Category,
                    "标签管理" to Icons.Rounded.Sell,
                ),
                listOf(
                    "账单管理" to Icons.AutoMirrored.Rounded.EventNote,
                    "数据管理" to Icons.Rounded.FolderOpen,
                ),
                listOf("其他设置" to Icons.Rounded.MoreHoriz, "关于" to Icons.Rounded.Info),
            )
        groups.forEach { group ->
            SettingsGroup(Modifier.padding(bottom = 14.dp)) {
                group.forEach { (label, image) ->
                    ListItem(
                        modifier = Modifier.fillMaxWidth().elasticClickable { open(label) },
                        headlineContent = { Text(label) },
                        leadingContent = {
                            Icon(
                                image,
                                null,
                                Modifier.size(24.dp),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        trailingContent = {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                null,
                                Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
        TextButton(
            onClick = {
                if (!openAboutLink(context, AboutLinks.github)) vm.message.value = "无法打开仓库链接"
            },
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp),
        ) {
            Icon(Icons.Rounded.StarOutline, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("给项目 Star")
        }
    }
}

@Composable
private fun PreferenceCard(
    label: String,
    image: ImageVector,
    value: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    click: () -> Unit,
) {
    Surface(
        modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else .38f)
            .then(
                if (enabled) Modifier.elasticClickable(click) else Modifier.semantics { disabled() }
            ),
        shape = settingsItemShape(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        ListItem(
            headlineContent = { Text(label) },
            leadingContent = { Icon(image, null, tint = settingsIconColor()) },
            trailingContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (value.isNotBlank())
                        Text(
                            value,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    Icon(
                        Icons.Rounded.ChevronRight,
                        null,
                        Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            colors =
                ListItemDefaults.colors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent
                ),
        )
    }
}

@Composable
fun SettingsActionCard(
    label: String,
    image: ImageVector,
    click: () -> Unit,
    danger: Boolean = false,
) {
    Surface(
        Modifier.fillMaxWidth().elasticClickable(click),
        shape = settingsItemShape(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        ListItem(
            headlineContent = {
                Text(
                    label,
                    color =
                        if (danger) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurface,
                )
            },
            leadingContent = {
                Icon(
                    image,
                    null,
                    tint = settingsIconColor(),
                )
            },
            trailingContent = { Icon(Icons.Rounded.ChevronRight, null) },
            colors =
                ListItemDefaults.colors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent
                ),
        )
    }
}
