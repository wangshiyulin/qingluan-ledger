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
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.*
import java.time.*

@Composable
fun FinancePage(
    vm: LedgerViewModel,
    page: String,
    back: () -> Unit,
    open: (String) -> Unit,
    onTransfer: (Movement) -> Unit = {},
) {
    val records by vm.journal.collectAsState()
    val rows by vm.rawRows.collectAsState()
    val accounts = remember(records) { records.accounts() }
    val flows = remember(records, rows) { postings(rows, records) }
    val totals = remember(records, flows) { balances(records, flows) }
    var formData by
        androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    val form = remember(formData) { formData?.let { Movement.read(org.json.JSONObject(it)) } }
    fun showForm(value: Movement?) {
        formData = value?.json()?.toString()
    }
    var pendingDelete by remember { mutableStateOf<Movement?>(null) }
    var detail by
        androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var unfolded by
        androidx.compose.runtime.saveable.rememberSaveable {
            mutableStateOf<List<String>>(emptyList())
        }
    val walletFeedback = rememberAppFeedback()
    val selected = accounts.find { it.uid == detail }
    val bills = remember(rows) { rows.associateBy(::entrySyncId) }
    val loans = remember(records) { records.filter { it.kind in listOf("lend", "borrow") } }
    val outstanding =
        remember(records) {
            val payments =
                records
                    .filter { it.kind == "repay" }
                    .groupBy { it.parent }
                    .mapValues { (_, v) -> v.sumOf { it.amount } }
            loans.associate { it.uid to it.amount - (payments[it.uid] ?: 0L) }
        }
    val settledLoans =
        remember(outstanding, loans) {
            loans.filter { outstanding[it.uid] == 0L }.associateBy { it.uid }
        }
    val context = LocalContext.current
    val keyPinned = remember { stringSetPreferencesKey("walletPinnedSettlements") }
    val prefs = LocalLedgerPrefs.current
    val pinned = prefs[keyPinned].orEmpty()
    val archived = settledLoans.filterKeys { it !in pinned }
    fun pin(id: String, show: Boolean) {
        vm.action("借贷归档") {
            context.preferences.edit {
                val ids = it[keyPinned].orEmpty()
                it[keyPinned] = if (show) ids + id else ids - id
            }
        }
    }
    val claims = records.filter { it.kind == "claim" && it.parent in bills }
    val today by vm.today.collectAsState()
    val recurring by vm.recurring.collectAsState()
    val plans by vm.installments.collectAsState()
    val main = LocalMainCurrency.current
    val hidden = LocalExperience.current.hideAmounts
    val assets = page == "资产管理"
    val cycles = planning().cards
    val statements =
        remember(accounts, cycles, flows, today) { cardDues(accounts, cycles, today, flows) }
    var currencyFilter by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    val positions =
        remember(accounts, totals, loans, outstanding, main) {
            walletPositions(accounts, totals, loans, outstanding, main)
        }
    val filter =
        selected?.currency ?: currencyFilter.takeIf { positions.size > 1 && it in positions }
    val paid =
        remember(records) {
            records
                .filter { it.kind == "paid" }
                .groupBy { it.parent }
                .mapValues { (_, rows) -> rows.sumOf { it.amount } }
        }
    val goals = currentTools().goals
    val goal =
        remember(goals, filter, accounts, totals) {
            goals
                .filter { filter == null || it.code == filter }
                .sortedBy { it.deadline }
                .let { list ->
                    list.find { (it.progressAmount(accounts, totals) ?: 0) < it.target }
                        ?: list.firstOrNull()
                }
        }
    fun create(kind: String) {
        val created =
            Movement(
                kind = kind,
                currency = filter ?: main,
                amount = 0,
                source = selected?.uid ?: "",
                position = accounts.size,
            )
        if (kind == "transfer") onTransfer(created) else showForm(created)
    }
    val overviewState = rememberLazyListState()
    val motion = motionAllowed(LocalEffects.current)
    val focus = selected?.uid
    var returnIndex by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    var returnOffset by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    fun pick(id: String?) {
        if (id != null) {
            returnIndex = overviewState.firstVisibleItemIndex
            returnOffset = overviewState.firstVisibleItemScrollOffset
            if (returnIndex != 0 || returnOffset != 0) overviewState.requestScrollToItem(0)
        } else if (
            returnIndex != overviewState.firstVisibleItemIndex ||
                returnOffset != overviewState.firstVisibleItemScrollOffset
        )
            overviewState.requestScrollToItem(returnIndex, returnOffset)
        detail = id
    }
    androidx.activity.compose.BackHandler(enabled = selected != null) { pick(null) }
    if (form?.kind == "account") {
        key(form.uid) {
            AccountStudio(vm, form, accounts.firstOrNull { it.uid == form.uid }, flows) {
                showForm(null)
            }
        }
        return
    }
    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxWidth().heightIn(min = if (assets) 72.dp else 48.dp),
            contentAlignment = Alignment.Center,
        ) {
            FeatureHeader(
                selected?.name ?: if (assets) "钱包" else page,
                when {
                    selected != null -> ({ pick(null) })
                    assets -> null
                    else -> back
                },
                16.dp,
            ) {
                if (assets && selected == null)
                    IconButton(onClick = { open("储蓄目标") }) { Icon(Icons.Outlined.Savings, "储蓄目标") }
                if (assets && selected == null)
                    IconButton(onClick = { open("借贷归档") }) {
                        Icon(Icons.Outlined.Inventory2, "借贷归档")
                    }
                if (assets)
                    Choice(
                        if (selected == null) "新增" else "管理",
                        if (selected != null)
                            mapOf(
                                "edit" to "账户设置",
                                "adjust" to "余额校准",
                                "transfer" to "转账",
                                "delete" to "删除账户",
                            )
                        else
                            mapOf(
                                "account" to "添加账户",
                                "transfer" to "转账 / 信用卡还款",
                                "lend" to "借出",
                                "borrow" to "借入",
                            ),
                    ) {
                        when (it) {
                            "edit" -> showForm(selected)
                            "delete" -> pendingDelete = selected
                            else -> create(it)
                        }
                    }
            }
        }
        val accountRows =
            remember(flows, selected?.uid) {
                if (selected == null) emptyList()
                else flows.filter { it.account == selected.uid }.sortedByDescending { it.time }
            }
        LazyColumn(
            Modifier.fillMaxSize(),
            state = overviewState,
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 16.dp + LocalDockInset.current),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (assets) {

                val c = filter.orEmpty()
                val group = accounts.filter { filter == null || it.currency == filter }
                if (selected == null) {
                    item("wallet-overview") {
                        WalletOverview(positions, filter ?: positions.keys.singleOrNull()) {
                            currencyFilter = it
                        }
                    }
                    item("money-tools") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            items(moneyPages) { label ->
                                TextButton({ open(label) }) { Text(label) }
                            }
                        }
                    }
                    item("goals") {
                        if (goal == null)
                            ProgressTile("储蓄目标", if (goals.isEmpty()) "设置目标" else "查看全部", null) {
                                open("储蓄目标")
                            }
                        else {
                            val saved = goal.progressAmount(accounts, totals)
                            ProgressTile(
                                "储蓄 · " + goal.title,
                                if (saved == null) "账户不可用"
                                else
                                    cash(saved, goal.code) +
                                        " / " +
                                        displayMoney(goal.target, goal.code),
                                saved?.let { (it.toFloat() / goal.target).coerceIn(0f, 1f) },
                            ) {
                                open("储蓄目标")
                            }
                        }
                    }

                    val waiting = claims.count {
                        !it.closed &&
                            (paid[it.parent] ?: 0L) < it.amount &&
                            (filter == null || it.currency == filter)
                    }
                    if (waiting > 0)
                        item("claims") { ProgressTile("待报销", "$waiting 笔", null) { open("报销管理") } }
                }
                if (group.isEmpty())
                    item("add:$c") {
                        AddWalletCard(
                            onClick = {
                                showForm(
                                    Movement(
                                        kind = "account",
                                        currency = filter ?: main,
                                        amount = 0,
                                        position = accounts.size,
                                    )
                                )
                            }
                        )
                    }
                else {
                    if (selected != null)
                        item("wallet-shortcuts") {
                            Column(Modifier.pageArrival(selected.uid)) {
                                Row(
                                    Modifier.fillMaxWidth().padding(top = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (!selected.closed) {
                                        WalletAction(
                                            "转账",
                                            androidx.compose.material.icons.Icons.Outlined
                                                .SwapHoriz,
                                        ) {
                                            create("transfer")
                                        }
                                        WalletAction(
                                            "余额校准",
                                            androidx.compose.material.icons.Icons.Outlined.Tune,
                                        ) {
                                            create("adjust")
                                        }
                                    }
                                    WalletAction(
                                        "编辑",
                                        androidx.compose.material.icons.Icons.Outlined.Edit,
                                    ) {
                                        showForm(selected)
                                    }
                                }
                            }
                        }
                    val expanded = c in unfolded
                    item("heading:$c") {
                        Row(
                            Modifier.fillMaxWidth()
                                .padding(horizontal = 4.dp)
                                .heightIn(min = 46.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("账户卡包", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "   " + group.size,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.weight(1f))
                            if (selected != null)
                                TextButton(
                                    onClick = { pick(null) },
                                    colors = transparentButtonColors(),
                                ) {
                                    Text("全部账户")
                                }
                            else if (group.size > 1)
                                TextButton(
                                    onClick = {
                                        walletFeedback()
                                        unfolded = if (expanded) unfolded - c else unfolded + c
                                    },
                                    colors = transparentButtonColors(),
                                ) {
                                    Text(if (expanded) "收起" else "展开")
                                }
                        }
                    }
                    val ordered =
                        if (selected == null) group
                        else listOf(selected) + group.filterNot { it.uid == focus }.takeLast(6)
                    itemsIndexed(ordered, key = { _, a -> "account:" + a.uid }) { i, a ->
                        val active = a.uid == focus
                        val behind = focus != null && !active
                        val depth = if (behind) ordered.lastIndex - i else 0
                        WalletCard(
                            a,
                            totals.getValue(a.uid),
                            expanded && focus == null || active,
                            i == ordered.lastIndex && !behind,
                            modifier =
                                Modifier.zIndex(if (active) 100f else i.toFloat())
                                    .then(
                                        if (motion)
                                            Modifier.animateItem(
                                                fadeInSpec = null,
                                                placementSpec =
                                                    androidx.compose.animation.core.spring(
                                                        .89f,
                                                        410f,
                                                    ),
                                                fadeOutSpec = null,
                                            )
                                        else Modifier
                                    ),
                            stacked = behind,
                            depth = depth,
                            active = active,
                            flip =
                                if (!active || group.size < 2) null
                                else
                                    { step ->
                                        walletFeedback()
                                        detail =
                                            group[
                                                    Math.floorMod(
                                                        group.indexOf(a) + step,
                                                        group.size,
                                                    )]
                                                .uid
                                    },
                        ) {
                            pick(if (focus == null) a.uid else null)
                        }
                    }
                }
                if (selected != null) {
                    item("actions") {
                        Column {
                            if (!hidden) {
                                val short =
                                    remember(selected, totals, recurring, plans, today) {
                                        firstShortfall(
                                            selected,
                                            totals.getValue(selected.uid),
                                            today,
                                            recurring,
                                            plans,
                                        )
                                    }
                                if (short != null)
                                    Text(
                                        "预计 " + short + " 余额不足 · 仅估算未来 30 天的周期支出和分期",
                                        Modifier.fillMaxWidth().padding(top = 12.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = decorAccent(0),
                                    )
                            }
                            SettingsHeading("账户流水")
                        }
                    }
                    if (accountRows.isEmpty()) item { Empty("暂无账户流水") }
                    items(accountRows) { p ->
                        LedgerLine(
                            p.title,
                            Instant.ofEpochMilli(p.time)
                                .atZone(ZoneId.systemDefault())
                                .toLocalDate()
                                .toString(),
                            cash(p.delta, selected.currency),
                        )
                    }
                } else {
                    val visible = loans.filterNot {
                        it.uid in archived ||
                            (positions.size > 1 && filter != null && it.currency != filter)
                    }
                    if (visible.isNotEmpty()) item { SettingsHeading("借入与借出") }
                    items(visible.reversed()) { l ->
                        val left = outstanding.getValue(l.uid)
                        LedgerLine(
                            l.name,
                            movementNames[l.kind] + if (l.due.isBlank()) "" else " · ${l.due}",
                            if (left == 0L) "已结清" else cash(left, l.currency),
                        ) {
                            showForm(l)
                        }
                        if (left == 0L)
                            TextButton({ pin(l.uid, false) }) { Text("重新归档 · " + l.name) }
                    }
                    val history =
                        records
                            .filter {
                                it.kind in listOf("transfer", "repay", "adjust") &&
                                    (filter == null ||
                                        positions.size == 1 ||
                                        it.currency == filter ||
                                        accounts.any { a ->
                                            a.uid == it.target && a.currency == filter
                                        }) &&
                                    !(it.kind == "repay" && it.parent in archived)
                            }
                            .reversed()
                    if (history.isNotEmpty()) item { SettingsHeading("资金变动") }
                    items(history) { m ->
                        LedgerLine(
                            if (m.kind == "transfer")
                                "${accounts.find{it.uid==m.source}?.name} → ${accounts.find{it.uid==m.target}?.name}"
                            else movementNames.getValue(m.kind),
                            m.name +
                                " " +
                                Instant.ofEpochMilli(m.time)
                                    .atZone(ZoneId.systemDefault())
                                    .toLocalDate(),
                            cash(m.amount, m.currency),
                        ) {
                            if (m.kind == "transfer") onTransfer(m) else showForm(m)
                        }
                    }
                }
            } else if (page == "借贷归档") {
                val repayments = records.filter { it.kind == "repay" }.groupBy { it.parent }
                if (archived.isEmpty()) item { EmptyPage("暂无已结清借贷") }
                items(
                    archived.values.sortedByDescending {
                        repayments[it.uid]?.maxOfOrNull { r -> r.time } ?: it.time
                    },
                    key = { it.uid },
                ) { loan ->
                    val payments = repayments[loan.uid].orEmpty()
                    ArchiveLoanCard(
                        loan,
                        payments,
                        ::showForm,
                        { pin(loan.uid, true) },
                        { vm.action("删除已结清借贷") { vm.bills.deleteSettledLoan(loan, payments) } },
                    )
                }
            } else if (page == "报销管理") {
                if (claims.isEmpty()) item { EmptyPage("暂无待报销账单") }
                claims
                    .groupBy { it.currency }
                    .forEach { (c, list) ->
                        val sum =
                            list
                                .filter { !it.closed }
                                .sumOf { claim ->
                                    claim.amount -
                                        records
                                            .filter {
                                                it.kind == "paid" && it.parent == claim.parent
                                            }
                                            .sumOf { it.amount }
                                }
                        item { SettingsHeading("待报销 · " + cash(sum, c)) }
                        items(list) { m ->
                            val left =
                                m.amount -
                                    records
                                        .filter { it.kind == "paid" && it.parent == m.parent }
                                        .sumOf { it.amount }
                            LedgerLine(
                                bills[m.parent]?.note.orEmpty().ifBlank { "报销申请" },
                                if (m.closed || left == 0L) "已结束" else "待到账",
                                cash(left, c),
                            ) {
                                showForm(m)
                            }
                        }
                    }
            } else {
                val tasks =
                    buildList<Triple<String, String, String>> {
                        addAll(statements)
                        recurring
                            .filter { it.enabled }
                            .forEach { add(Triple(it.nextDate, it.name, "周期账单")) }
                        plans
                            .filter { it.enabled && it.paidTerms < it.terms }
                            .forEach { add(Triple(it.nextDate, it.name, "分期账单")) }
                        loans
                            .filter { it.uid !in settledLoans }
                            .forEach { add(Triple(it.due, it.name, "资产管理")) }
                        claims
                            .filter {
                                !it.closed &&
                                    records
                                        .filter { p -> p.kind == "paid" && p.parent == it.parent }
                                        .sumOf { p -> p.amount } < it.amount
                            }
                            .forEach {
                                add(
                                    Triple(
                                        "",
                                        bills[it.parent]?.note.orEmpty().ifBlank { "待报销" },
                                        "报销管理",
                                    )
                                )
                            }
                    }
                if (tasks.isEmpty()) item { EmptyPage("暂无待办") }
                tasks
                    .groupBy { it.third }
                    .forEach { (kind, group) ->
                        item {
                            SettingsHeading(
                                (if (kind == "资产管理") "借入与借出" else kind) + " · " + group.size
                            )
                        }
                        items(group.sortedBy { it.first.ifBlank { "9999" } }) { t ->
                            val status =
                                when {
                                    t.first.isBlank() -> "待处理"
                                    t.first < today.toString() -> "已逾期"
                                    t.first == today.toString() -> "今天"
                                    t.first <= today.plusDays(7).toString() -> "近期"
                                    else -> "待办"
                                }
                            Surface(
                                Modifier.fillMaxWidth().elasticClickable { open(kind) },
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                            ) {
                                Row(
                                    Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(t.second, style = MaterialTheme.typography.titleMedium)
                                        if (t.first.isNotBlank())
                                            Text(
                                                t.first,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                    }
                                    Text(
                                        status,
                                        color =
                                            when (status) {
                                                "已逾期" -> MaterialTheme.colorScheme.error
                                                "今天" -> decorAccent(0)
                                                else -> MaterialTheme.colorScheme.primary
                                            },
                                    )
                                }
                            }
                        }
                    }
            }
        }
    }
    pendingDelete?.let { account ->
        GlassAlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除账户「${account.name}」？") },
            text = {
                Text("此操作无法撤销。该账户的余额和校准记录将移除，原账单、借贷和计划保留为无账户。涉及其他账户的转账会转为余额调整，其他账户的余额保持不变。")
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("取消") } },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        vm.action("删除账户") {
                            vm.bills.deleteAccount(account)
                            if (detail == account.uid) detail = null
                        }
                    },
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                ) {
                    Text("确认删除")
                }
            },
        )
    }
    form?.let { m ->
        MovementDialog(vm, m, { showForm(null) }, { showForm(it) }, totals[m.source] ?: 0)
    }
}

