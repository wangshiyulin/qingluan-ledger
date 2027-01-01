package com.qingluan.ledger

import androidx.datastore.preferences.core.*
import androidx.room.*
import kotlinx.coroutines.flow.*
import org.json.*

@Dao
interface LedgerDao {
    @Insert suspend fun addParts(parts: List<ReceiptPart>)

    @Query("DELETE FROM receipt_parts WHERE bill=:id") suspend fun deleteParts(id: Long)

    @Query("SELECT * FROM receipt_parts WHERE bill IN (:ids) ORDER BY bill,part")
    suspend fun parts(ids: List<Long>): List<ReceiptPart>

    @Transaction
    suspend fun insert(e: Entry): Long {
        val id = insertRow(e.copy(receipt = if (e.receipt.isEmpty()) "" else "1"))
        if (e.receipt.isNotEmpty())
            addParts(e.receipt.chunked(262144).mapIndexed { i, chunk -> ReceiptPart(id, i, chunk) })
        return id
    }

    @Transaction
    suspend fun update(e: Entry) {
        updateRow(e.copy(receipt = if (e.receipt.isEmpty()) "" else "1"))
        deleteParts(e.id)
        if (e.receipt.isNotEmpty())
            addParts(
                e.receipt.chunked(262144).mapIndexed { i, chunk -> ReceiptPart(e.id, i, chunk) }
            )
    }

    @Transaction suspend fun allEntries(): List<Entry> = withReceipts(allRows())

    @Transaction
    suspend fun entry(id: Long): Entry? = withReceipts(rowsByIds(listOf(id))).firstOrNull()

    @Transaction
    suspend fun entriesByIds(ids: List<Long>): List<Entry> = withReceipts(rowsByIds(ids))

    suspend fun withReceipts(rows: List<Entry>): List<Entry> {
        val ids = rows.filter { it.receipt == "1" }.map { it.id }
        if (ids.isEmpty()) return rows
        val map = ids.chunked(400).flatMap { parts(it) }.groupBy { it.bill }
        return rows.map { e ->
            if (e.receipt != "1") e
            else e.copy(receipt = map.getValue(e.id).joinToString("") { it.payload })
        }
    }

    @Query("SELECT * FROM journal ORDER BY time,uid") fun movements(): Flow<List<Movement>>

    @Query("SELECT * FROM journal ORDER BY time,uid") suspend fun journal(): List<Movement>

    @Upsert suspend fun putMovement(m: Movement)

    @Query("DELETE FROM journal WHERE uid=:id") suspend fun removeMovement(id: String)

    @Query("UPDATE transactions SET accountId=NULL WHERE accountId=:account")
    suspend fun detachBills(account: String)

    @Query("UPDATE recurring_bills SET accountId=NULL WHERE accountId=:account")
    suspend fun detachRecurring(account: String)

    @Query("UPDATE installment_plans SET accountId=NULL WHERE accountId=:account")
    suspend fun detachPlans(account: String)

    @Update suspend fun updateTrash(record: TrashRecord)

    @Query("DELETE FROM journal") suspend fun clearJournal()

    @Query(
        "SELECT id,type,amount,categoryId,occurredAt,note,createdAt,updatedAt,currencyCode,tags,CASE WHEN receipt='' THEN '' ELSE '1' END AS receipt,syncId,accountId FROM transactions ORDER BY occurredAt DESC,id DESC"
    )
    fun summaries(): Flow<List<Entry>>

    @Query(
        "SELECT id,type,amount,categoryId,occurredAt,note,createdAt,updatedAt,currencyCode,tags,'' AS receipt,syncId,accountId FROM transactions"
    )
    suspend fun lightRows(): List<Entry>

    @Query("SELECT COALESCE(SUM(LENGTH(CAST(payload AS BLOB))), 0) FROM receipt_parts")
    suspend fun receiptContentBytes(): Long

    @Query("SELECT COALESCE(SUM(LENGTH(CAST(entryJson AS BLOB))), 0) FROM trash_entries")
    suspend fun trashContentBytes(): Long

    fun entries(): Flow<List<Entry>> = summaries().map { withReceipts(it) }

    @Query("SELECT EXISTS(SELECT 1 FROM transactions WHERE syncId=:syncId)")
    suspend fun hasSyncEntry(syncId: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM trash_entries WHERE entryJson LIKE :pattern)")
    suspend fun hasSyncTrash(pattern: String): Boolean

    @Query("SELECT * FROM transactions WHERE id IN (:ids)")
    suspend fun rowsByIds(ids: List<Long>): List<Entry>

    @Query("SELECT id FROM transactions") suspend fun entryIds(): List<Long>

    @Query("DELETE FROM transactions WHERE id IN (:ids)") suspend fun deleteIds(ids: List<Long>)

