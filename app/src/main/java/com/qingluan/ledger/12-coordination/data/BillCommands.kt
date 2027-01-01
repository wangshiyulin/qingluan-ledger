package com.qingluan.ledger

import androidx.room.withTransaction

/** UI boundary. Operations execute under the caller's action scope and ledger mutex. */
internal class BillCommands(private val store: Repository) {
    suspend fun saveBatch(entries: List<Entry>) =
        store.db.withTransaction { entries.forEach { store.save(it) } }

    fun exportRows() = store.dao.entries()

    suspend fun load(id: Long) = store.dao.entry(id)

    suspend fun withReceipts(rows: List<Entry>) = store.dao.withReceipts(rows)

    suspend fun edit(ids: Set<Long>, category: Long?, note: String?, tags: String?) =
        editBills(store, ids, category, note, tags)

    suspend fun recycleAll() =
        store.db.withTransaction { store.recycle(store.dao.entryIds().toSet()) }

    suspend fun emptyTrash() =
        store.db.withTransaction {
            store.dao.clearTrash()
            store.purgeUnlinked()
        }

    suspend fun category(value: Category) = store.category(value)

    suspend fun remove(value: Category, target: Long?) = store.remove(value, target)

    suspend fun reorderCategories(type: String, ids: List<Long>) =
        store.reorderCategories(type, ids)

    suspend fun migrateCategory(from: Long, to: Long) = store.migrateCategory(from, to)

    suspend fun deleteSettledLoan(loan: Movement, payments: List<Movement>) =
        store.deleteSettledLoan(loan, payments)

    suspend fun deleteAccount(account: Movement) = store.deleteAccount(account)

    suspend fun changeMovement(
        value: Movement,
        previous: Movement?,
        delete: Boolean = false,
        fee: Long = 0,
    ) = store.changeMovement(value, previous, delete, fee)

    suspend fun deleteRecurring(id: Long) = store.dao.deleteRecurring(id)

    suspend fun saveRecurring(rule: RecurringBill) = store.saveRecurring(rule)

    suspend fun advanceRecurring(id: Long, expectedDate: String, record: Boolean) =
        store.advanceRecurring(id, expectedDate, record)

    suspend fun saveInstallment(plan: InstallmentPlan) = store.saveInstallment(plan)

    suspend fun confirmInstallment(id: Long, paid: Int) = store.confirmInstallment(id, paid)

    suspend fun setInstallmentEnabled(id: Long, paid: Int, enabled: Boolean) =
        store.setInstallmentEnabled(id, paid, enabled)

    suspend fun deleteInstallment(id: Long, paid: Int) = store.deleteInstallment(id, paid)
}
