package com.qingluan.ledger

import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Finance120Test {
    val a = Movement(kind = "account", currency = "CNY", amount = 20000, name = "现金")
    val b = Movement(kind = "account", currency = "JPY", amount = 0, name = "日元")
    val expense = Entry(id = 1, amount = 10000, categoryId = 1, accountId = a.uid)
    val refund =
        Movement(
            kind = "refund",
            currency = "CNY",
            amount = 3000,
            parent = expense.syncId,
            source = a.uid,
        )

    @Test
    fun emptyTrashRollsBackIfDeletingLinkedRefundFails() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val name = "trash-command.db"
        val repo = Repository(context, name)
        try {
            val commands = BillCommands(repo)
            repo.seed()
            repo.changeMovement(a)
            val cat = repo.dao.allCategories().first { it.type == "EXPENSE" }.id
            repo.save(expense.copy(id = 0, categoryId = cat))
            repo.changeMovement(refund)
            commands.recycleAll()
            assertEquals(1, repo.dao.trashCount())
            val db = repo.db.openHelper.writableDatabase
            db.execSQL(
                "CREATE TRIGGER fail_cleanup BEFORE DELETE ON journal " +
                    "BEGIN SELECT RAISE(ABORT, 'cleanup interrupted'); END"
            )
            val error = runCatching { commands.emptyTrash() }.exceptionOrNull()
            assertTrue(error.toString(), error?.message?.contains("cleanup interrupted") == true)
            assertEquals(1, repo.dao.trashCount())
            assertTrue(refund in repo.dao.journal())
            db.execSQL("DROP TRIGGER fail_cleanup")
            commands.emptyTrash()
            assertEquals(0, repo.dao.trashCount())
            assertEquals(listOf(a), repo.dao.journal())
        } finally {
            repo.db.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun deleteAccountPreservesBillsAndCounterparty() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repo = Repository(context, "delete120.db")
        try {
            repo.seed()
            repo.changeMovement(a)
            repo.changeMovement(b)
            val cat = repo.dao.allCategories().first { it.type == "EXPENSE" }.id
            repo.save(expense.copy(id = 0, categoryId = cat))
            repo.changeMovement(refund)
            val ids = repo.recycle(repo.dao.entryIds().toSet())
            repo.save(expense.copy(id = 0, categoryId = cat, syncId = java.util.UUID.randomUUID().toString()))
            repo.saveRecurring(RecurringBill(name = "月费", amount = 100, categoryId = cat, accountId = a.uid))
            repo.changeMovement(Movement(kind = "transfer", source = a.uid, target = b.uid,
                currency = a.currency, amount = 1000, received = 200))
            repo.deleteAccount(a)
            repo.restoreTrash(ids.toSet())
            val rows = repo.dao.allEntries()
            assertEquals(2, rows.size)
            assertTrue(rows.all { it.accountId == null })
            assertNull(repo.dao.allRecurring().single().accountId)
            val journal = repo.dao.journal()
            checkJournal(journal, rows)
            assertEquals(mapOf(b.uid to 200L), balances(journal, postings(rows,journal)))
            assertEquals(17000L, totals(netEntries(rows,journal)).expense)
            assertEquals(1, CompleteBackup.decode(LocalDataManager(context,repo).export()).journal.accounts().size)
        } finally {
            repo.db.close()
            context.deleteDatabase("delete120.db")
        }
    }

    @Test
    fun laterRefundAndReimbursementReduceOriginalMonthOnly() {
        val december = LocalDate.of(2025, 12, 31)
        val january = december.plusDays(1)
        fun time(day: LocalDate) =
            day.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val bills = listOf(expense.copy(occurredAt = time(december)))
        val claim = refund.copy(uid = "claim", kind = "claim", time = time(december))
        val paid = claim.copy(uid = "paid", kind = "paid", time = time(january))
        val records = listOf(a, refund.copy(time = time(january)), claim, paid)
        checkJournal(records, bills)
        val net = netEntries(bills, records)
        assertEquals(4000L, totals(net.filter { DateSpan.month(december).contains(it) }).expense)
        assertFalse(net.any { DateSpan.month(january).contains(it) })
        val flows = postings(bills, records)
        assertEquals(-10000L, flows.filter { it.time == time(december) }.sumOf { it.delta })
        assertEquals(6000L, flows.filter { it.time == time(january) }.sumOf { it.delta })
        assertTrue(postings(emptyList(), records).isEmpty())
    }

    @Test
    fun linkedAndCurrency() {
        val x =
            Movement(
                kind = "transfer",
                currency = "CNY",
                amount = 2000,
                source = a.uid,
                target = b.uid,
                received = 400,
            )
        val list = listOf(a, b, refund, x)
        checkJournal(list, listOf(expense))
        val net = netEntries(listOf(expense), list)
        assertEquals(7000L, totals(net).expense)
        assertEquals(
            mapOf(a.uid to 11000L, b.uid to 400L),
            balances(list, postings(listOf(expense), list)),
        )
        assertTrue(
            runCatching {
                checkJournal(list + refund.copy(uid = "more", amount = 8000), listOf(expense))
            }
                .isFailure
        )
        assertTrue(
            runCatching { checkJournal(list, listOf(expense.copy(currencyCode = "USD"))) }.isFailure
        )
    }

    @Test
    fun claimsAndDebt() {
        val claim = refund.copy(uid = "claim", kind = "claim", amount = 6000)
        val paid = claim.copy(uid = "paid", kind = "paid", amount = 5000)
        val loan = Movement(kind = "lend", currency = "CNY", amount = 8000, source = a.uid)
        val repayment = loan.copy(kind = "repay", amount = 2000, uid = "repay", parent = loan.uid)
        val records = listOf(a, refund, claim, paid, loan, repayment)
        checkJournal(records, listOf(expense))
        assertEquals(2000L, netEntries(listOf(expense), records).single().amount)
        assertEquals(12000L, balances(records, postings(listOf(expense), records))[a.uid])
        assertTrue(
            runCatching {
                checkJournal(
                    records + repayment.copy(uid = "extra", amount = 7000),
                    listOf(expense),
                )
            }
                .isFailure
        )
    }

    @Test
    fun mathAndDates() {
        assertEquals("26.00", calculateAmount("12+3*5-1", "CNY"))
        assertEquals("3", calculateAmount("5/2", "JPY"))
        assertNull(calculateAmount("1/0", "CNY"))
        assertNull(calculateAmount("1-9", "CNY"))
        val d = LocalDate.of(2024, 3, 31)
        assertEquals(LocalDate.of(2024, 3, 1), previousSpan(d, d, false).end)
        assertEquals(
            7,
            java.time.temporal.ChronoUnit.DAYS.between(dateOptions(d).getValue("近7天").first, d) + 1,
        )
        val old = BudgetRule("CNY", 0, 100, "2024-02")
        assertEquals(2, copyBudgets(listOf(old), d, false).size)
    }

    @Test
    fun mapping() {
        val rows = CsvImport.parse("2025-01-02 12:00:00,¥12.50,支出,购物,123\n2025-01-03,5,收入,退款,112")
        val preview =
            mappedPreview(
                rows,
                mapOf("日期" to 0, "金额" to 1, "收支" to 2, "分类" to 3, "单号" to 4),
                "微信",
                "csv",
                "CNY",
                emptyMap(),
                emptyMap(),
            )
        assertEquals(1250L, preview.bills.single().amount)
        assertEquals(1, preview.errors.size)
        assertEquals(
            listOf(false, true),
            CsvImport.duplicateFlags(emptyList(), emptyList(), preview.bills + preview.bills),
        )
    }

    @Test
    fun backupRecycleRestore() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repo = Repository(context, "finance120.db")
        try {
            repo.seed()
            repo.changeMovement(a)
            repo.save(
                expense.copy(
                    id = 0,
                    categoryId = repo.dao.allCategories().first { it.type == "EXPENSE" }.id,
                )
            )
            repo.changeMovement(refund)
            val manager = LocalDataManager(context, repo)
            val raw = manager.export()
            val selective =
                CompleteBackup.decode(manager.exportSelection(setOf(BackupSection.BILLS)))
            assertEquals(2, selective.journal.size)
            val ids = repo.recycle(repo.dao.entryIds().toSet())
            assertTrue(repo.dao.lightRows().isEmpty())
            assertEquals(2, CompleteBackup.decode(manager.export()).journal.size)
            repo.restoreTrash(ids.toSet())
            manager.restore(raw)
            assertEquals(
                7000L,
                netEntries(repo.dao.lightRows(), repo.dao.journal()).single().amount,
            )
        } finally {
            repo.db.close()
            context.deleteDatabase("finance120.db")
        }
    }

    @Test
    fun largeProjection() {
        for (n in listOf(10000, 50000, 100000)) {
            val rows = List(n) { expense.copy(syncId = it.toString(), id = it + 1L) }
            assertEquals(
                n * 10000L - 3000,
                totals(netEntries(rows, listOf(refund.copy(parent = "1")))).expense,
            )
        }
    }

    @Test
    fun chunkBackupRoundTrip() {
        val secret = "test-password".toCharArray()
        val original = "青鸾".repeat(180000)
        val encrypted = BackupCipher.encrypt(original, secret)
        assertEquals(original, BackupCipher.decrypt(encrypted, secret))
        val damaged = org.json.JSONObject(encrypted)
        damaged.getJSONArray("blocks").remove(0)
        assertTrue(runCatching { BackupCipher.decrypt(damaged.toString(), secret) }.isFailure)
    }

    @Test
    fun accountFeeAndAdjustment() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repo = Repository(context, "fee120.db")
        try {
            repo.seed()
            repo.changeMovement(a)
            repo.changeMovement(b)
            val transfer =
                Movement(
                    kind = "transfer",
                    source = a.uid,
                    target = b.uid,
                    currency = a.currency,
                    amount = 4000,
                    received = 800,
                )
            repo.changeMovement(transfer, fee = 50)
            assertEquals(50L, repo.dao.allEntries().single().amount)
            val adjusted = transfer.copy(amount = 2000)
            repo.changeMovement(adjusted, transfer, fee = 30)
            val all = repo.dao.journal()
            assertEquals(17970L, balances(all, postings(repo.dao.allEntries(), all))[a.uid])
            repo.changeMovement(adjusted, adjusted, true)
            assertTrue(repo.dao.allEntries().isEmpty())
        } finally {
            repo.db.close()
            context.deleteDatabase("fee120.db")
        }
    }
}