    @Query("SELECT COUNT(*) FROM trash_entries") suspend fun trashCount(): Int

    @Query("SELECT * FROM trash_entries WHERE id IN (:ids)")
    suspend fun trashByIds(ids: List<Long>): List<TrashRecord>

    @Insert suspend fun addTrashList(records: List<TrashRecord>): List<Long>

    @Query("SELECT * FROM trash_entries ORDER BY deletedAt DESC, id DESC")
    fun trashEntries(): Flow<List<TrashRecord>>

    @Query("SELECT * FROM trash_entries ORDER BY deletedAt DESC, id DESC")
    suspend fun allTrash(): List<TrashRecord>

    @Query("SELECT * FROM trash_entries WHERE id=:id") suspend fun trash(id: Long): TrashRecord?

    @Insert suspend fun addTrash(record: TrashRecord): Long

    @Query("DELETE FROM trash_entries WHERE id=:id") suspend fun deleteTrash(id: Long)

    @Query("DELETE FROM trash_entries") suspend fun clearTrash()

    @Query("DELETE FROM trash_entries WHERE deletedAt < :cutoff")
    suspend fun pruneTrash(cutoff: Long)

    @Query("SELECT * FROM recurring_bills ORDER BY nextDate, id")
    fun recurringBills(): Flow<List<RecurringBill>>

    @Query("SELECT * FROM recurring_bills ORDER BY nextDate, id")
    suspend fun allRecurring(): List<RecurringBill>

    @Query("SELECT * FROM recurring_bills WHERE id=:id")
    suspend fun recurring(id: Long): RecurringBill?

    @Insert suspend fun addRecurring(rule: RecurringBill): Long

    @Update suspend fun updateRecurring(rule: RecurringBill)

    @Query("DELETE FROM recurring_bills WHERE id=:id") suspend fun deleteRecurring(id: Long)

    @Query("DELETE FROM recurring_bills") suspend fun clearRecurring()

    @Query("SELECT COUNT(*) FROM recurring_bills WHERE categoryId=:id")
    suspend fun recurringReferences(id: Long): Int

    @Query("UPDATE recurring_bills SET categoryId=:target WHERE categoryId=:source")
    suspend fun migrateRecurring(source: Long, target: Long)

    @Query("SELECT * FROM installment_plans ORDER BY nextDate, id")
    fun installmentPlans(): Flow<List<InstallmentPlan>>

    @Query("SELECT * FROM installment_plans ORDER BY nextDate, id")
    suspend fun allInstallments(): List<InstallmentPlan>

    @Query("SELECT * FROM installment_plans WHERE id=:id")
    suspend fun installment(id: Long): InstallmentPlan?

    @Insert suspend fun addInstallment(plan: InstallmentPlan): Long

    @Update suspend fun updateInstallment(plan: InstallmentPlan)

    @Query("DELETE FROM installment_plans WHERE id=:id") suspend fun deleteInstallment(id: Long)

    @Query("DELETE FROM installment_plans") suspend fun clearInstallments()

    @Query("SELECT COUNT(*) FROM installment_plans WHERE categoryId=:id")
    suspend fun installmentReferences(id: Long): Int

    @Query("UPDATE installment_plans SET categoryId=:target WHERE categoryId=:source")
    suspend fun migrateInstallments(source: Long, target: Long)

    @Query("SELECT * FROM categories ORDER BY sortOrder,id") fun categories(): Flow<List<Category>>

    @Query("SELECT * FROM transactions") suspend fun allRows(): List<Entry>

    @Query("SELECT EXISTS(SELECT 1 FROM transactions WHERE id=:id)")
    suspend fun entryExists(id: Long): Boolean

    @Query(
        "SELECT COALESCE(SUM(amount), 0) FROM transactions WHERE id != :excludingId AND currencyCode=:currency AND type=:type"
    )
    suspend fun amountTotal(currency: String, type: String, excludingId: Long): Long

    @Query("SELECT * FROM categories ORDER BY sortOrder,id")
    suspend fun allCategories(): List<Category>

    @Insert suspend fun insertRow(e: Entry): Long

    @Update suspend fun updateRow(e: Entry)

    @Query("DELETE FROM transactions WHERE id=:id") suspend fun delete(id: Long)

    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun add(c: Category): Long

    @Update suspend fun updateCategory(c: Category)

    @Query("UPDATE transactions SET categoryId=:target, updatedAt=:now WHERE categoryId=:source")
    suspend fun migrate(source: Long, target: Long, now: Long)

    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId=:id")
    suspend fun references(id: Long): Int

    @Query("DELETE FROM categories WHERE id=:id") suspend fun deleteCategory(id: Long)

    @Query("DELETE FROM transactions") suspend fun clear()

    @Query("DELETE FROM categories") suspend fun clearCategories()
}
