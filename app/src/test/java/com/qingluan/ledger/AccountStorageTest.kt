package com.qingluan.ledger

import android.database.sqlite.SQLiteDatabase
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Uses the schema actually shipped in the preceding 1.2.0 archive, not the new compiler output. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AccountStorageTest {
    @Test
    fun previousVersionNineRetainsWallet() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val name = "framework-upgrade-${UUID.randomUUID()}.db"
        val path = context.getDatabasePath(name)
        path.parentFile!!.mkdirs()
        val schema =
            JSONObject(
                    javaClass.getResourceAsStream("/legacy-schema-9.json")!!.bufferedReader().use {
                        it.readText()
                    }
                )
                .getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(path, null).use { db ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indexes = entity.optJSONArray("indices") ?: org.json.JSONArray()
                for (j in 0 until indexes.length()) db.execSQL(
                    indexes.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table)
                )
            }
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)"
            )
            db.execSQL(
                "INSERT INTO room_master_table (id,identity_hash) VALUES(42,?)",
                arrayOf(schema.getString("identityHash")),
            )

            db.execSQL(
                "INSERT INTO journal VALUES('legacy','account','CNY',25000,'旧卡','','',0,'','',42,0,0,'bank','rose')"
            )
            db.version = 9
        }
        val repo = Repository(context, name)
        try {
            val old = repo.dao.journal().single()
            assertEquals(25000L, old.amount)
            assertEquals("旧卡", old.name)
            assertTrue(old.trackBalance)
            assertEquals("", old.lastFour)
            val updated =
                old.copy(
                    lastFour = "0123",
                    accountType = "储蓄卡",
                    trackBalance = false,
                    pearl = true,
                    badge = "招商银行",
                )
            repo.changeMovement(updated, old)
            assertEquals(updated, repo.dao.journal().single())
            assertEquals(updated, Movement.read(JSONObject(updated.json().toString())))
            assertTrue(Movement.read(old.json().apply { remove("trackBalance") }).trackBalance)
        } finally {
            repo.db.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun manualBalanceAndScheduledDebits() {
        val bank = Movement(kind = "account", currency = "CNY", amount = 25000)
        val rows = listOf(Entry(categoryId = 1L, amount = 560, accountId = bank.uid))
        val flows = postings(rows, listOf(bank))
        assertEquals(24440L, balances(listOf(bank), flows).getValue(bank.uid))
        assertEquals(
            25000L,
            balances(listOf(bank.copy(trackBalance = false)), flows).getValue(bank.uid),
        )
        val today = java.time.LocalDate.of(2026, 12, 28)
        val due =
            RecurringBill(
                name = "计划",
                amount = 10000,
                categoryId = 1,
                nextDate = today.toString(),
                frequency = "DAY",
                accountId = bank.uid,
            )
        assertEquals(
            today.plusDays(2),
            firstShortfall(bank, bank.amount, today, listOf(due), emptyList()),
        )
        assertNull(
            firstShortfall(
                bank.copy(trackBalance = false),
                bank.amount,
                today,
                listOf(due),
                emptyList(),
            )
        )
        assertEquals(1L, Money.parse("0.00000001", "BTC"))
        assertEquals(1L, Money.parse("0.000001", "USDT"))
    }
}
