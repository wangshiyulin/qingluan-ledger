package com.qingluan.ledger

import androidx.room.*
import org.json.*

suspend fun Repository.recycle(ids: Set<Long>): List<Long> = db.withTransaction {
    val categories = dao.allCategories().associateBy { it.id }
    val added = mutableListOf<Long>()
    var count = dao.trashCount()
    val now = System.currentTimeMillis()
    ids.toList().chunked(500).forEach { batch ->
        val entries = dao.entriesByIds(batch)
        require(count + entries.size <= 100000) { "回收站已满，请先清理" }
        added +=
            dao.addTrashList(
                entries.map { e ->
                    val c = categories[e.categoryId] ?: error("分类不存在")
                    TrashRecord(
                        entryJson = ArchiveJson.entry(e).toString(),
                        categoryName = c.name,
                        iconKey = c.iconKey,
                        deletedAt = now,
                    )
                }
            )
        dao.deleteIds(entries.map { it.id })
        count += entries.size
    }
    added
}

suspend fun Repository.restoreTrash(ids: Set<Long>) = db.withTransaction {
    val categories = dao.allCategories().toMutableList()
    val activeIds = dao.entryIds().toMutableSet()
    val amounts = mutableMapOf<Pair<String, String>, Long>()
    ids.toList().chunked(500).forEach { batch ->
        val records = dao.trashByIds(batch)
        require(records.size == batch.size) { "回收站记录已变化" }
        records.forEach { record ->
            val e = ArchiveJson.entry(JSONObject(record.entryJson))
            val category =
                categories.firstOrNull {
                    it.id == e.categoryId && it.type == e.type && it.name == record.categoryName
                }
                    ?: categories.firstOrNull {
                        it.name == record.categoryName && it.type == e.type
                    }
            val target =
                category?.id
                    ?: run {
                        require(categories.size < 5000) { "分类数量已达上限" }
                        val created =
                            Category(
                                name = record.categoryName,
                                type = e.type,
                                iconKey = record.iconKey,
                            )
                        val newId = dao.add(created)
                        categories += created.copy(id = newId)
                        newId
                    }
            val key = e.currencyCode to e.type
            val total = amounts.getOrPut(key) { dao.amountTotal(e.currencyCode, e.type, 0) }
            amounts[key] = Math.addExact(total, e.amount)
            val entryId =
                dao.insert(
                    e.copy(
                        id = if (e.id in activeIds) 0 else e.id,
                        categoryId = target,
                        updatedAt = System.currentTimeMillis(),
                    )
                )
            activeIds += entryId
            dao.deleteTrash(record.id)
        }
    }
}