@Composable
private fun AddWalletCard(onClick: () -> Unit) {
    val accent = tabAccent(2, LocalDarkAppearance.current)
    val shape = RoundedCornerShape(24.dp)
    val base = MaterialTheme.colorScheme.surfaceContainerLow
    val edge = lerp(base, accent, .14f)
    Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        // Two card edges hint at the stacked wallet used after the first account is added.
        Box(
            Modifier.padding(horizontal = 26.dp)
                .fillMaxWidth()
                .height(44.dp)
                .background(accent.copy(.18f), shape)
        )
        Box(
            Modifier.padding(top = 7.dp, start = 13.dp, end = 13.dp)
                .fillMaxWidth()
                .height(44.dp)
                .background(lerp(base, accent, .32f), shape)
        )
        Row(
            Modifier.padding(top = 15.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(lerp(base, edge, .38f))
                .elasticClickable(onClick)
                .heightIn(min = 88.dp)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                Icons.Outlined.CreditCard,
                null,
                Modifier.size(40.dp)
                    .background(accent.copy(.12f), RoundedCornerShape(14.dp))
                    .padding(8.dp),
                tint = accent,
            )
            Text("添加账户", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Icon(
                Icons.Outlined.Add,
                null,
                Modifier.size(32.dp)
                    .background(accent, androidx.compose.foundation.shape.CircleShape)
                    .padding(5.dp),
                tint = base,
            )
        }
    }
}
