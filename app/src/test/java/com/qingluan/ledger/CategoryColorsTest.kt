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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CategoryColorsTest {
    private val cats =
        listOf(
            Category(1, "还款", "EXPENSE", excludeStats = true, colorKey = "rose"),
            Category(2, "工资", "INCOME", colorKey = "blue"),
        )

    @Test
    fun colorsRoundTripAndAllOldBillVersionsDefaultToAuto() {
        assertEquals(cats, Backup.decode(Backup.encode(cats, emptyList())).first)
        assertEquals(cats, CompleteBackup.decode(Backup.encode(cats, emptyList())).categories)
        val full = CompleteBackup.encode(cats, emptyList(), PersonalBackup())
        assertEquals(cats, CompleteBackup.decode(full).categories)
        for (version in 1..3) {
            val raw = JSONObject(Backup.encode(cats, emptyList())).put("formatVersion", version)
            if (version == 1) raw.put("currency", "CNY")
            val categories = raw.getJSONArray("categories")
            for (i in 0 until categories.length()) categories.getJSONObject(i).remove("colorKey")
            assertTrue(
                CompleteBackup.decode(raw.toString()).categories.all { it.colorKey == "auto" }
            )
        }
        for (version in listOf(3, 4, 12)) {
            val raw = JSONObject(full).put("formatVersion", version)
            val categories = raw.getJSONArray("categories")
            for (i in 0 until categories.length()) categories.getJSONObject(i).remove("colorKey")
            assertTrue(
                CompleteBackup.decode(raw.toString()).categories.all { it.colorKey == "auto" }
            )
        }
    }

    @Test
    fun invalidColorValuesAreRejected() {
        for (value in listOf<Any>("unknown", true, 1, JSONObject.NULL)) {
            val raw = JSONObject(Backup.encode(cats, emptyList()))
            raw.getJSONArray("categories").getJSONObject(0).put("colorKey", value)
            assertTrue(runCatching { Backup.decode(raw.toString()) }.isFailure)
        }
        assertEquals(13, CategoryColorKeys.labels.size)
        assertEquals("auto", CategoryColorKeys.labels.keys.first())
    }

    @Test
    fun mergeColorAndStatisticsChoicesAreIndependent() {
        val localCategory = cats[0].copy(excludeStats = false, colorKey = "auto")
        val local = CompleteSnapshot(listOf(localCategory, cats[1]), emptyList(), PersonalBackup())
        val remote = local.copy(categories = cats)
        val preview = mergeSnapshots(local, remote)
        assertEquals(2, preview.conflicts.size)
        val colorKey = preview.conflicts.single { it.title == "分类颜色" }.key
        val statsKey = preview.conflicts.single { it.title == "分类统计" }.key
        fun chosen(choices: Set<String>) =
            mergeSnapshots(local, remote, choices).snapshot.categories.single { it.id == 1L }
        assertEquals(localCategory, chosen(emptySet()))
        assertEquals(localCategory.copy(colorKey = "rose"), chosen(setOf(colorKey)))
        assertEquals(localCategory.copy(excludeStats = true), chosen(setOf(statsKey)))
        assertEquals(cats[0], chosen(setOf(colorKey, statsKey)))
    }

    @Test
    fun versionSevenMigrationPreservesExclusionAndBills() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val name = "category-colors-${UUID.randomUUID()}.db"
        val path = context.getDatabasePath(name)
        path.parentFile!!.mkdirs()
        val schema =
            JSONObject(
                    javaClass.getResourceAsStream("/legacy-schema-7.json")!!.bufferedReader().use {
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
            db.execSQL("INSERT INTO categories VALUES(1,'还款','EXPENSE','food',0,1,1)")
            db.execSQL(
                "INSERT INTO transactions (id,type,amount,categoryId,occurredAt,note,createdAt,updatedAt,currencyCode,tags,receipt,syncId) VALUES(9,'EXPENSE',789,1,1000,'原账单',900,1100,'CNY','还款','','')"
            )
            db.version = 7
        }
        val repository = Repository(context, name)
        try {
            assertEquals(10, repository.db.openHelper.writableDatabase.version)
            val category = repository.dao.allCategories().single()
            assertTrue(category.excludeStats)
            assertEquals("auto", category.colorKey)
            assertEquals(789L, repository.dao.allEntries().single().amount)
            assertEquals("原账单", repository.dao.allEntries().single().note)
            repository.category(category.copy(colorKey = "purple"))
            assertEquals("purple", repository.dao.allCategories().single().colorKey)
            assertTrue(
                runCatching { repository.category(category.copy(colorKey = "invalid")) }.isFailure
            )
        } finally {
            repository.db.close()
            context.deleteDatabase(name)
        }
    }
}
