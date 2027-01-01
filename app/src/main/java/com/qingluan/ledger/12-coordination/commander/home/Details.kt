package com.qingluan.ledger

import android.app.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.unit.*
import java.time.*

@Composable
fun Details(
    rows: List<Entry>,
    cats: List<Category>,
    onEdit: (Entry) -> Unit,
    onDelete: (Entry) -> Unit,
    vm: LedgerViewModel? = null,
    quickSearch: Boolean = false,
    consumeSearch: () -> Unit = {},
    openRecurring: () -> Unit = {},
    openDuplicates: (() -> Unit)? = null,
    openCalendar: () -> Unit = {},
) {
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var selectedIds by rememberSaveable { mutableStateOf<Set<Long>>(emptySet()) }
    fun leaveSelection() {
        selectionMode = false
        selectedIds = emptySet()
    }
    val selectionBackProgress =
        rememberPredictiveDismiss(selectionMode && LocalRouteActive.current, ::leaveSelection)
    DisposableEffect(Unit) { onDispose { vm?.multiSelecting?.value = false } }
    val routeActive = LocalRouteActive.current
    LaunchedEffect(selectionMode, routeActive) {
        vm?.multiSelecting?.value = selectionMode && routeActive
    }
    val recurring by
        (vm?.recurring ?: kotlinx.coroutines.flow.MutableStateFlow(emptyList<RecurringBill>()))
            .collectAsState()
    val today by
        (vm?.today ?: kotlinx.coroutines.flow.MutableStateFlow(LocalDate.now())).collectAsState()
    val plans = vm?.installments?.collectAsState()?.value.orEmpty()
    val journal = vm?.journal?.collectAsState()?.value.orEmpty()
    val subscriptions = currentTools().renewals
    val nextRenewal =
        remember(subscriptions, recurring) {
            val ids = subscriptions.mapTo(hashSetOf()) { it.id }
            recurring
                .filter { it.enabled && recurringSyncId(it) in ids }
                .minByOrNull { it.nextDate }
        }
    val soon = today.plusDays(7).toString()
    val cardRules = planning().cards
    val originals =
        if (cardRules.isEmpty()) emptyList() else vm?.rawRows?.collectAsState()?.value.orEmpty()
    val cardsDue =
        remember(cardRules, originals, journal, today) {
            if (cardRules.isEmpty()) 0
            else
                cardDues(journal.accounts(), cardRules, today, postings(originals, journal)).count {
                    it.first <= soon
                }
        }
    val due =
        cardsDue +
            remember(recurring, plans, rows, journal, soon) {
                val claimed = journal.any { it.kind == "claim" && !it.closed }
                val entries = if (claimed) rows.mapTo(hashSetOf(), ::entrySyncId) else emptySet()
                val paid = mutableMapOf<String, Long>()
                val settled = mutableMapOf<String, Long>()
                for (m in journal) {
                    if (m.kind == "paid") paid[m.parent] = (paid[m.parent] ?: 0L) + m.amount
                    if (m.kind == "paid" || m.kind == "refund" || m.kind == "repay")
                        settled[m.parent] = Math.addExact(settled[m.parent] ?: 0L, m.amount)
                }
                recurring.count { it.enabled && it.nextDate <= soon } +
                    plans.count { it.enabled && it.paidTerms < it.terms && it.nextDate <= soon } +
                    journal.count { m ->
                        when (m.kind) {
                            "claim" ->
                                !m.closed &&
                                    m.parent in entries &&
                                    (paid[m.parent] ?: 0L) < m.amount
                            "lend",
                            "borrow" ->
                                m.due.isNotEmpty() &&
                                    m.due <= soon &&
                                    (settled[m.uid] ?: 0L) < m.amount
                            else -> false
                        }
                    }
            }
    var month by rememberSaveable { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }
    var query by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("all") }
    var category by rememberSaveable { mutableLongStateOf(0L) }
    var from by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var to by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var filter by remember { mutableStateOf(false) }
    var advanced by
        rememberSaveable(
            stateSaver =
                androidx.compose.runtime.saveable.Saver<BillSearch, String>(
                    save = { it.json().toString() },
                    restore = { BillSearch.decode(org.json.JSONObject(it)) },
                )
        ) {
            mutableStateOf(BillSearch())
        }
    var advancedAllDates by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Entry?>(null) }
    var swipedId by remember { mutableStateOf<Long?>(null) }
    var search by rememberSaveable { mutableStateOf(false) }
    var searchBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    fun closeSearch() {
        search = false
        query = ""
        focusManager.clearFocus()
        keyboard?.hide()
    }
    LaunchedEffect(quickSearch, routeActive) {
        if (quickSearch && routeActive) {
            leaveSelection()
            filter = false
            search = true
            consumeSearch()
        }
    }
    androidx.activity.compose.BackHandler(
        enabled = search && routeActive && !selectionMode && !filter
    ) {
        closeSearch()
    }
    val period = DateSpan.month(month)
    val zone = ZoneId.systemDefault()
    val advancedMatch = remember(advanced) { advanced.predicate() }
    val searchCategories = remember(cats) { cats.associateBy { it.id } }
    val scoped =
        remember(rows, cats, period, category, query, from, to, zone, advanced, advancedAllDates) {
            rows.filter { e ->
                (if (advancedAllDates) true
                else if (from != null || to != null)
                    (from == null || !e.date().isBefore(from)) &&
                        (to == null || !e.date().isAfter(to))
                else period.contains(e)) &&
                    (category == 0L || e.categoryId == category) &&
                    advancedMatch(e) &&
                    (query.isBlank() ||
                        e.note.contains(query, true) ||
                        e.tags.contains(query, true) ||
                        searchCategories[e.categoryId]?.name?.contains(query, true) == true)
            }
        }
    val matched =
        remember(scoped, type) { if (type == "all") scoped else scoped.filter { it.type == type } }
    var collection by rememberSaveable { mutableStateOf("all") }
    val dayFilterEnabled = !advancedAllDates && from == null && to == null
    var selectedDay by rememberSaveable(month, dayFilterEnabled) { mutableIntStateOf(0) }
    val collected =
        remember(matched, collection, search) {
            when {
                search -> matched
                collection == "receipt" -> matched.filter { it.receipt.isNotEmpty() }
                collection == "note" -> matched.filter { it.note.isNotBlank() }
                else -> matched
            }
        }
    val filtered =
        remember(collected, selectedDay, search, dayFilterEnabled) {
            if (selectedDay == 0 || search || !dayFilterEnabled) collected
            else collected.filter { it.date().dayOfMonth == selectedDay }
        }
    LaunchedEffect(filtered) { vm?.currentExportIds?.value = filtered.map { it.id }.toSet() }
    val display = LocalExperience.current
    val byAmount = display.order in listOf("low", "high")
    val grouped =
        remember(filtered, zone, display.order) {
            if (byAmount)
                filtered
                    .sortedWith(
                        if (display.order == "high") compareByDescending<Entry> { it.amount }
                        else compareBy<Entry> { it.amount }
                    )
                    .groupBy { it.currencyCode }
            else
                (if (display.order == "old") filtered.asReversed() else filtered).groupBy {
                    it.date().toString()
                }
        }
    var visibleCount by
        rememberSaveable(month, type, category, from, to, query, advanced, advancedAllDates) {
            mutableIntStateOf(50)
        }
    val normalList = rememberLazyListState()
    val searchList = rememberLazyListState()
    val listState = if (search) searchList else normalList
    var previousQuery by rememberSaveable { mutableStateOf(query) }
    LaunchedEffect(search, query) {
        if (search && previousQuery != query) searchList.scrollToItem(0)
        previousQuery = query
    }
    LaunchedEffect(listState, filtered.size) {
        snapshotFlow {
            listState.layoutInfo.let {
                it.visibleItemsInfo.lastOrNull()?.index to it.totalItemsCount
            }
        }
            .collect { (last, total) ->
                if (last != null && last >= total - 8 && visibleCount < filtered.size)
                    visibleCount = minOf(visibleCount + 50, filtered.size)
            }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                HomeToolbar(
                    query,
                    { query = it },
                    search,
                    { search = true },
                    ::closeSearch,
                    { searchBounds = it },
                    {
                        keyboard?.hide()
                        focusManager.clearFocus()
                        filter = true
                    },
                    openDuplicates = openDuplicates,
                    filtered =
                        query.isNotBlank() ||
                            type != "all" ||
                            advanced != BillSearch() ||
                            advancedAllDates ||
                            category != 0L ||
                            from != null ||
                            to != null,
                )
            }
            LazyColumn(
                Modifier.fillMaxSize()
                    .testTag("details-page")
                    .onBlankTap(search, searchBounds, ::closeSearch),
                state = listState,
                contentPadding =
                    PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 20.dp + LocalDockInset.current,
                    ),
            ) {
                if (search)
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                when {
                                    advancedAllDates -> "全部日期"
                                    from != null || to != null -> "${from?:"不限"} 至 ${to?:"不限"}"
                                    else -> "${month.year} 年 ${month.monthValue} 月"
                                },
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "${filtered.size} 笔",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (query.isBlank()) {
                            val common =
                                remember(scoped, cats) {
                                    scoped
                                        .groupingBy { it.categoryId }
                                        .eachCount()
                                        .entries
                                        .sortedByDescending { it.value }
                                        .mapNotNull { searchCategories[it.key]?.name }
                                        .distinct()
                                        .take(6)
                                }
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                common.forEach { name ->
                                    SuggestionChip(
                                        onClick = {
                                            query = name
                                            keyboard?.hide()
                                        },
                                        label = { Text(name) },
                                    )
                                }
                            }
                        }
                    }
                else
                    item {
                        MonthHeader(
                            month,
                            collection,
                            {
                                collection = it
                                selectedDay = 0
                            },
                            collected,
                            dayFilterEnabled,
                            selectedDay,
                            { selectedDay = it },
                        ) {
                            month = it
                            advanced = advanced.copy(from = null, to = null)
                            from = null
                            to = null
                            advancedAllDates = false
                        }
                    }
                if (!search && (advancedAllDates || from != null || to != null))
                    item {
                        Text(
                            if (advancedAllDates) "筛选范围：全部日期"
                            else "筛选范围：${from ?: "不限"} 至 ${to ?: "不限"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                if (
                    !search &&
                        !selectionMode &&
                        month == today.withDayOfMonth(1) &&
                        (due > 0 || nextRenewal != null)
                )
                    item("upcoming") {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (due > 0) UpcomingNote("账单待办", "$due 项账单待处理", 0, openRecurring)
                            if (nextRenewal != null)
                                UpcomingNote(
                                    if (nextRenewal.nextDate < today.toString()) "逾期订阅" else "下次续费",
                                    nextRenewal.nextDate.drop(5) + " · " + nextRenewal.name,
                                    1,
                                    openCalendar,
                                )
                        }
                    }
                if (filtered.isEmpty())
                    item {
                        if (!search)
                            Empty(
                                title =
                                    when (collection) {
                                        "receipt" -> "暂无附票据的账单"
                                        "note" -> "暂无带备注的账单"
                                        else -> "暂无账单"
                                    },
                                tint = tabAccent(0, LocalDarkAppearance.current),
                                symbol =
                                    androidx.compose.material.icons.Icons.AutoMirrored.Outlined
                                        .ReceiptLong,
                            )
                        else
                            Column(
                                Modifier.fillMaxWidth().padding(top = 52.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    androidx.compose.material.icons.Icons.Outlined.SearchOff,
                                    null,
                                    Modifier.size(38.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text("没有匹配的账单", Modifier.padding(top = 12.dp))
                                Text(
                                    "换个关键词，或调整筛选范围",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                    }
                var remaining = visibleCount
                for ((day, dayEntries) in grouped) {
                    if (remaining <= 0) break
                    val list =
                        if (remaining >= dayEntries.size) dayEntries
                        else dayEntries.subList(0, remaining)
                    remaining -= list.size
                    item {
                        Row(
                            Modifier.fillMaxWidth()
                                .padding(start = 4.dp, end = 4.dp, top = 13.dp, bottom = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            val date = dayEntries.first().date()
                            val current = LocalDate.now()
                            val title =
                                when {
                                    byAmount -> day
                                    date == current -> "今天"
                                    date == current.minusDays(1) -> "昨天"
                                    date.year != current.year -> day
                                    else -> "${date.monthValue}月${date.dayOfMonth}日"
                                }
                            Text(
                                title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            )
                            if (!byAmount)
                                Text(
                                    "周" + "一二三四五六日"[date.dayOfWeek.value - 1],
                                    Modifier.padding(start = 8.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            Spacer(Modifier.weight(1f))
                            if (display.daily && !byAmount)
                                Text(
                                    remember(dayEntries, cats, display.hideAmounts) {
                                        summarizeBills(dayEntries, cats, display.hideAmounts)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                        }
                    }
                    itemsIndexed(list, key = { _, e -> e.id }, contentType = { _, _ -> "bill" }) {
                        index,
                        e ->
                        val top = if (index == 0) 21.dp else 0.dp
                        val bottom = if (index == list.lastIndex) 21.dp else 0.dp
                        val corners =
                            if (byAmount) null else RoundedCornerShape(top, top, bottom, bottom)
                        if (byAmount)
                            Text(e.date().toString(), style = MaterialTheme.typography.labelSmall)
                        if (selectionMode)
                            EntryRow(
                                e,
                                cats,
                                onClick = {
                                    selectedIds =
                                        if (e.id in selectedIds) selectedIds - e.id
                                        else selectedIds + e.id
                                },
                                onLongClick = null,
                                groupShape = corners,
                                trailing = {
                                    val checked = e.id in selectedIds
                                    Box(
                                        Modifier.size(20.dp)
                                            .testTag("bill-checkbox-${e.id}")
                                            .semantics {
                                                stateDescription = if (checked) "已选" else "未选"
                                                role = androidx.compose.ui.semantics.Role.Checkbox
                                                toggleableState =
                                                    androidx.compose.ui.state.ToggleableState(
                                                        checked
                                                    )
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        val shape = androidx.compose.foundation.shape.CircleShape
                                        val colors = MaterialTheme.colorScheme
                                        Box(
                                            Modifier.size(16.dp)
                                                .border(
                                                    1.5.dp,
                                                    if (checked) colors.primary
                                                    else colors.outline.copy(alpha = .65f),
                                                    shape,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (checked)
                                                Box(
                                                    Modifier.size(8.dp)
                                                        .background(colors.primary, shape)
                                                )
                                        }
                                    }
                                },
                            )
                        else
                            SwipeEntryRow(
                                e,
                                cats,
                                swipedId == e.id,
                                { swipedId = if (it) e.id else null },
                                { onEdit(e) },
                                {
                                    if (display.skipDeleteConfirmation) {
                                        swipedId = null
                                        onDelete(e)
                                    } else deleting = e
                                },
                                groupShape = corners,
                                longPress =
                                    if (vm != null)
                                        ({
                                            selectionMode = true
                                            selectedIds = setOf(e.id)
                                            swipedId = null
                                            focusManager.clearFocus()
                                            keyboard?.hide()
                                        })
                                    else null,
                            )
                    }
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = selectionMode && vm != null,
            modifier =
                Modifier.align(Alignment.TopCenter)
                    .graphicsLayer {
                        translationY = -16.dp.toPx() * selectionBackProgress
                        alpha = 1f - selectionBackProgress * .4f
                    }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            enter =
                androidx.compose.animation.slideInVertically(
                    animationSpec =
                        androidx.compose.animation.core.tween(
                            if (motionAllowed(LocalEffects.current)) UiMotion.ShortMillis else 0
                        ),
                    initialOffsetY = { -it },
                ) +
                    androidx.compose.animation.fadeIn(
                        androidx.compose.animation.core.tween(
                            if (motionAllowed(LocalEffects.current)) 120 else 0
                        )
                    ),
            exit =
                androidx.compose.animation.slideOutVertically(
                    animationSpec =
                        androidx.compose.animation.core.tween(
                            if (motionAllowed(LocalEffects.current)) UiMotion.ShortMillis else 0
                        ),
                    targetOffsetY = { -it },
                ) +
                    androidx.compose.animation.fadeOut(
                        androidx.compose.animation.core.tween(
                            if (motionAllowed(LocalEffects.current)) 120 else 0
                        )
                    ),
        ) {
            if (vm != null)
                BulkBillActions(
                    vm,
                    filtered.map { it.id }.toSet(),
                    selectedIds,
                    { selectedIds = it },
                    ::leaveSelection,
                )
        }
    }
    if (filter && vm != null)
        AdvancedSearchDialog(
            vm,
            cats,
            advanced.copy(
                keyword = query,
                type = type,
                categoryId = category,
                from = if (advancedAllDates) null else from ?: month,
                to = if (advancedAllDates) null else to ?: month.plusMonths(1).minusDays(1),
            ),
            { filter = false },
            { next ->
                collection = "all"
                query = next.keyword
                type = next.type
                category = next.categoryId
                from = next.from
                to = next.to
                advancedAllDates = next.from == null && next.to == null
                advanced =
                    next.copy(
                        keyword = "",
                        type = "all",
                        categoryId = 0,
                        from = null,
                        to = null,
                    )
            },
        )
    deleting?.let { e ->
        GlassAlertDialog(
            onDismissRequest = {
                deleting = null
                swipedId = null
            },
            title = { Text("删除这笔账单？") },
            text = {
                if (journal.any { it.parent == entrySyncId(e) }) Text("关联退款和报销将一起移入回收站，账户余额会同步更新。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(e)
                        deleting = null
                        swipedId = null
                    }
                ) {
                    Text("删除")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        deleting = null
                        swipedId = null
                    }
                ) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun RowScope.UpcomingNote(title: String, body: String, index: Int, open: () -> Unit) {
    val tint = decorAccent(index)
    Column(
        Modifier.weight(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(tint.copy(.1f))
            .clickable(onClick = open)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = tint,
            )
            Icon(
                androidx.compose.material.icons.Icons.Outlined.NorthEast,
                null,
                Modifier.size(15.dp),
                tint = tint,
            )
        }
        Text(
            body,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleSmall,
        )
    }
}
