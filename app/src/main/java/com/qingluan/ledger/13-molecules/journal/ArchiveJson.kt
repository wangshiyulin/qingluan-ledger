package com.qingluan.ledger

import androidx.room.*
import java.time.*
import org.json.*

object ArchiveJson {
    fun entry(e: Entry): JSONObject =
        JSONObject()
            .put("id", e.id)
            .put("type", e.type)
            .put("amount", e.amount)
            .put("categoryId", e.categoryId)
            .put("occurredAt", e.occurredAt)
            .put("note", e.note)
            .put("createdAt", e.createdAt)
            .put("updatedAt", e.updatedAt)
            .put("currencyCode", e.currencyCode)
            .put("tags", e.tags)
            .put("receipt", e.receipt)
            .put("syncId", e.syncId)
            .put("accountId", e.accountId)

    fun entry(j: JSONObject): Entry =
        Entry(
                exactLong(j, "id"),
                j.getString("type"),
                exactLong(j, "amount"),
                exactLong(j, "categoryId"),
                exactLong(j, "occurredAt"),
                j.getString("note"),
                exactLong(j, "createdAt"),
                exactLong(j, "updatedAt"),
                j.getString("currencyCode"),
                j.getString("tags"),
                j.getString("receipt"),
                readSyncId(j),
                j.optString("accountId").ifBlank { null },
            )
            .also {
                require(
                    it.id > 0 &&
                        it.amount > 0 &&
                        it.type in listOf("INCOME", "EXPENSE") &&
                        Currencies.contains(it.currencyCode)
                ) {
                    "回收站账单无效"
                }
                validateBillExtras(it.tags, it.receipt)
            }

    fun trash(t: TrashRecord) =
        JSONObject()
            .put("id", t.id)
            .put("entry", JSONObject(t.entryJson))
            .put("categoryName", t.categoryName)
            .put("iconKey", t.iconKey)
            .put("deletedAt", t.deletedAt)

    fun trash(j: JSONObject) =
        TrashRecord(
                exactLong(j, "id"),
                entry(j.getJSONObject("entry")).let { entry(it).toString() },
                j.getString("categoryName"),
                j.getString("iconKey"),
                exactLong(j, "deletedAt"),
            )
            .also {
                require(
                    it.id > 0 &&
                        it.categoryName.isNotBlank() &&
                        it.iconKey in CategoryIcons.labels.keys &&
                        it.deletedAt >= 0
                ) {
                    "回收站记录无效"
                }
            }

    fun recurring(r: RecurringBill) =
        JSONObject()
            .put("id", r.id)
            .put("name", r.name)
            .put("type", r.type)
            .put("amount", r.amount)
            .put("currencyCode", r.currencyCode)
            .put("categoryId", r.categoryId)
            .put("note", r.note)
            .put("nextDate", r.nextDate)
            .put("frequency", r.frequency)
            .put("interval", r.interval)
            .put("anchorDay", r.anchorDay)
            .put("anchorMonth", r.anchorMonth)
            .put("enabled", r.enabled)
            .put("syncId", r.syncId)
            .put("accountId", r.accountId)

    fun recurring(j: JSONObject) =
        RecurringBill(
            exactLong(j, "id"),
            j.getString("name"),
            j.getString("type"),
            exactLong(j, "amount"),
            j.getString("currencyCode"),
            exactLong(j, "categoryId"),
            j.getString("note"),
            j.getString("nextDate"),
            j.getString("frequency"),
            Math.toIntExact(exactLong(j, "interval")),
            Math.toIntExact(exactLong(j, "anchorDay")),
            Math.toIntExact(exactLong(j, "anchorMonth")),
            j.getBoolean("enabled"),
            readSyncId(j),
            j.optString("accountId").ifBlank { null },
        )
}
