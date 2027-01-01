package com.qingluan.ledger

import androidx.room.*
import java.time.*
import org.json.*

suspend fun Repository.saveRecurring(rule: RecurringBill) = db.withTransaction {
    validateRecurring(rule, dao.allCategories())
    require(rule.id == 0L || dao.recurring(rule.id) != null) { "周期账单已不存在" }
    if (rule.id == 0L) {
        require(dao.allRecurring().size < 1000) { "周期账单数量已达上限" }
        dao.addRecurring(rule)
    } else {
        val previous = dao.recurring(rule.id) ?: error("周期账单已不存在")
        dao.updateRecurring(rule.copy(syncId = recurringSyncId(previous)))
    }
}

suspend fun Repository.advanceRecurring(id: Long, expectedDate: String, record: Boolean) =
    db.withTransaction {
        val rule = dao.recurring(id) ?: error("周期账单已不存在")
        require(
            rule.enabled &&
                rule.nextDate == expectedDate &&
                !LocalDate.parse(rule.nextDate).isAfter(LocalDate.now())
        ) {
            "周期账单状态已变化，请刷新"
        }
        val next = nextRecurringDate(rule)
        val syncId = stableSyncId("", "recurring-entry:${recurringSyncId(rule)}:$expectedDate")
        if (record && !hasScheduledEntry(syncId))
            save(
                Entry(
                    type = rule.type,
                    amount = rule.amount,
                    categoryId = rule.categoryId,
                    occurredAt =
                        LocalDate.parse(rule.nextDate)
                            .atTime(LocalTime.now())
                            .atZone(ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli(),
                    currencyCode = rule.currencyCode,
                    note = rule.note,
                    accountId = rule.accountId,
                    syncId =
                        stableSyncId("", "recurring-entry:${recurringSyncId(rule)}:$expectedDate"),
                )
            )
        dao.updateRecurring(rule.copy(nextDate = next.toString()))
    }

/** A restored older plan must not charge a period already active or in the recycle bin. */
internal suspend fun Repository.hasScheduledEntry(syncId: String): Boolean =
    dao.hasSyncEntry(syncId) || dao.hasSyncTrash("%\"syncId\":\"$syncId\"%")
