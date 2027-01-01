package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal val fieldAliases =
    linkedMapOf(
        "日期" to listOf("交易时间", "交易创建时间", "日期", "日期（文本）", "交易日期"),
        "时间" to listOf("时间"),
        "金额" to listOf("金额", "金额(元)", "金额（元）", "交易金额"),
        "收支" to listOf("收/支", "收支类型", "类型", "收支"),
        "分类" to listOf("交易分类", "交易类型", "分类"),
        "币种" to listOf("币种", "货币"),
        "备注" to listOf("商品说明", "商品", "备注", "摘要"),
        "付款方式" to listOf("支付方式", "收/付款方式", "付款方式"),
        "单号" to listOf("交易订单号", "交易单号", "订单号"),
        "状态" to listOf("交易状态", "当前状态", "状态"),
    )

internal fun mappedPreview(
    rows: List<CsvImport.ParsedRow>,
    map: Map<String, Int>,
    source: String,
    format: String,
    defaultCode: String,
    categoryMap: Map<String, String>,
    accountMap: Map<String, String>,
): ImportPreview {
    val errors = mutableListOf<CsvRowError>()
    val result = rows.mapNotNull { row ->
        fun get(key: String) =
            row.cells.getOrNull(map[key] ?: -1)?.trim()?.removePrefix("'").orEmpty()
        try {
            val special = get("分类") + get("状态") + get("收支") + get("备注")
            require(
                listOf("失败", "关闭", "退款", "转账", "还款", "撤销", "不计收支", "待支付", "处理中", "提现", "充值").none {
                    special.contains(it)
                }
            ) {
                "特殊交易，请单独核对"
            }
            val type =
                when (get("收支").uppercase()) {
                    "收入",
                    "INCOME",
                    "收" -> "INCOME"
                    "支出",
                    "EXPENSE",
                    "支" -> "EXPENSE"
                    else -> error("请核对收支类型")
                }
            val code = get("币种").uppercase().ifBlank { defaultCode }
            require(Currencies.contains(code)) { "币种无效" }
            val amount =
                Money.parse(
                    get("金额")
                        .replace("¥", "")
                        .replace("￥", "")
                        .replace(",", "")
                        .trim()
                        .removePrefix("-")
                        .removePrefix("+"),
                    code,
                ) ?: error("金额无效")
            val date = get("日期").replace('/', '-').replace('T', ' ').split(" ")
            val day =
                LocalDate.parse(
                    date.first(),
                    java.time.format.DateTimeFormatter.ofPattern("uuuu-M-d")
                        .withResolverStyle(java.time.format.ResolverStyle.STRICT),
                )
            val time =
                LocalTime.parse(
                    get("时间").ifBlank { date.lastOrNull { it.contains(':') } ?: "00:00" }
                )
            val external =
                get("单号")
                    .takeIf { it.isNotBlank() && it != "/" }
                    ?.let { stableSyncId("", "import:$source:$it") }
            CsvBill(
                type,
                amount,
                categoryMap[get("分类")] ?: get("分类").ifBlank { "其他" },
                code,
                day.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                get("备注").take(200),
                accountId = accountMap[get("付款方式")]?.ifBlank { null },
                externalId = external,
            )
        } catch (e: Exception) {
            errors +=
                CsvRowError(
                    row.line,
                    if (e is java.time.DateTimeException) "日期或时间无效" else e.message ?: "格式无效",
                )
            null
        }
    }
    return ImportPreview(result, null, format, errors, rows.size)
}

