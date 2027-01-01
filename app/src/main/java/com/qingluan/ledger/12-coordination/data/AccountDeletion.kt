package com.qingluan.ledger

import androidx.room.withTransaction
import org.json.JSONObject

// Keep every other account’s original cash flow, including its side of FX transfers.
suspend fun Repository.deleteAccount(account: Movement) = db.withTransaction {
    val records = dao.journal()
    require(account.kind == "account" && records.any { it == account }) { "账户已变化，请重新打开" }
    val id = account.uid
    val before = balances(records, postings(dao.lightRows(), records)) - id
    dao.detachBills(id)
    dao.detachRecurring(id)
    dao.detachPlans(id)
    for (row in dao.allTrash()) {
        val json = JSONObject(row.entryJson)
        if (json.optString("accountId") == id) {
            json.remove("accountId")
            dao.updateTrash(row.copy(entryJson = json.toString()))
        }
    }
    for (m in records) {
        if (m.source != id && m.target != id) continue
        when (m.kind) {
            "adjust" -> dao.removeMovement(m.uid)
            "transfer" -> {
                val incoming = m.source == id
                val other = if (incoming) m.target else m.source
                val code = records.first { it.uid == other && it.kind == "account" }.currency
                dao.putMovement(
                    m.copy(
                        kind = "adjust",
                        source = other,
                        target = "",
                        currency = code,
                        amount = if (incoming) m.received else -m.amount,
                        received = 0,
                        name = ("转账 · 已删除账户 " + m.name).take(200),
                    )
                )
            }
            else -> dao.putMovement(m.copy(source = ""))
        }
    }
    dao.removeMovement(id)
    val remaining = dao.journal()
    check(balances(remaining, postings(dao.lightRows(), remaining)) == before) {
        "其他账户余额发生变化，已取消删除"
    }
}
