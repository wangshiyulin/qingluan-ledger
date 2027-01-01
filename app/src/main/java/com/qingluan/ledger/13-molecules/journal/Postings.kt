package com.qingluan.ledger

import androidx.room.*
import org.json.*

fun netEntries(entries: List<Entry>, journal: List<Movement>): List<Entry> {
    val credits = journal.filter { it.kind == "refund" || it.kind == "paid" }.groupBy { it.parent }
    if (credits.isEmpty()) return entries
    return entries.map { e ->
        val id = entrySyncId(e)
        credits[id]?.let { e.copy(amount = Math.subtractExact(e.amount, it.settled(id))) } ?: e
    }
}

data class Posting(
    val account: String,
    val delta: Long,
    val time: Long,
    val title: String,
    val automatic: Boolean = false,
    val identity: String = "",
)

fun postings(entries: List<Entry>, records: List<Movement>): List<Posting> = buildList {
    val bills = entries.mapTo(hashSetOf(), ::entrySyncId)
    val index = records.associateBy { it.uid }
    for (e in entries) e.accountId?.let {
        add(
            Posting(
                it,
                if (e.type == "EXPENSE") -e.amount else e.amount,
                e.occurredAt,
                e.note.ifBlank { if (e.type == "EXPENSE") "支出" else "收入" },
                automatic = true,
                identity = "bill:" + entrySyncId(e),
            )
        )
    }
    for (m in records) {
        if (m.kind in linkedKinds && m.parent !in bills) continue
        if (m.kind in listOf("account", "claim")) continue
        val sign =
            when (m.kind) {
                "transfer",
                "lend" -> -1
                "repay" -> if (index[m.parent]?.kind == "borrow") -1 else 1
                else -> 1
            }
        val title =
            if (m.kind == "transfer")
                "${index[m.source]?.name} → ${index[m.target]?.name}  ${m.name}"
            else movementNames[m.kind].orEmpty() + " " + m.name
        if (m.source != "")
            add(Posting(m.source, sign * m.amount, m.time, title, identity = "out:" + m.uid))
        if (m.kind == "transfer")
            add(Posting(m.target, m.received, m.time, title, identity = "in:" + m.uid))
    }
}

fun balances(records: List<Movement>, flows: List<Posting>): Map<String, Long> {
    val result =
        records.accounts().associateTo(mutableMapOf()) { it.uid to it.amount.toBigInteger() }
    val manual =
        records.filter { it.kind == "account" && !it.trackBalance }.mapTo(hashSetOf()) { it.uid }
    for (flow in flows) {
        if (flow.automatic && flow.account in manual) continue
        val current = result[flow.account] ?: continue
        result[flow.account] = current + flow.delta.toBigInteger()
    }
    return result.mapValues { it.value.longValueExact() }
}
