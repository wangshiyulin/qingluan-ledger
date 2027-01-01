package com.qingluan.ledger

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.room.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withContext
import org.json.*

class Repository(context: Context, databaseName: String = "qingluan.db") {
    val db =
        Room.databaseBuilder(context, LedgerDb::class.java, databaseName)
            .addMigrations(
                LedgerDb.MIGRATION_1_2,
                LedgerDb.MIGRATION_2_3,
                LedgerDb.MIGRATION_3_4,
                LedgerDb.MIGRATION_4_5,
                LedgerDb.MIGRATION_5_6,
                LedgerDb.MIGRATION_6_7,
                LedgerDb.MIGRATION_7_8,
                LedgerDb.MIGRATION_8_9,
                LedgerDb.MIGRATION_9_10,
            )
            .build()
    val dao = db.dao()

    suspend fun seed() = db.withTransaction {
        if (dao.allCategories().isEmpty()) {
            val colorKeys = CategoryColorKeys.labels.keys.filter { it != "auto" }
            val seedColors = (colorKeys.shuffled() + colorKeys.shuffled()).iterator()
            listOf("餐饮", "购物", "交通", "居住", "日用", "医疗", "娱乐", "旅行", "教育", "人情", "其他")
                .forEachIndexed { i, n ->
                    dao.add(
                        Category(
                            name = n,
                            type = "EXPENSE",
                            sortOrder = i,
                            isDefault = true,
                            iconKey = icons[i % icons.size],
                            colorKey = seedColors.next(),
                        )
                    )
                }
            val incomeIcons = listOf("salary", "gift", "stock", "work", "refund", "money")
            listOf("工资", "奖金", "理财", "兼职", "退款", "其他").forEachIndexed { i, n ->
                dao.add(
                    Category(
                        name = n,
                        type = "INCOME",
                        sortOrder = i,
                        isDefault = true,
                        iconKey = incomeIcons[i],
                        colorKey = seedColors.next(),
                    )
                )
            }
        }
    }

    suspend fun save(e: Entry) = db.withTransaction {
        validateBillExtras(e.tags, e.receipt)
        val journal = dao.journal()
        if (e.accountId != null)
            require(
                journal.any {
                    it.uid == e.accountId && it.kind == "account" && it.currency == e.currencyCode
                }
            ) {
                "请重新选择账户"
            }
        if (e.id != 0L) {
            val id = entrySyncId(dao.entry(e.id) ?: error("账单已不存在"))
            checkJournal(
                journal.filter { it.kind == "account" || it.parent == id },
                listOf(e.copy(syncId = id)),
            )
        }
        require(e.amount > 0)
        require(Currencies.contains(e.currencyCode)) { "不支持的币种" }
        require(dao.allCategories().any { it.id == e.categoryId && it.type == e.type })
        require(e.id == 0L || dao.entryExists(e.id)) { "账单已不存在" }
        for (type in listOf("INCOME", "EXPENSE")) {
            Math.addExact(
                dao.amountTotal(e.currencyCode, type, e.id),
                if (e.type == type) e.amount else 0L,
            )
        }
        if (e.id == 0L) {
            require(e.syncId.isEmpty() || !dao.hasSyncEntry(e.syncId)) { "这笔账单已存在" }
            dao.insert(e)
        } else {
            val previous = dao.entry(e.id) ?: error("账单已不存在")
            dao.update(e.copy(syncId = entrySyncId(previous), createdAt = previous.createdAt))
        }
        if (e.accountId != null || e.id != 0L && journal.isNotEmpty())
            balances(journal, postings(dao.lightRows(), journal))
    }

    suspend fun category(c: Category) = db.withTransaction {
        require(c.name.trim().isNotEmpty()) { "分类名称不能为空" }
        require(c.type in listOf("INCOME", "EXPENSE") && c.iconKey in icons) { "分类类型或图标无效" }
        require(c.colorKey in CategoryColorKeys.labels) { "分类颜色无效" }
        require(!c.excludeStats || c.type == "EXPENSE") { "只有支出分类可以不计入统计" }
        if (c.id != 0L) {
            val existing = dao.allCategories().find { it.id == c.id }
            require(existing != null && existing.type == c.type) { "不能改变已有分类的收支类型" }
        }
        require(
            dao.allCategories().none {
                it.id != c.id && it.type == c.type && it.name == c.name.trim()
            }
        )
        if (c.id == 0L) dao.add(c.copy(name = c.name.trim()))
        else dao.updateCategory(c.copy(name = c.name.trim()))
    }

    suspend fun remove(c: Category, target: Long?) = db.withTransaction {
        val same = dao.allCategories().filter { it.type == c.type && it.id != c.id }
        require(same.isNotEmpty()) { "每种类型至少保留一个分类" }
        if (
            dao.references(c.id) > 0 ||
                dao.recurringReferences(c.id) > 0 ||
                dao.installmentReferences(c.id) > 0
        ) {
            require(same.any { it.id == target }) { "请先选择历史账单迁移分类" }
            dao.migrate(c.id, target!!, System.currentTimeMillis())
            dao.migrateRecurring(c.id, target)
            dao.migrateInstallments(c.id, target)
        }
        dao.deleteCategory(c.id)
    }

    suspend fun migrateCategory(sourceId: Long, targetId: Long): Int = db.withTransaction {
        require(sourceId != targetId) { "来源与目标分类不能相同" }
        val categories = dao.allCategories().associateBy { it.id }
        val source = categories[sourceId] ?: error("来源分类已不存在")
        val target = categories[targetId] ?: error("目标分类已不存在")
        require(source.type == target.type) { "只能迁移到相同收支类型的分类" }
        val count = dao.references(sourceId)
        dao.migrate(sourceId, targetId, System.currentTimeMillis())
        count
    }

    suspend fun reorderCategories(type: String, ids: List<Long>) = db.withTransaction {
        val current = dao.allCategories().filter { it.type == type }
        require(
            ids.size == current.size &&
                ids.toSet().size == ids.size &&
                ids.toSet() == current.map { it.id }.toSet()
        ) {
            "分类顺序已变化"
        }
        val lookup = current.associateBy { it.id }
        ids.forEachIndexed { order, id ->
            dao.updateCategory(lookup.getValue(id).copy(sortOrder = order))
        }
    }

    suspend fun backup(): String = db.withTransaction {
        Backup.encode(dao.allCategories(), dao.allEntries())
    }

    suspend fun restore(raw: String) {
        val (cs, es) = withContext(Dispatchers.Default) { Backup.decode(raw) }
        db.withTransaction {
            dao.clearInstallments()
            dao.clearRecurring()
            dao.clearTrash()
            dao.clear()
            dao.clearCategories()
            cs.forEach { dao.add(it) }
            es.forEach { dao.insert(it) }
        }
    }

    companion object {
        val icons = CategoryIcons.labels.keys.toList()
    }
}
