package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withLock

private data class BillKey(
    val date: java.time.LocalDate,
    val code: String,
    val type: String,
    val amount: Long?,
)

@Composable
internal fun AiReview(
    vm: LedgerViewModel,
    cats: List<Category>,
    drafts: List<AiDraft>,
    change: (List<AiDraft>) -> Unit,
    done: () -> Unit,
) {
    val history by vm.rawRows.collectAsState()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val entries = remember(drafts) { drafts.mapNotNull { it.entry() } }
    val existing by
        produceState(emptySet<BillKey>(), history) {
            value =
                withContext(Dispatchers.Default) {
                    history.mapTo(hashSetOf()) {
                        BillKey(it.date(), it.currencyCode, it.type, it.amount)
                    }
                }
        }
    val duplicates =
        remember(drafts, existing) {
            val keys = hashSetOf<BillKey>()
            drafts.indices.filterTo(hashSetOf()) { i ->
                val r = drafts[i]
                val key = BillKey(r.date, r.currency, r.type, Money.parse(r.amount, r.currency))
                key in existing || !keys.add(key)
            }
        }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text("核对账单 · ${drafts.size} 笔", style = MaterialTheme.typography.titleLarge)
        LazyColumn(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
        ) {
            items(drafts.size) { i ->
                val r = drafts[i]
                fun update(next: AiDraft) {
                    if (!busy) change(drafts.toMutableList().apply { set(i, next) })
                }
                val options =
                    cats.filter { it.type == r.type }.associate { it.id.toString() to it.name }
                Card(shape = RoundedCornerShape(22.dp)) {
                    Column(
                        Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("第 ${i+1} 笔", Modifier.weight(1f))
                            TextButton(
                                { change(drafts.filterIndexed { idx, _ -> idx != i }) },
                                enabled = !busy,
                            ) {
                                Text("移除")
                            }
                        }
                        if (i in duplicates)
                            Text("同一天已有同类型、同金额的记录，请核对。", color = MaterialTheme.colorScheme.error)
                        ConnectedButtonGroup(
                            listOf("EXPENSE" to "支出", "INCOME" to "收入"),
                            r.type,
                            { if (it != r.type) update(r.copy(type = it, categoryId = 0)) },
                            Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            r.amount,
                            { update(r.copy(amount = it.take(30))) },
                            Modifier.fillMaxWidth(),
                            singleLine = true,
                            isError = Money.parse(r.amount, r.currency) == null,
                            label = { Text("金额") },
                        )
                        CurrencyField(r.currency) { update(r.copy(currency = it, account = null)) }
                        PickerField(
                            "分类",
                            r.categoryId.toString(),
                            options,
                            display = options[r.categoryId.toString()] ?: "请选择分类",
                        ) {
                            update(r.copy(categoryId = it.toLong()))
                        }
                        DateField("日期", r.date) { update(r.copy(date = it)) }
                        AccountSelector(vm, r.currency, r.account, "账户") {
                            update(r.copy(account = it))
                        }
                        OutlinedTextField(
                            r.note,
                            { update(r.copy(note = it.take(80))) },
                            Modifier.fillMaxWidth(),
                            label = { Text("备注") },
                        )
                    }
                }
            }
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        Button(
            {
                if (!busy) {
                    busy = true
                    scope.launch {
                        try {
                            ledgerMutex.withLock {
                                vm.bills.saveBatch(entries)
                            }
                            done()
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            error = "保存失败，本批未入账，请检查账户、分类和金额。"
                        } finally {
                            busy = false
                        }
                    }
                }
            },
            Modifier.fillMaxWidth(),
            enabled = !busy && entries.size == drafts.size,
        ) {
            Text(
                if (busy) "保存中…"
                else if (entries.size != drafts.size) "请补全金额和分类" else "确认保存 ${entries.size} 笔"
            )
        }
    }
}
