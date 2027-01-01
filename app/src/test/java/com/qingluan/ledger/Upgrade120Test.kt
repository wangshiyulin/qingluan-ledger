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

/** Uses the schema actually shipped in the preceding 1.1.7 archive, not the new compiler output. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Upgrade120Test {
    @Test
    fun previousVersionEightDatabaseOpensWithoutLosingBills() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val name = "framework-upgrade-${UUID.randomUUID()}.db"
        val path = context.getDatabasePath(name)
        path.parentFile!!.mkdirs()
        val schema =
            JSONObject(
                    javaClass.getResourceAsStream("/legacy-schema-8.json")!!.bufferedReader().use {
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
                "INSERT INTO categories(id,name,type,iconKey,sortOrder,isDefault) VALUES(1,'餐饮','EXPENSE','food',0,1)"
            )
            db.execSQL(
                "INSERT INTO categories(id,name,type,iconKey,sortOrder,isDefault) VALUES(2,'工资','INCOME','salary',0,1)"
            )
            db.execSQL(
                "INSERT INTO transactions (id,type,amount,categoryId,occurredAt,note,createdAt,updatedAt,currencyCode,tags,receipt,syncId) VALUES(9,'EXPENSE',789,1,1000,'升级前账单',900,1100,'CNY','午餐','','')"
            )
            db.execSQL("UPDATE transactions SET receipt=? WHERE id=9", arrayOf("a".repeat(530000)))
            db.version = 8
        }
        val repository = Repository(context, name)
        try {
            val entry = repository.dao.allEntries().single()
            assertEquals(9L, entry.id)
            assertEquals("a".repeat(530000), entry.receipt)
            assertEquals(3, repository.dao.parts(listOf(9L)).size)
            assertNull(entry.accountId)
            assertEquals(789L, entry.amount)
            assertEquals("升级前账单", entry.note)
            assertEquals("午餐", entry.tags)
            assertEquals(2, repository.dao.allCategories().size)
            assertEquals(10, repository.db.openHelper.writableDatabase.version)
            assertTrue(repository.dao.allCategories().none { it.excludeStats })
            val category = repository.dao.allCategories().first { it.type == "EXPENSE" }
            repository.category(category.copy(excludeStats = true))
            assertTrue(repository.dao.allCategories().single { it.id == category.id }.excludeStats)
            val income = repository.dao.allCategories().single { it.type == "INCOME" }
            assertTrue(
                runCatching { repository.category(income.copy(excludeStats = true)) }.isFailure
            )
        } finally {
            repository.db.close()
            context.deleteDatabase(name)
        }
    }
}