@Composable
internal fun MappingDialog(
    vm: LedgerViewModel,
    table: List<CsvImport.ParsedRow>,
    format: String,
    close: () -> Unit,
    done: (ImportPreview) -> Unit,
) {
    val prefs = LocalContext.current.getSharedPreferences("importMappings", 0)
    val accounts by vm.journal.collectAsState()
    val cats by vm.categories.collectAsState()
    var start by remember {
        mutableIntStateOf(
            table
                .take(100)
                .indexOfFirst { r ->
                    r.cells.count { it.trim() in fieldAliases.values.flatten() } >= 3
                }
                .coerceAtLeast(0)
        )
    }
    val header = table[start].cells.map { it.trim() }
    val key = stableSyncId("", header.joinToString("|"))
    val saved = remember(key) { JSONObject(prefs.getString(key, "{}")!!) }
    var map by
        remember(key) {
            mutableStateOf(
                fieldAliases.mapValues { (k, v) ->
                    saved.optInt(k, header.indexOfFirst { it in v })
                }
            )
        }
    var source by
        remember(key) {
            mutableStateOf(
                saved.optString(
                    "source",
                    when {
                        "当前状态" in header -> "微信"
                        "交易分类" in header -> "支付宝"
                        else -> "自定义"
                    },
                )
            )
        }
    val main = LocalMainCurrency.current
    var code by
        remember(key) {
            mutableStateOf(saved.optString("code", if (source == "自定义") main else "CNY"))
        }
    fun restore(k: String) =
        saved
            .optJSONObject(k)
            ?.let { j -> j.keys().asSequence().associateWith { j.getString(it) } }
            .orEmpty()
    var categories by remember(key) { mutableStateOf(restore("categories")) }
    var payment by remember(key) { mutableStateOf(restore("payment")) }
    var extra by remember { mutableStateOf(false) }
    val indices =
        linkedMapOf("-1" to "忽略") +
            header.mapIndexed { i, s -> i.toString() to "${i+1} · $s" }.toMap()
    GlassAlertDialog(
        onDismissRequest = close,
        title = { Text("匹配账单字段") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Choice(
                    "表头 · 第 ${table[start].line} 行",
                    table
                        .take(100)
                        .mapIndexed { i, r ->
                            i.toString() to "${r.line} · ${r.cells.joinToString().take(24)}"
                        }
                        .toMap(),
                ) {
                    start = it.toInt()
                }
                Choice(source, listOf("微信", "支付宝", "自定义").associateWith { it }) { source = it }
                CurrencyButton(code) { code = it }
                fieldAliases.keys.forEach { k ->
                    Choice(k + " · " + (header.getOrNull(map[k] ?: -1) ?: "忽略"), indices) {
                        map = map + (k to it.toInt())
                    }
                }
                ConfigSwitch("分类与账户对应", extra) { extra = it }
                if (extra)
                    for (k in listOf("分类", "付款方式")) {
                        val values =
                            remember(start, map, k) {
                                table
                                    .asSequence()
                                    .drop(start + 1)
                                    .mapNotNull { it.cells.getOrNull(map[k] ?: -1)?.trim() }
                                    .filter { it.isNotBlank() }
                                    .distinct()
                                    .take(100)
                                    .toList()
                            }
                        values.forEach { v ->
                            if (k == "分类")
                                Choice(
                                    v + " → " + (categories[v] ?: v),
                                    cats.associate { it.name to it.name } + mapOf(v to "保留原分类"),
                                ) {
                                    categories = categories + (v to it)
                                }
                            else
                                Choice(
                                    v +
                                        " → " +
                                        (accounts.find { it.uid == payment[v] }?.name ?: "不关联"),
                                    mapOf("" to "不关联") +
                                        accounts
                                            .accounts()
                                            .filterNot { it.closed }
                                            .associate { it.uid to it.name },
                                ) {
                                    payment = payment + (v to it)
                                }
                        }
                    }
            }
        },
        confirmButton = {
            TextButton(
                enabled = listOf("日期", "收支", "金额").all { map.getValue(it) >= 0 },
                onClick = {
                    val config =
                        JSONObject(map)
                            .put("source", source)
                            .put("code", code)
                            .put("categories", JSONObject(categories))
                            .put("payment", JSONObject(payment))
                    prefs.edit().putString(key, config.toString()).apply()
                    vm.action {
                        done(
                            withContext(Dispatchers.Default) {
                                mappedPreview(
                                    table.drop(start + 1),
                                    map,
                                    source,
                                    format,
                                    code,
                                    categories,
                                    payment,
                                )
                            }
                        )
                    }
                },
            ) {
                Text("保存并预览")
            }
        },
        dismissButton = { TextButton(onClick = close) { Text("取消") } },
    )
}
