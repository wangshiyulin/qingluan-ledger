package com.qingluan.ledger

import androidx.room.withTransaction

suspend fun editBills(
    repository: Repository,
    ids: Set<Long>,
    category: Long?,
    note: String?,
    tags: String?,
) =
    repository.db.withTransaction {
        val entries = ids.chunked(400).flatMap { repository.dao.entriesByIds(it) }
        require(entries.size == ids.size) { "账单已变化，请重新选择" }
        val target = category?.let { id ->
            repository.dao.allCategories().find { it.id == id } ?: error("分类不存在")
        }
        require(target == null || entries.all { it.type == target.type }) { "批量分类只支持相同收支类型" }
        entries.forEach { e ->
            val next =
                e.copy(
                    categoryId = target?.id ?: e.categoryId,
                    note = note ?: e.note,
                    tags = tags ?: e.tags,
                    updatedAt = System.currentTimeMillis(),
                )
            validateBillExtras(next.tags, next.receipt)
            repository.dao.update(next)
        }
    }
