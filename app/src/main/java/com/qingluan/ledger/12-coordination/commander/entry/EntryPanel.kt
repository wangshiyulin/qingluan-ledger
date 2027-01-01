package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import java.time.*
import java.time.format.DateTimeFormatter
import org.json.JSONObject

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EntryPanel(
    original: Entry?,
    initial: LocalDate,
    cats: List<Category>,
    busy: Boolean,
    initialCurrency: String = "CNY",
    initialType: String = "EXPENSE",
    onManage: () -> Unit,
    onManageTags: (() -> Unit)? = null,
    draftReceipt: String? = null,
    updateDraftReceipt: ((String) -> Unit)? = null,
    vm: LedgerViewModel? = null,
    initialTransfer: Movement? = null,
    save: (Entry) -> Unit,
) {
    var transferActive by rememberSaveable { mutableStateOf(initialTransfer != null) }
    val stamp = initialTransfer?.let {
        Instant.ofEpochMilli(it.time).atZone(ZoneId.systemDefault())
    }
    val editingTransfer = initialTransfer != null && initialTransfer.amount > 0L
    var copying by rememberSaveable { mutableStateOf(false) }
    val source = original.takeUnless { copying }
    var account by rememberSaveable { mutableStateOf(original?.accountId) }
    var calculate by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val feedback = rememberAppFeedback("input")
    val density = androidx.compose.ui.platform.LocalDensity.current
    var currency by rememberSaveable { mutableStateOf(original?.currencyCode ?: initialCurrency) }
    var type by rememberSaveable {
        mutableStateOf(original?.type ?: initialType.takeIf { it == "INCOME" } ?: "EXPENSE")
    }
    var category by rememberSaveable { mutableLongStateOf(original?.categoryId ?: 0L) }
    var amount by rememberSaveable {
        mutableStateOf(original?.let { Money.text(it.amount, it.currencyCode) } ?: "")
    }
    var replaceAmountOnInput by rememberSaveable { mutableStateOf(original != null) }
    var receipt by remember { mutableStateOf(draftReceipt ?: original?.receipt ?: "") }
    var tags by rememberSaveable { mutableStateOf(original?.tags ?: "") }
    var note by rememberSaveable { mutableStateOf(original?.note ?: "") }
    var dateText by rememberSaveable {
        mutableStateOf((stamp?.toLocalDate() ?: original?.date() ?: initial).toString())
    }
    var timeText by rememberSaveable {
        mutableStateOf(
            (stamp?.toLocalTime()
                    ?: original?.let {
                        Instant.ofEpochMilli(it.occurredAt)
                            .atZone(ZoneId.systemDefault())
                            .toLocalTime()
                    }
                    ?: LocalTime.now())
                .format(DateTimeFormatter.ofPattern("HH:mm"))
        )
    }
    var manualDateTime by rememberSaveable {
        mutableStateOf(stamp != null || original != null || initial != LocalDate.now())
    }
    var dateTimeChanged by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(manualDateTime) {
        while (!manualDateTime) {
            val now = LocalDateTime.now()
            dateText = now.toLocalDate().toString()
            timeText = now.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))
            kotlinx.coroutines.delay(60_000L - System.currentTimeMillis() % 60_000L)
        }
    }

    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    var panelCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var noteCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val tools = currentTools()
    var manualCategory by rememberSaveable { mutableStateOf(original != null) }
    val matched =
        remember(note, type, tools.rules, cats) {
            tools.match(note, type)?.let { name ->
                cats.find { it.type == type && it.name == name }
            }
        }
    LaunchedEffect(matched, type, manualCategory, cats) {
        if (!manualCategory)
            category = matched?.id ?: cats.firstOrNull { it.type == type }?.id ?: 0L
    }
    val selected =
        remember(cats, category, type) { cats.find { it.id == category && it.type == type } }
    LaunchedEffect(cats, category, type) {
        if (selected == null && cats.isNotEmpty()) {
            category = cats.firstOrNull { it.type == type }?.id ?: 0L
        }
    }
    fun key(value: String) {
        feedback()
        val next =
            expressionAfterKey(amount, value, replaceAmountOnInput, Currencies.get(currency).digits)
        if (next != null) {
            amount = next
            replaceAmountOnInput = false
        }
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("entryDraft", 0) }
    var restore by rememberSaveable {
        mutableStateOf(original == null && vm != null && prefs.contains("data"))
    }
    if (restore && !transferActive)
        GlassAlertDialog(
            onDismissRequest = {},
            title = { Text("恢复未完成的记账？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        runCatching {
                            val j = JSONObject(prefs.getString("data", "")!!)
                            type = j.getString("type")
                            manualCategory = true
                            category = j.getLong("category")
                            currency = j.getString("currency")
                            amount = j.getString("amount")
                            note = j.getString("note")
                            tags = j.getString("tags")
                            dateText = j.getString("date")
                            timeText = j.getString("time")
                            account =
                                j.optString("account").takeIf { id ->
                                    vm?.journal?.value?.any {
                                        it.kind == "account" &&
                                            it.uid == id &&
                                            it.currency == currency
                                    } == true
                                }
                            receipt = j.optString("receipt")
                            updateDraftReceipt?.invoke(receipt)
                            manualDateTime = true
                        }
                        restore = false
                    }
                ) {
                    Text("恢复")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        prefs.edit().remove("data").apply()
                        restore = false
                    }
                ) {
                    Text("丢弃")
                }
            },
        )
    if (source == null && vm != null && !restore) {
        LaunchedEffect(
            amount,
            category,
            currency,
            note,
            tags,
            receipt,
            dateText,
            timeText,
            account,
            type,
        ) {
            if (
                amount.isNotBlank() ||
                    note.isNotBlank() ||
                    receipt.isNotBlank() ||
                    tags.isNotBlank()
            ) {
                val data =
                    JSONObject()
                        .put("type", type)
                        .put("category", category)
                        .put("currency", currency)
                        .put("amount", amount)
                        .put("note", note)
                        .put("tags", tags)
                        .put("date", dateText)
                        .put("time", timeText)
                        .put("account", account)
                        .put("receipt", receipt)
                prefs.edit().putString("data", data.toString()).apply()
            } else prefs.edit().remove("data").apply()
        }
    }
    val records = vm?.journal?.collectAsState()?.value.orEmpty()
    val accounts =
        remember(records, initialTransfer) {
            records.accounts().filter {
                !it.closed || it.uid == initialTransfer?.source || it.uid == initialTransfer?.target
            }
        }
    val old = initialTransfer?.takeIf { editingTransfer }
    var t by rememberSaveable {
        val m = initialTransfer
        val code = m?.currency ?: currency
        val other = accounts.find { it.uid == m?.target }?.currency ?: code
        mutableStateOf(
            TransferDraft(
                m?.source.orEmpty(),
                m?.target.orEmpty(),
                code,
                old?.let { Money.text(it.amount, code) }.orEmpty(),
                old?.let { Money.text(it.received, other) }.orEmpty(),
                old?.let { previous ->
                        vm?.rawRows
                            ?.value
                            ?.find { it.syncId == stableSyncId("", "fee:" + previous.uid) }
                            ?.let { Money.text(it.amount, code) }
                    }
                    .orEmpty(),
                m?.name.orEmpty(),
                replace = editingTransfer,
            )
        )
    }
    var visited by rememberSaveable { mutableStateOf(initialTransfer != null) }
    val other = accounts.find { it.uid == t.target }?.currency ?: t.code
    val inputCode = if (!transferActive) currency else if (t.field == "in") other else t.code
    if (calculate)
        CalculatorDialog(
            if (transferActive) t.input else amount,
            inputCode,
            { calculate = false },
        ) {
            if (transferActive) t = t.update(it)
            else {
                amount = it
                replaceAmountOnInput = false
            }
            calculate = false
        }
    val close = LocalEntryClose.current
    var deleting by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    if (deleting && old != null && vm != null)
        GlassAlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("删除转账？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleting = false
                        vm.action("账户流水") {
                            vm.bills.changeMovement(old, old, true)
                            close()
                        }
                    }
                ) {
                    Text("删除")
                }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("取消") } },
        )
    fun parsed(v: String, c: String) =
        Money.parse(v, c)
            ?: if (v.any { it in "+-" }) calculateAmount(v, c)?.let { Money.parse(it, c) } else null
    val outgoing = if (transferActive) parsed(t.out, t.code) else null
    val incoming = if (other == t.code) outgoing else parsed(t.received, other)
    val cost =
        if (t.fee.isBlank() || t.fee.matches(Regex("0([.]0+)?"))) 0L else parsed(t.fee, t.code)
    val canTransfer =
        !busy &&
            !saving &&
            outgoing != null &&
            incoming != null &&
            cost != null &&
            t.source != t.target &&
            accounts.any { it.uid == t.source && it.currency == t.code } &&
            accounts.any { it.uid == t.target }
    fun transferKey(k: String) {
        if (vm == null || saving) return
        feedback()
        when (k) {
            "完成",
            "再记" -> {
                if (!canTransfer) return
                val next =
                    (old ?: Movement(kind = "transfer", currency = t.code, amount = 0)).copy(
                        source = t.source,
                        target = t.target,
                        currency = t.code,
                        amount = outgoing,
                        received = incoming,
                        name = t.memo.trim(),
                        time =
                            resolveEntryTime(
                                old?.time,
                                LocalDate.parse(dateText),
                                LocalTime.parse(timeText),
                                manualDateTime,
                                dateTimeChanged,
                            ),
                    )
                saving = true
                vm.action("账户流水") {
                    try {
                        vm.bills.changeMovement(next, old, fee = cost)
                        if (k == "再记")
                            t =
                                t.copy(
                                    out = "",
                                    fee = "",
                                    memo = "",
                                    received = "",
                                    field = "out",
                                    replace = false,
                                )
                        else close()
                    } finally {
                        saving = false
                    }
                }
            }
            "计算" -> calculate = true
            "清空" -> t = t.update("")
            else ->
                expressionAfterKey(t.input, k, t.replace, Currencies.get(inputCode).digits)?.let {
                    t = t.update(it)
                }
        }
    }
    val hasAccount =
        remember(records, currency, account) {
            records.any {
                it.kind == "account" && it.currency == currency && (!it.closed || it.uid == account)
            }
        }
    val scheme = MaterialTheme.colorScheme
    val result =
        remember(amount, currency) {
            if (amount.any { it == '+' || it == '-' }) calculateAmount(amount, currency) else amount
        }
    val total = result?.let { Money.parse(it, currency) }
    val assistantPrefs = LocalLedgerPrefs.current
    val useAssistant = assistantPrefs[disableAi] != true && !transferActive
    val ready = !busy && total != null && selected != null
    fun submit(more: Boolean) {
        if (!ready) return
        val e =
            Entry(
                source?.id ?: 0L,
                type,
                total,
                category,
                resolveEntryTime(
                    source?.occurredAt,
                    LocalDate.parse(dateText),
                    LocalTime.parse(timeText),
                    manualDateTime,
                    dateTimeChanged,
                ),
                note,
                source?.createdAt ?: System.currentTimeMillis(),
                System.currentTimeMillis(),
                currencyCode = currency,
                tags = tags,
                receipt = receipt,
                accountId = account,
                syncId = source?.syncId ?: java.util.UUID.randomUUID().toString(),
            )

        if (more && source == null && vm != null)
            vm.save(e) {
                amount = ""
                note = ""
                tags = ""
                receipt = ""
                updateDraftReceipt?.invoke("")
                manualCategory = false
                category = 0L
                replaceAmountOnInput = false
                feedback()
                prefs.edit().remove("data").apply()
            }
        else save(e)
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = LocalEntryClose.current) { Icon(Icons.Outlined.Close, "关闭记账") }
            if (editingTransfer)
                Text("编辑转账", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            else {
                val options =
                    if (vm != null && source == null) listOf("支出", "收入", "转账")
                    else listOf("支出", "收入")
                fun selectType(i: Int) {
                    feedback()
                    focus.clearFocus()
                    keyboard?.hide()
                    transferActive = i == 2
                    if (transferActive && !visited) {
                        t = t.copy(code = currency, source = account.orEmpty())
                        visited = true
                    }
                    if (!transferActive) {
                        val next = if (i == 1) "INCOME" else "EXPENSE"
                        if (type != next) {
                            manualCategory = original != null
                            type = next
                            category = cats.firstOrNull { it.type == next }?.id ?: 0L
                        }
                    }
                }
                val selectedIndex = if (transferActive) 2 else if (type == "INCOME") 1 else 0
                Row(
                    Modifier.weight(1f)
                        .testTag("entry-types")
                        .tonalSegments(
                            options.size,
                            selectedIndex,
                            entryAccent(selectedIndex),
                            ::selectType,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    options.forEachIndexed { i, label ->
                        val active = i == selectedIndex
                        Box(
                            Modifier.weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .semantics {
                                    this.selected = active
                                    role = Role.Tab
                                }
                                .clickable(interactionSource = null, indication = null) {
                                    selectType(i)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                label,
                                color = if (active) scheme.surface else scheme.onSurfaceVariant,
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }
                }
            }
            if (editingTransfer)
                IconButton(onClick = { deleting = true }) {
                    Icon(Icons.Outlined.DeleteOutline, "删除转账")
                }
            else if (!transferActive)
                IconButton(onClick = onManage) {
                    Icon(Icons.Outlined.Category, "分类管理", Modifier.size(22.dp))
                }
            else Spacer(Modifier.width(48.dp))
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val columns = if (maxWidth < 320.dp) 4 else if (maxWidth >= 480.dp) 6 else 5
            val availableHeight = maxHeight
            // Keep all controls below the category/account pane at the same Y across tabs.
            val keyHeight = ((availableHeight - 461.dp) / 4).coerceIn(48.dp, 68.dp)
            val gridHeight = (availableHeight - 211.dp - keyHeight * 4).coerceIn(164.dp, 390.dp)
            val labelHeight =
                with(density) { MaterialTheme.typography.labelMedium.lineHeight.toDp() }
            val rowHeight =
                ((gridHeight - 2.dp) / 3).coerceIn(
                    maxOf(52.dp, labelHeight + 36.dp),
                    maxOf(92.dp, labelHeight + 36.dp),
                )
            val iconSize = (rowHeight - labelHeight - 8.dp).coerceIn(32.dp, 52.dp)
            val accent = entryAccent(if (transferActive) 2 else if (type == "INCOME") 1 else 0)
            Column(
                Modifier.fillMaxSize()
                    .testTag("entry-panel")
                    .onGloballyPositioned { panelCoordinates = it }
                    .pointerInput(focus, keyboard) {
                        // Observe the tap without consuming it or moving the keypad under the
                        // finger.
                        awaitEachGesture {
                            val down =
                                awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = PointerEventPass.Initial,
                                )
                            val panel = panelCoordinates
                            val field = noteCoordinates
                            if (
                                focused &&
                                    panel?.isAttached == true &&
                                    field?.isAttached == true &&
                                    !panel.localBoundingBoxOf(field).contains(down.position)
                            ) {
                                var moved = false
                                do {
                                    val event = awaitPointerEvent(PointerEventPass.Final)
                                    if (
                                        event.changes.any {
                                            (it.position - down.position).getDistance() >
                                                viewConfiguration.touchSlop
                                        }
                                    )
                                        moved = true
                                } while (event.changes.any { it.pressed })
                                if (!moved && focused) {
                                    focus.clearFocus()
                                    keyboard?.hide()
                                }
                            }
                        }
                    }
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val shown = if (transferActive) t.out else amount
                val shownCode = if (transferActive) t.code else currency
                val amountScroll = rememberScrollState()
                LaunchedEffect(shown, amountScroll.maxValue) {
                    amountScroll.scrollTo(amountScroll.maxValue)
                }
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 60.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Row(
                        Modifier.fillMaxWidth().noteLines(accent),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            when (shownCode) {
                                "CNY",
                                "JPY" -> "¥"
                                "USD" -> "$"
                                "EUR" -> "€"
                                else -> shownCode
                            },
                            color = accent,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(end = 6.dp),
                        )
                        Text(
                            shown.ifEmpty { Money.text(0, shownCode) },
                            Modifier.weight(1f, fill = false)
                                .horizontalScroll(amountScroll)
                                .clickable {
                                    if (transferActive && t.field != "out")
                                        t = t.copy(field = "out", replace = true)
                                    else calculate = true
                                }
                                .testTag(if (transferActive) "transfer-转出金额" else "entry-amount")
                                .semantics {
                                    contentDescription = "金额，${shown.ifEmpty{"0"}}"
                                    liveRegion = LiveRegionMode.Polite
                                },
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            maxLines = 1,
                        )
                        val preview =
                            if (!transferActive) result
                            else if (t.out.any { it in "+-" }) calculateAmount(t.out, t.code)
                            else null
                        if (preview != null && preview != shown)
                            Text(
                                " = $preview",
                                Modifier.weight(1f, fill = false)
                                    .horizontalScroll(rememberScrollState()),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        if (source != null && vm != null)
                            EntryActions(vm, source) {
                                copying = true
                                receipt = ""
                                updateDraftReceipt?.invoke("")
                                manualDateTime = false
                                dateTimeChanged = true
                                dateText = LocalDate.now().toString()
                                timeText =
                                    LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                            }
                    }
                    if (!transferActive) RateHint(currency, total)
                }
                val pane = Modifier.fillMaxWidth().height(gridHeight)
                if (transferActive)
                    TransferMiddle(t, accounts, other, pane) {
                        focus.clearFocus()
                        t = it
                    }
                else
                    Column(pane, horizontalAlignment = Alignment.CenterHorizontally) {
                        if (selected == null) TextButton(onClick = onManage) { Text("添加分类") }
                        androidx.compose.runtime.key(type) {
                            val choices = remember(cats, type) { cats.filter { it.type == type } }
                            val state = rememberLazyGridState()
                            LaunchedEffect(choices, category, columns) {
                                val index = choices.indexOfFirst { it.id == category }
                                if (
                                    index >= 0 &&
                                        state.layoutInfo.visibleItemsInfo.none { it.index == index }
                                )
                                    state.scrollToItem(index)
                            }
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(columns),
                                state = state,
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .weight(1f)
                                        .testTag("entry-category-grid"),
                            ) {
                                items(choices, key = { it.id }) { c ->
                                    val active = category == c.id
                                    val color =
                                        categoryTones(
                                            c.colorKey,
                                            scheme,
                                            LocalDarkAppearance.current,
                                        )
                                    Column(
                                        Modifier.fillMaxWidth()
                                            .height(rowHeight)
                                            .clip(RoundedCornerShape(16.dp))
                                            .testTag("entry-category-${c.id}")
                                            .semantics(mergeDescendants = true) {
                                                this.selected = active
                                                role = Role.Button
                                            }
                                            .clickable {
                                                feedback()
                                                focus.clearFocus()
                                                manualCategory = true
                                                category = c.id
                                            },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Box(
                                            Modifier.size(iconSize).categoryLight(active, color),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                icon(c.iconKey),
                                                null,
                                                Modifier.size(22.dp),
                                                tint =
                                                    if (active) color.onAccent
                                                    else color.onContainer,
                                            )
                                        }
                                        Text(
                                            c.name,
                                            Modifier.padding(top = 2.dp),
                                            fontWeight =
                                                if (active)
                                                    androidx.compose.ui.text.font.FontWeight.Bold
                                                else null,
                                            style = MaterialTheme.typography.labelMedium,
                                            color =
                                                if (active) scheme.onSurface
                                                else scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow =
                                                androidx.compose.ui.text.style.TextOverflow
                                                    .Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val showAccount = !transferActive && hasAccount
                    EntryMoment(
                        dateText,
                        timeText,
                        Modifier.weight(if (showAccount) 1.16f else 1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(scheme.surfaceContainerHigh),
                    ) { date, time ->
                        dateText = date.toString()
                        timeText = time.format(DateTimeFormatter.ofPattern("HH:mm"))
                        manualDateTime = true
                        dateTimeChanged = true
                    }
                    if (showAccount) {
                        val options =
                            remember(records, currency, account) {
                                mapOf("" to "无账户") +
                                    records
                                        .accounts()
                                        .filter {
                                            it.currency == currency &&
                                                (!it.closed || it.uid == account)
                                        }
                                        .associate { it.uid to it.name }
                            }
                        var choosing by remember { mutableStateOf(false) }
                        Box(
                            Modifier.weight(1f)
                                .padding(horizontal = 5.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(scheme.surfaceContainerHigh)
                        ) {
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .elasticClickable { choosing = true }
                                    .heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    options[account.orEmpty()] ?: "无账户",
                                    Modifier.weight(1f, fill = false),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                                Icon(Icons.Outlined.ArrowDropDown, null, Modifier.size(16.dp))
                            }
                            OptionMenu(choosing, options, account.orEmpty(), { choosing = false }) {
                                account = it.ifBlank { null }
                            }
                        }
                    }
                    Box(
                        Modifier.padding(start = if (showAccount) 0.dp else 5.dp)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(scheme.surfaceContainerHigh)
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CurrencyButton(if (transferActive) t.code else currency) {
                            if (transferActive) t = t.changeCode(it)
                            else if (currency != it) {
                                if (amount.isNotEmpty() && Money.parse(amount, it) == null)
                                    amount = ""
                                currency = it
                                account = null
                            }
                        }
                    }
                }
                CompactNoteField(
                    if (transferActive) t.memo else note,
                    { if (transferActive) t = t.copy(memo = it.take(80)) else note = it },
                    Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .onGloballyPositioned { noteCoordinates = it }
                        .onFocusChanged { focused = it.hasFocus }
                        .testTag("entry-note"),
                    placeholder = "备注",
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions =
                        KeyboardActions(
                            onDone = {
                                focus.clearFocus()
                                keyboard?.hide()
                            }
                        ),
                ) {
                    if (!transferActive) {
                        if (vm != null)
                            TemplateButton(
                                vm,
                                BillTemplate(
                                    "",
                                    type,
                                    selected?.name.orEmpty(),
                                    currency,
                                    total ?: 0L,
                                    note,
                                    tags,
                                    account.orEmpty(),
                                ),
                                source == null,
                            ) { item ->
                                val cat = cats.find {
                                    it.type == item.type && it.name == item.category
                                }
                                if (cat == null) {
                                    vm.message.value = "模板分类已失效"
                                    return@TemplateButton
                                }
                                val linked = accounts.find {
                                    it.uid == item.account && !it.closed && it.currency == item.code
                                }
                                if (item.account.isNotEmpty() && linked == null)
                                    vm.message.value = "模板账户不可用，请重新选择"
                                manualCategory = true
                                type = item.type
                                category = cat.id
                                account = linked?.uid
                                currency = item.code
                                amount =
                                    if (item.amount > 0) Money.text(item.amount, item.code) else ""
                                replaceAmountOnInput = true
                                note = item.note
                                tags = item.tags
                            }
                        EntryTagSelector(category, tags, { tags = it }, onManageTags)
                        ReceiptSelector(receipt) {
                            receipt = it
                            updateDraftReceipt?.invoke(it)
                        }
                    }
                }
                if (focused && !transferActive && !manualCategory && matched != null)
                    Text(
                        "规则匹配 · " + matched.name,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelSmall,
                    )
                if (focused && vm != null && !transferActive) {
                    val history by vm.rawRows.collectAsState()
                    val tips =
                        remember(history, category) {
                            history
                                .filter { it.categoryId == category && it.note.isNotBlank() }
                                .groupingBy { it.note }
                                .eachCount()
                                .entries
                                .sortedByDescending { it.value }
                                .take(5)
                        }
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        if (
                            useAssistant &&
                                assistantPrefs.get(aiCategory) != false &&
                                note.isNotBlank()
                        ) {
                            val suggested by
                                produceState<Long?>(null, note, type, history, cats) {
                                    value = null
                                    kotlinx.coroutines.delay(160)
                                    value =
                                        kotlinx.coroutines.withContext(
                                            kotlinx.coroutines.Dispatchers.Default
                                        ) {
                                            recommendCategory(
                                                note,
                                                history
                                                    .asSequence()
                                                    .filter {
                                                        it.type == type &&
                                                            it.id != source?.id &&
                                                            it.note.isNotBlank()
                                                    }
                                                    .take(1500)
                                                    .toList(),
                                                cats.filter { it.type == type },
                                            )
                                        }
                                }
                            cats
                                .find { it.id == suggested && it.id != category && it.type == type }
                                ?.let { candidate ->
                                    FilledTonalButton({
                                        manualCategory = true
                                        category = candidate.id
                                        feedback()
                                        focus.clearFocus()
                                        keyboard?.hide()
                                    }) {
                                        Text("AI 建议 · " + candidate.name)
                                    }
                                }
                        }
                        tips.forEach { t ->
                            TextButton(
                                onClick = {
                                    note = t.key
                                    focus.clearFocus()
                                }
                            ) {
                                Text(t.key.take(18))
                            }
                        }
                    }
                }

                val again = source == null && vm != null && !editingTransfer
                EntryKeypad(
                    keyHeight,
                    accent,
                    if (transferActive) canTransfer else ready,
                    again,
                    Currencies.get(inputCode).digits > 0,
                ) { value ->
                    focus.clearFocus()
                    keyboard?.hide()
                    if (transferActive) transferKey(value)
                    else
                        when (value) {
                            "完成" -> submit(false)
                            "再记" -> submit(true)
                            "计算" -> calculate = true
                            "清空" -> {
                                feedback()
                                amount = ""
                                replaceAmountOnInput = false
                            }
                            else -> key(value)
                        }
                }
            }
        }
    }
}

@Composable
internal fun EntryMoment(
    date: String,
    time: String,
    modifier: Modifier,
    choose: (LocalDate, LocalTime) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier.fillMaxWidth()
                .testTag("entry-date")
                .clip(RoundedCornerShape(14.dp))
                .semantics { contentDescription = "日期和时间，$date $time" }
                .elasticClickable { open = true }
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                Icons.Outlined.DateRange,
                null,
                Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(4.dp))
            Column(
                Modifier.weight(1f, fill = false),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    if (date.startsWith(LocalDate.now().year.toString()))
                        date.takeLast(5).replace("-", "/")
                    else date.drop(2).replace("-", "/"),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
                Text(
                    time,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Icon(Icons.Outlined.ArrowDropDown, null, Modifier.size(16.dp))
        }
        if (open)
            MomentMenu(LocalDate.parse(date), LocalTime.parse(time), "day", { open = false }) { d, t
                ->
                open = false
                choose(d, t)
            }
    }
}

// Fine engraved curves stay outside the central amount.
private fun Modifier.noteLines(accent: Color) = drawWithCache {
    val h = size.height
    val w = size.width * .28f
    val lines = Path()
    for (i in 0..8) {
        val d = i / 8f
        lines.moveTo(0f, h * (.12f + d * .56f))
        lines.cubicTo(w * .42f, h * (.10f + d * .94f), w * .58f, h * (.88f - d * .65f), w, h * .53f)
        lines.moveTo(size.width, h * (.88f - d * .56f))
        lines.cubicTo(
            size.width - w * .42f,
            h * (.9f - d * .94f),
            size.width - w * .58f,
            h * (.12f + d * .65f),
            size.width - w,
            h * .47f,
        )
    }
    val ink =
        Brush.horizontalGradient(
            0f to accent.copy(.13f),
            .12f to accent.copy(.42f),
            .28f to Color.Transparent,
            .72f to Color.Transparent,
            .88f to accent.copy(.42f),
            1f to accent.copy(.13f),
        )
    val stroke = androidx.compose.ui.graphics.drawscope.Stroke(.75.dp.toPx())
    onDrawBehind { drawPath(lines, ink, style = stroke) }
}

@Composable
private fun Modifier.categoryLight(selected: Boolean, tones: RegionColors): Modifier {
    val animate = motionAllowed(LocalEffects.current)
    val radius =
        androidx.compose.animation.core.animateDpAsState(
            if (selected) 13.dp else 22.dp,
            if (animate) androidx.compose.animation.core.spring(.68f, 480f)
            else androidx.compose.animation.core.snap(),
            label = "category corners",
        )
    val color =
        androidx.compose.animation.animateColorAsState(
            if (selected) tones.accent else tones.container,
            if (animate) androidx.compose.animation.core.tween(145)
            else androidx.compose.animation.core.snap(),
            label = "category tone",
        )
    return background(color.value, RoundedCornerShape(radius.value))
}
