package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp

@Composable
fun Settings(
    vm: LedgerViewModel,
    cats: List<Category>,
    page: String,
    budgetMonth: java.time.LocalDate? = null,
    back: () -> Unit,
    open: (String) -> Unit = {},
) {
    val theme by vm.theme.collectAsState()
    val style by vm.appearance.collectAsState()
    val mainCurrency by vm.mainCurrency.collectAsState()
    var currencyPicker by remember { mutableStateOf(false) }

    var font by remember { mutableStateOf(false) }
    var themeOrigin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val themeReveal = LocalThemeReveal.current
    var clear by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf<Category?>(null) }
    var deleting by remember { mutableStateOf<Category?>(null) }
    var migrating by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf<Long?>(null) }
    if (page == "设置") SettingsDirectory(vm, open, back)
    else if (page == "分类规则") RulesPage(vm, cats, back)
    else if (page == "重复账单") DuplicatesPage(vm, cats, back)
    else if (page == "订阅日历") CalendarPage(vm, back, open)
    else if (page in moneyPages) MoneyPage(vm, page, back, open)
    else if (page == "储蓄目标") GoalsPage(vm, back)
    else if (page == "使用说明") GuidePage(back)
    else if (page in aboutPages) AboutPage(vm, page, back, open)
    else if (page in listOf("报销管理", "账单待办", "借贷归档")) FinancePage(vm, page, back, open)
    else if (page == "自动备份") BackupSchedulePage(vm, back)
    else if (page == "同步") SyncPage(vm, back, open)
    else if (page == "回收站") TrashPage(vm, back)
    else if (page == "存储空间管理") StoragePage(vm, back)
    else if (page == "标签管理") TagManagementPage(vm, cats, back)
    else if (page in settingsSectionPages) SettingsSectionPage(page, back, open)
    else if (page == "标签统计") TagInsightsPage(vm.entries.collectAsState().value, cats, back)
    else if (page == "分期账单") InstallmentPage(vm, cats, back)
    else if (page == "周期账单") RecurringPage(vm, cats, back)
    else if (page == "预算管理") BudgetPage(vm, cats, budgetMonth, back)
    else if (page == "通知设置") NotificationSettings(back)
    else if (page == "AI记账") AiPage(vm, cats, back)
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
            vm.action("分类排序") { vm.bills.reorderCategories(type, ids) }
        }
    else
        Column(Modifier.fillMaxSize()) {
            FeatureHeader(page, back)
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding =
                    PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (page == "个性化") {
                    item { SettingsHeading("外观") }
                    item {
                        SettingsGroup {
                            AppearanceMenu(
                                "外观模式",
                                Icons.Outlined.Palette,
                                theme,
                                listOf("system", "light", "dark").associateWith(::themeLabel),
                                Modifier.onGloballyPositioned {
                                    themeOrigin = it.boundsInWindow().center
                                },
                            ) { value ->
                                if (value != theme)
                                    themeReveal?.change?.invoke(themeOrigin, value)
                                        ?: vm.theme(value)
                            }
                            val custom = style.fontSize == "custom" || style.fontFamily == "custom"
                            AppearanceMenu(
                                "字体",
                                Icons.Outlined.TextFields,
                                if (custom) "custom" else "system",
                                fontSizes,
                            ) { value ->
                                if (value == "custom") font = true
                                else
                                    vm.applyFont(
                                        "system",
                                        style.customFontPercent,
                                        "system",
                                        style.customFontId,
                                    ) {}
                            }
                            Box(Modifier.fillMaxWidth()) {
                                PreferenceCard(
                                    "主币种",
                                    Icons.Outlined.CurrencyExchange,
                                    currencyLabel(mainCurrency),
                                    dropdown = true,
                                ) {
                                    currencyPicker = true
                                }
                                if (currencyPicker)
                                    CurrencyPicker(mainCurrency, { currencyPicker = false }) {
                                        vm.mainCurrency(it)
                                    }
                            }
                        }
                    }
                    item { SettingsHeading("收支颜色") }
                    item { FlowColors(vm) }
                    item { SettingsHeading("参考汇率") }
                    item { RateSettings(vm) }
                    item { SettingsHeading("操作与统计") }
                    item {
                        SettingsGroup {
                            PreferenceCard("操作反馈", Icons.Outlined.TouchApp, "") { open("操作反馈") }
                            PreferenceCard("统计偏好", Icons.Outlined.QueryStats, "") { open("统计偏好") }
                        }
                    }
                }
                if (page in listOf("操作反馈", "列表显示", "统计偏好"))
                    item { SettingsGroup { ExperienceControls(vm, page) } }
                if (page == "数据保护") item { SettingsGroup { ProtectionControls(vm) } }
                if (page == "数据管理") {
                    item { TransferTools(vm) }
                    item { SettingsHeading("安全与存储") }
                    item {
                        SettingsGroup {
                            SettingsActionCard(
                                "数据保护",
                                Icons.Outlined.VerifiedUser,
                                { open("数据保护") },
                            )
                            SettingsActionCard("存储空间管理", Icons.Outlined.Storage, { open("存储空间管理") })
                            SettingsActionCard("回收站", Icons.Outlined.DeleteOutline, { open("回收站") })
                        }
                    }
                    item {
                        SettingsGroup {
                            SettingsActionCard(
                                "清空账单",
                                Icons.Outlined.DeleteOutline,
                                { clear = true },
                                danger = true,
                            )
                        }
                    }
                }
            }
        }
    if (migrating) CategoryMigrationDialog(vm, cats) { migrating = false }
    if (font) FontDialog(vm, style) { font = false }
    if (clear)
        GlassAlertDialog(
            onDismissRequest = { clear = false },
            title = { Text("清空全部账单？") },
            text = { Text("全部账单移入回收站，保留分类与周期规则。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.action("清空账单") {
                            vm.bills.recycleAll()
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
            vm.action("分类编辑") {
                vm.bills.category(updated)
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
                        vm.action("分类删除") {
                            vm.bills.remove(c, target)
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
