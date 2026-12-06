package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import java.time.*
import java.time.format.DateTimeFormatter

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
    save: (Entry) -> Unit,
) {
    val feedback = rememberAppFeedback("input")
    val density = androidx.compose.ui.platform.LocalDensity.current
    val maximumHeight =
        androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp * .94f
    val categoryColumns = 4
    val categorySpacing = 2.dp
    val labelHeight = with(density) { MaterialTheme.typography.bodyMedium.lineHeight.toDp() }
    val categoryHeight = 56.dp + 2.dp + labelHeight * 2
    val buttonHeight =
        maxOf(
            48.dp,
            with(density) { MaterialTheme.typography.labelLarge.lineHeight.toDp() } + 16.dp,
        )
    val navigationInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val categoryViewport =
        minOf(
            categoryHeight * 3 + categorySpacing * 2 + 16.dp,
            (maximumHeight - buttonHeight * 2 - navigationInset - 8.dp).coerceAtLeast(96.dp),
        )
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
    var dateText by rememberSaveable { mutableStateOf((original?.date() ?: initial).toString()) }
    var timeText by rememberSaveable {
        mutableStateOf(
            (original?.let {
                    Instant.ofEpochMilli(it.occurredAt).atZone(ZoneId.systemDefault()).toLocalTime()
                } ?: LocalTime.now())
                .format(DateTimeFormatter.ofPattern("HH:mm"))
        )
    }
    var manualDateTime by rememberSaveable {
        mutableStateOf(original != null || initial != LocalDate.now())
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
    var picking by rememberSaveable { mutableStateOf(original == null) }
    var dateOpen by remember { mutableStateOf(false) }
    var timeOpen by remember { mutableStateOf(false) }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val selected =
        remember(cats, category, type) { cats.find { it.id == category && it.type == type } }
    LaunchedEffect(cats, category) {
        if (category != 0L && selected == null) {
            category = 0L
            picking = true
        }
    }
    fun key(value: String) {
        feedback()
        if (value == "⌫") {
            amount = amount.dropLast(1)
            replaceAmountOnInput = false
            return
        }
        val base = if (replaceAmountOnInput) "" else amount
        val next = if (value == "." && base.isEmpty()) "0." else base + value
        if (
            next.length <= 22 &&
                next.matches(
                    Regex(
                        if (Currencies.get(currency).digits == 0) "[0-9]+"
                        else "[0-9]+(\\.[0-9]{0,${Currencies.get(currency).digits}})?"
                    )
                )
        ) {
            amount = next
            replaceAmountOnInput = false
        }
    }
    Column(
        Modifier.fillMaxWidth()
            .heightIn(max = maximumHeight)
            .testTag("entry-panel")
            .padding(horizontal = 16.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ConnectedButtonGroup(
                options = listOf("EXPENSE" to "支出", "INCOME" to "收入"),
                selected = type,
                modifier = Modifier.weight(1f),
                role = ConnectedRole.Primary,
                onSelected = { value ->
                    feedback()
                    focus.clearFocus()
                    keyboard?.hide()
                    if (type != value) {
                        type = value
                        category = 0
                    }
                    picking = true
                },
            )
        }
        if (picking) {
            EntryCategoryTransition(type, Modifier.fillMaxWidth().height(categoryViewport)) {
                paneType ->
                val visibleCategories =
                    remember(cats, paneType) { cats.filter { it.type == paneType } }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(categoryColumns),
                    modifier = Modifier.height(categoryViewport).testTag("entry-category-grid"),
                    state = rememberLazyGridState(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(categorySpacing),
                ) {
                    items(visibleCategories, key = { it.id }) { c ->
                        Column(
                            Modifier.fillMaxWidth()
                                .height(categoryHeight)
                                .testTag("entry-category-${c.id}")
                                .semantics(mergeDescendants = true) {
                                    this.selected = category == c.id
                                    role = Role.Button
                                }
                                .clickable {
                                    if (paneType == type) {
                                        feedback()
                                        category = c.id
                                        picking = false
                                    }
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val categoryColors =
                                categoryTones(
                                    c.colorKey,
                                    MaterialTheme.colorScheme,
                                    LocalDarkAppearance.current,
                                )
                            Surface(
                                shape =
                                    if (category == c.id) RoundedCornerShape(20.dp)
                                    else CircleShape,
                                color =
                                    if (category == c.id) categoryColors.accent
                                    else categoryColors.container,
                                contentColor =
                                    if (category == c.id) categoryColors.onAccent
                                    else categoryColors.onContainer,
                            ) {
                                Icon(icon(c.iconKey), null, Modifier.padding(16.dp).size(24.dp))
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                c.name,
                                style = MaterialTheme.typography.bodyMedium,
                                minLines = 2,
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            TextButton(
                onClick = onManage,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Icon(Icons.Rounded.Settings, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("分类管理")
            }
        } else {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    CurrencyButton(currency) {
                        if (amount.isNotEmpty() && Money.parse(amount, it) == null) amount = ""
                        currency = it
                    }
                    Text(
                        amount.ifEmpty { Money.text(0, currency) },
                        Modifier.weight(1f)
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 8.dp)
                            .testTag("entry-amount")
                            .semantics {
                                contentDescription = "金额，${amount.ifEmpty { "0" }}"
                                liveRegion = LiveRegionMode.Polite
                            },
                        style = MaterialTheme.typography.headlineLarge,
                        maxLines = 1,
                    )
                }
                CompactNoteField(
                    note,
                    { note = it },
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("entry-note"),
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
                )
                Surface(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) {
                            EntryTagSelector(category, tags, { tags = it }, onManageTags)
                        }
                        ReceiptSelector(receipt) {
                            receipt = it
                            updateDraftReceipt?.invoke(it)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(3f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                                listOf("7", "8", "9"),
                                listOf("4", "5", "6"),
                                listOf("1", "2", "3"),
                                listOf(".", "0", "⌫"),
                            )
                            .forEach { line ->
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    line.forEach { value ->
                                        Box(
                                            Modifier.weight(1f)
                                                .heightIn(min = 48.dp)
                                                .then(
                                                    if (value == "⌫")
                                                        Modifier.semantics {
                                                            contentDescription = "删除一位"
                                                            role = Role.Button
                                                            customActions =
                                                                listOf(
                                                                    CustomAccessibilityAction(
                                                                        "清空金额"
                                                                    ) {
                                                                        feedback()
                                                                        amount = ""
                                                                        true
                                                                    }
                                                                )
                                                        }
                                                    else Modifier.semantics { role = Role.Button }
                                                )
                                                .combinedClickable(
                                                    enabled =
                                                        value != "." ||
                                                            Currencies.get(currency).digits > 0,
                                                    onClick = {
                                                        focus.clearFocus()
                                                        keyboard?.hide()
                                                        key(value)
                                                    },
                                                    onLongClick =
                                                        if (value == "⌫")
                                                            ({
                                                                feedback()
                                                                amount = ""
                                                            })
                                                        else null,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (value == "⌫")
                                                Icon(Icons.AutoMirrored.Rounded.Backspace, null)
                                            else
                                                Text(
                                                    value,
                                                    style = MaterialTheme.typography.titleLarge,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                        }
                                    }
                                }
                            }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                focus.clearFocus()
                                keyboard?.hide()
                                dateOpen = true
                            },
                            Modifier.fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("entry-date")
                                .semantics { contentDescription = "日期，$dateText" },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(2.dp),
                        ) {
                            Text(
                                LocalDate.parse(dateText)
                                    .format(DateTimeFormatter.ofPattern("yyyy\nMM/dd")),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                focus.clearFocus()
                                keyboard?.hide()
                                timeOpen = true
                            },
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics {
                                contentDescription = "时间，$timeText"
                            },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(2.dp),
                        ) {
                            Text(timeText, style = MaterialTheme.typography.labelMedium)
                        }
                        FilledTonalButton(
                            enabled =
                                !busy && Money.parse(amount, currency) != null && selected != null,
                            onClick = {
                                save(
                                    Entry(
                                        original?.id ?: 0L,
                                        type,
                                        Money.parse(amount, currency)!!,
                                        category,
                                        resolveEntryTime(
                                            original?.occurredAt,
                                            LocalDate.parse(dateText),
                                            LocalTime.parse(timeText),
                                            manualDateTime,
                                            dateTimeChanged,
                                        ),
                                        note,
                                        original?.createdAt ?: System.currentTimeMillis(),
                                        System.currentTimeMillis(),
                                        currencyCode = currency,
                                        tags = tags,
                                        receipt = receipt,
                                        syncId =
                                            original?.syncId
                                                ?: java.util.UUID.randomUUID().toString(),
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 104.dp),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(4.dp),
                        ) {
                            Text("完成")
                        }
                    }
                }
            }
        }
    }
    if (dateOpen)
        AppDateDialog(LocalDate.parse(dateText), { dateOpen = false }) {
            dateText = it.toString()
            manualDateTime = true
            dateTimeChanged = true
        }
    if (timeOpen)
        AppTimeDialog(LocalTime.parse(timeText), { timeOpen = false }) {
            timeText = it.toString()
            manualDateTime = true
            dateTimeChanged = true
        }
}
