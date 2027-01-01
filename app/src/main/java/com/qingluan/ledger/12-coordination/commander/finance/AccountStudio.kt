package com.qingluan.ledger

import android.graphics.ImageDecoder
import android.util.Base64
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.*

private val types =
    listOf(
        "储蓄卡",
        "信用卡",
        "花呗白条",
        "借记卡",
        "虚拟卡",
        "Apple Store",
        "现金",
        "微信零钱",
        "支付宝",
        "银行卡",
        "储蓄账户",
        "证券账户",
        "基金账户",
        "数字资产",
        "其他",
    )
private val tokens = Currencies.digitalCodes

@Composable
private fun StudioGroup(title: String, body: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(22.dp))
            .padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        body()
    }
}

@Composable
private fun RowScope.BrandSelector(draft: Movement, select: (String) -> Unit) {
    var show by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.weight(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable { show = true }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AccountMark(draft, MaterialTheme.colorScheme.onSurface)
        Column(Modifier.weight(1f)) {
            Text("图标", style = MaterialTheme.typography.titleSmall)
            Text(
                draft.badge.takeIf { it in banks }
                    ?: if (draft.badge.startsWith("img:")) "自选图片" else "选择机构",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
            )
        }
        Icon(Icons.Outlined.ChevronRight, null)
    }
    if (!show) return
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { show = false },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            Modifier.fillMaxWidth()
                .fillMaxHeight(.88f)
                .padding(horizontal = 12.dp)
                .pageArrival(Unit),
            shape = RoundedCornerShape(26.dp),
        ) {
            var query by rememberSaveable { mutableStateOf("") }
            var group by rememberSaveable { mutableStateOf("常用") }
            val common = remember {
                listOf(
                    "支付宝",
                    "微信支付",
                    "招商银行",
                    "工商银行",
                    "建设银行",
                    "中国银行",
                    "农业银行",
                    "交通银行",
                    "中信证券",
                    "华泰证券",
                    "东方财富",
                    "富途牛牛",
                    "欧易 OKX",
                    "币安 Binance",
                    "盈透证券 IBKR",
                    "嘉信理财 Schwab",
                    "PayPal",
                    "Visa",
                    "Mastercard",
                    "Wise",
                )
            }
            val names =
                remember(query, group) {
                    if (query.isNotBlank()) banks.keys.filter { it.contains(query.trim(), true) }
                    else brandGroups[group]?.keys?.toList() ?: common
                }
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("图标", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    if (draft.badge.isNotEmpty())
                        TextButton({
                            select("")
                            show = false
                        }) {
                            Text("清除")
                        }
                    IconButton({ show = false }) { Icon(Icons.Outlined.Close, "关闭") }
                }
                OutlinedTextField(
                    query,
                    { query = it.take(40) },
                    Modifier.fillMaxWidth(),
                    placeholder = { Text("搜索全部机构") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    trailingIcon = {
                        if (query.isNotEmpty())
                            IconButton({ query = "" }) { Icon(Icons.Outlined.Clear, "清空搜索") }
                    },
                )
                if (query.isBlank())
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        (listOf("常用") + brandGroups.keys).forEach { label ->
                            FilterChip(group == label, { group = label }, { Text(label) })
                        }
                    }
                if (names.isEmpty()) Empty("未找到机构，可从相册选图")
                key(group, query) {
                    LazyVerticalGrid(
                        GridCells.Adaptive(72.dp),
                        Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(vertical = 10.dp),
                    ) {
                        items(names, key = { it }) { name ->
                            val chosen = name == draft.badge
                            Column(
                                Modifier.clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (chosen) MaterialTheme.colorScheme.secondaryContainer
                                        else Color.Transparent
                                    )
                                    .clickable {
                                        select(name)
                                        show = false
                                    }
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AccountMark(
                                    draft.copy(badge = name),
                                    MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    name,
                                    style = MaterialTheme.typography.labelSmall,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    maxLines = 2,
                                    minLines = 2,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AccountStudio(
    vm: LedgerViewModel,
    m: Movement,
    previous: Movement?,
    flows: List<Posting>,
    dismiss: () -> Unit,
) {
    val existing = rememberSaveable { mutableStateOf(previous != null) }.value
    val colors = MaterialTheme.colorScheme
    var draft by
        rememberSaveable(
            stateSaver =
                androidx.compose.runtime.saveable.Saver<Movement, String>(
                    save = { it.json().toString() },
                    restore = { Movement.read(org.json.JSONObject(it)) },
                )
        ) {
            mutableStateOf(m)
        }
    fun change(next: Movement) {
        draft = next
    }
    var amount by rememberSaveable {
        mutableStateOf(if (m.amount == 0L) "" else Money.text(m.amount, m.currency))
    }
    var order by rememberSaveable { mutableStateOf(m.position.toString()) }

    var error by rememberSaveable { mutableStateOf("") }
    var menu by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pick =
        rememberImagePicker(
            { uri ->
                importing = true
                scope.launch {
                    try {
                        val data =
                            withContext(Dispatchers.IO) {
                                val bmp =
                                    ImageDecoder.decodeBitmap(
                                        ImageDecoder.createSource(context.contentResolver, uri)
                                    ) { decoder, info, _ ->
                                        val ratio = 96f / maxOf(info.size.width, info.size.height)
                                        decoder.setTargetSize(
                                            maxOf(1, (info.size.width * ratio).toInt()),
                                            maxOf(1, (info.size.height * ratio).toInt()),
                                        )
                                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                                    }
                                val bytes = ByteArrayOutputStream()
                                require(
                                    bmp.compress(
                                        android.graphics.Bitmap.CompressFormat.JPEG,
                                        88,
                                        bytes,
                                    )
                                )
                                "img:" + Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
                            }
                        require(data.length <= 24000)
                        change(draft.copy(badge = data))
                        error = ""
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        error = "无法读取图标，请换一张图片"
                    } finally {
                        importing = false
                    }
                }
            },
            { error = "无法打开相册" },
        )
    val code = draft.currency
    val value =
        when {
            amount.isBlank() || amount.matches(Regex("-?0([.]0*)?")) -> 0L
            amount.startsWith("-") -> Money.parse(amount.drop(1), code)?.let { -it }
            else -> Money.parse(amount, code)
        }
    val delta =
        remember(m.uid, flows, draft.trackBalance) {
            flows
                .asSequence()
                .filter { it.account == m.uid && (draft.trackBalance || !it.automatic) }
                .sumOf { it.delta.toBigInteger() }
        }
    val preview = runCatching {
        (delta + (value ?: 0L).toBigInteger()).longValueExact()
    }
        .getOrNull()
    fun save() {
        error =
            when {
                draft.name.isBlank() -> "请填写账户名称"
                draft.lastFour.isNotEmpty() && draft.lastFour.length != 4 -> "卡号末尾需填写四位数字"
                value == null || preview == null -> "请检查余额与币种精度"
                order.toIntOrNull() == null -> "请填写有效排序序号"
                else -> ""
            }
        if (error.isNotEmpty() || saving || importing) return
        val next =
            draft.copy(
                name = draft.name.trim(),
                amount = requireNotNull(value),
                position = order.toInt(),
            )
        saving = true
        vm.action("账户设置") {
            try {
                vm.bills.changeMovement(next, if (existing) m else null)
                dismiss()
            } finally {
                saving = false
            }
        }
    }
    androidx.activity.compose.BackHandler { if (!saving) dismiss() }
    Column(Modifier.fillMaxSize().imePadding().pageArrival(Unit)) {
        FeatureHeader(if (existing) "账户设置" else "添加账户", { if (!saving) dismiss() }, 16.dp) {
            TextButton(
                onClick = { save() },
                enabled = !saving && !importing,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = decorAccent(1),
                        contentColor = colors.surface,
                    ),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 18.dp),
            ) {
                Text("保存")
            }
        }
        if (error.isNotEmpty())
            Text(error, Modifier.padding(horizontal = 20.dp), color = colors.error)
        Column(
            Modifier.weight(1f)
                .padding(bottom = (LocalDockInset.current - 10.dp).coerceAtLeast(0.dp))
                .verticalScroll(rememberPageScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            StudioGroup("基本信息") {
                OutlinedTextField(
                    draft.name,
                    { change(draft.copy(name = it.take(80))) },
                    Modifier.fillMaxWidth().testTag("account-name"),
                    singleLine = true,
                    label = { Text("账户名称") },
                    shape = RoundedCornerShape(16.dp),
                )
                OutlinedTextField(
                    draft.lastFour,
                    { change(draft.copy(lastFour = it.filter { c -> c in '0'..'9' }.take(4))) },
                    Modifier.fillMaxWidth().testTag("account-tail"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    label = { Text("卡号后四位（可选）") },
                    shape = RoundedCornerShape(16.dp),
                )
                fun choose(type: String) {
                    val symbol =
                        when (type) {
                            "信用卡",
                            "花呗白条",
                            "虚拟卡" -> "credit_card"
                            "储蓄卡",
                            "银行卡",
                            "借记卡" -> "bank"
                            "现金" -> "money"
                            "储蓄账户" -> "savings"
                            else -> "wallet"
                        }
                    change(
                        draft.copy(
                            accountType = type,
                            name =
                                if (draft.name.isBlank() || draft.name == draft.accountType) type
                                else draft.name,
                            iconKey = symbol,
                        )
                    )
                }
                Choice(
                    draft.accountType.ifEmpty { "选择类型" },
                    types.associateWith { it },
                    field = "账户类型",
                    choose = { choose(it) },
                )
            }
            StudioGroup("币种") {
                if (existing)
                    Text(
                        currencyLabel(code) + " · 已有账户的币种不可更改",
                        style = MaterialTheme.typography.bodySmall,
                    )
                else {
                    val regular = remember {
                        Currencies.all.map { it.code }.filterNot { it in tokens }
                    }
                    for ((title, choices) in listOf("常规币种" to regular, "虚拟币" to tokens)) {
                        Box {
                            FormValue(title, if (code in choices) currencyLabel(code) else "选择") {
                                menu = title
                            }
                            if (menu == title)
                                CurrencyPicker(code, { menu = null }, codes = choices) {
                                    change(draft.copy(currency = it))
                                }
                        }
                    }
                    if (code in tokens)
                        Text(
                            "仅记录数量，最多 " + Currencies.get(code).digits + " 位小数，不折算市值",
                            style = MaterialTheme.typography.bodySmall,
                        )
                }
            }
            StudioGroup("余额") {
                ConfigSwitch("跟踪余额", draft.trackBalance) { change(draft.copy(trackBalance = it)) }
                Text(
                    "关闭后，收支只记流水。转账、借贷和校准仍影响余额。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                OutlinedTextField(
                    amount,
                    { amount = it.take(25) },
                    Modifier.fillMaxWidth().testTag("account-amount"),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = { Text("初始余额 · " + code) },
                    placeholder = { Text("欠款填负数") },
                    shape = RoundedCornerShape(16.dp),
                )
            }
            StudioGroup("账户图标") {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BrandSelector(draft) { bank ->
                        val name =
                            if (
                                bank.isNotBlank() &&
                                    (draft.name.isBlank() ||
                                        draft.name == draft.accountType ||
                                        draft.name in banks)
                            )
                                bank
                            else draft.name
                        change(draft.copy(badge = bank, name = name))
                    }
                    IconButton(onClick = pick, enabled = !importing) {
                        Icon(Icons.Outlined.PhotoLibrary, "相册选图")
                    }
                }
            }
            AccountPreview(draft, preview)
            StudioGroup("卡面") {
                cardFinishes.entries.chunked(4).forEach { row ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEach { (id, finish) ->
                            val shape = RoundedCornerShape(10.dp)
                            val selected = draft.colorKey == id
                            Box(
                                Modifier.weight(1f)
                                    .aspectRatio(1.48f)
                                    .clip(shape)
                                    .background(finish.brush(draft.pearl))
                                    .elasticClickable { change(draft.copy(colorKey = id)) }
                                    .semantics {
                                        contentDescription = finish.name
                                        this.selected = selected
                                    }
                            ) {
                                finish.Mark(
                                    Modifier.align(Alignment.BottomEnd)
                                        .padding(5.dp)
                                        .fillMaxWidth(.52f)
                                        .fillMaxHeight(.5f)
                                )
                                if (selected)
                                    Icon(
                                        Icons.Outlined.Check,
                                        null,
                                        Modifier.padding(4.dp).size(17.dp),
                                        tint = finish.ink,
                                    )
                            }
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                ConfigSwitch("珠光贴膜", draft.pearl) { change(draft.copy(pearl = it)) }
            }
            StudioGroup("管理") {
                OutlinedTextField(
                    order,
                    { order = it.take(9) },
                    Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text("排序序号") },
                )
                ConfigSwitch("停用", draft.closed) { change(draft.copy(closed = it)) }
            }
        }
    }
}

@Composable
private fun AccountPreview(a: Movement, amount: Long?) {
    WalletCard(
        a,
        amount,
        expanded = true,
        front = true,
        modifier = Modifier.testTag("account-preview"),
        stacked = false,
        depth = 0,
        active = false,
        flip = null,
        open = null,
    )
}
