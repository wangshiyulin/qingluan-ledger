package com.qingluan.ledger

import androidx.room.withTransaction
import org.json.JSONObject

suspend fun Repository.activeJournal(): List<Movement> {
    val records = dao.journal()
    if (records.none { it.kind in linkedKinds }) return records
    val ids = dao.lightRows().mapTo(hashSetOf(), ::entrySyncId)
    dao.allTrash().mapTo(ids) { entrySyncId(ArchiveJson.entry(JSONObject(it.entryJson))) }
    return records.filter { it.kind !in linkedKinds || it.parent in ids }
}

suspend fun Repository.changeMovement(
    next: Movement,
    previous: Movement? = null,
    delete: Boolean = false,
    fee: Long = 0,
) = db.withTransaction {
    val records = dao.journal()
    require(records.find { it.uid == next.uid } == previous) { "记录已变化，请重新打开" }
    require(!delete || next.kind != "account")
    val entries = dao.lightRows()
    val active = entries.mapTo(hashSetOf(), ::entrySyncId)
    if (next.kind == "paid" && previous == null)
        require(records.any { it.kind == "claim" && it.parent == next.parent && !it.closed }) {
            "报销申请已关闭"
        }
    if (next.kind == "transfer" && (fee == 0L || delete))
        require(records.none { it.parent == stableSyncId("", "fee:" + next.uid) }) {
            "请先处理手续费关联的退款或报销"
        }
    val updated =
        records.filter { it.uid != next.uid && (it.kind !in linkedKinds || it.parent in active) } +
            if (delete) emptyList() else listOf(next)
    checkJournal(updated, entries)
    balances(updated, postings(entries, updated))
    if (delete) dao.removeMovement(next.uid) else dao.putMovement(next)
    if (next.kind == "transfer") {
        val feeId = stableSyncId("", "fee:" + next.uid)
        val existing = entries.find { it.syncId == feeId }
        if (delete || fee == 0L) {
            existing?.let { dao.delete(it.id) }
        } else {
            val cat =
                dao.allCategories()
                    .filter { it.type == "EXPENSE" && !it.excludeStats }
                    .let { list ->
                        list.find { it.name == "手续费" }
                            ?: list.find { it.name == "其他" }
                            ?: list.firstOrNull()
                            ?: error("请先添加计入统计的支出分类")
                    }
            save(
                Entry(
                    id = existing?.id ?: 0,
                    amount = fee,
                    categoryId = cat.id,
                    note = "转账手续费",
                    occurredAt = next.time,
                    currencyCode = next.currency,
                    accountId = next.source,
                    syncId = feeId,
                )
            )
        }
    }
}

/** Reclaim linked rows only after the original bill has left both active and trash tables. */
suspend fun Repository.purgeUnlinked() = db.withTransaction {
    val all = dao.journal()
    if (all.any { it.kind in linkedKinds }) {
        val keep = activeJournal().mapTo(hashSetOf()) { it.uid }
        all.filter { it.uid !in keep }.forEach { dao.removeMovement(it.uid) }
    }
}

internal suspend fun Repository.deleteSettledLoan(loan: Movement, payments: List<Movement>) =
    db.withTransaction {
        val current = dao.journal()
        require(
            loan.kind in setOf("borrow", "lend") &&
                loan in current &&
                current.filter { it.kind == "repay" && it.parent == loan.uid }.toSet() ==
                    payments.toSet() &&
                payments.sumOf { it.amount } == loan.amount
        ) {
            "借贷记录已变化，请重新查看"
        }
        val removed = payments.mapTo(hashSetOf()) { it.uid } + loan.uid
        val remaining = current.filterNot { it.uid in removed }
        val entries = dao.lightRows()
        balances(remaining, postings(entries, remaining))
        removed.forEach { dao.removeMovement(it) }
    }
