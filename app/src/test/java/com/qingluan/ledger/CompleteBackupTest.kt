package com.qingluan.ledger

import android.graphics.Bitmap
import androidx.datastore.preferences.core.*
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CompleteBackupTest {
    private lateinit var repo: Repository
    private lateinit var manager: LocalDataManager
    private lateinit var name: String
    private val context
        get() = RuntimeEnvironment.getApplication()

    @Before
    fun setup() = runBlocking {
        context.preferences.updateData { emptyPreferences() }
        File(context.filesDir, "restore-journal.json").delete()
        File(context.filesDir, "avatar.jpg").delete()
        name = "complete-${System.nanoTime()}.db"
        repo = Repository(context, name)
        repo.seed()
        manager = LocalDataManager(context, repo)
        repo.save(
            Entry(
                amount = 123,
                categoryId = repo.dao.allCategories().first { it.type == "EXPENSE" }.id,
            )
        )
        context.preferences.edit {
            it[stringPreferencesKey("nickname")] = "备份测试"
            it[stringPreferencesKey("theme")] = "dark"
            it[stringPreferencesKey("palette")] = "blue"
            it[stringPreferencesKey("fontSize")] = "large"
            it[stringPreferencesKey("fontFamily")] = "serif"
            it[booleanPreferencesKey("motion")] = false
        }
        val image = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        File(context.filesDir, "avatar.jpg").outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        image.recycle()
    }

    @After
    fun close() {
        repo.db.close()
        context.deleteDatabase(name)
        File(context.filesDir, "avatar.jpg").delete()
        File(context.filesDir, "restore-journal.json").delete()
    }

    @Test
    fun dailyWorthAndPlanningSurviveRestore() = runBlocking {
        val card =
            Movement(
                kind = "account",
                name = "卡",
                currency = "CNY",
                accountType = "信用卡",
                amount = -5000L,
            )
        repo.changeMovement(card)
        val today = java.time.LocalDate.of(2027, 1, 1)
        val rule = CardCycle(card.uid, 5, 22, 1000L)
        context.writePlanning { it.copy(cards = listOf(rule)) }
        context.recordWorth(repo, today)
        context.recordWorth(repo, today)
        context.recordWorth(repo, today.plusDays(1))
        val raw = manager.export()
        context.preferences.updateData { emptyPreferences() }
        manager.restore(raw)
        val restored = Planning.decode(context.preferences.data.first()[planKey])
        assertEquals(rule, restored.cards.single())
        assertEquals(2, restored.history.size)
        assertEquals((-5000).toBigInteger(), restored.history.first().total.net)
    }

    @Test
    fun fullRoundTripIncludesAvatarAndAllSettings() = runBlocking {
        val budgets = BudgetRules.encode(listOf(BudgetRule("USD", 0, 123450)))
        val tags = TagCatalog.encode(listOf(ManagedTag(categoryId = 1, name = "午餐")))
        context.preferences.edit {
            it[TagCatalog.key] = tags
            it[BudgetRules.mainCurrencyKey] = "USD"
            it[BudgetRules.key] = budgets
        }
        val raw = manager.export()
        assertEquals(15, JSONObject(raw).getInt("formatVersion"))
        val image = File(context.filesDir, "avatar.jpg").readBytes()
        repo.dao.clear()
        context.preferences.updateData { emptyPreferences() }
        File(context.filesDir, "avatar.jpg").delete()
        manager.restore(raw)
        assertEquals(123L, repo.dao.allEntries().single().amount)
        val prefs = context.preferences.data.first()
        assertEquals(TagCatalog.decode(tags), TagCatalog.decode(prefs[TagCatalog.key]!!))
        assertEquals("USD", prefs[BudgetRules.mainCurrencyKey])
        assertEquals(BudgetRules.decode(budgets), BudgetRules.decode(prefs[BudgetRules.key]!!))
        assertEquals("备份测试", prefs[stringPreferencesKey("nickname")])
        assertEquals("dark", prefs[stringPreferencesKey("theme")])
        assertEquals("custom", prefs[stringPreferencesKey("fontSize")])
        assertEquals(
            115,
            prefs[androidx.datastore.preferences.core.intPreferencesKey("customFontPercent")],
        )
        assertEquals("serif", prefs[stringPreferencesKey("fontFamily")])
        assertEquals("jade", prefs[stringPreferencesKey("palette")])
        assertEquals(false, prefs[booleanPreferencesKey("motion")])
        assertArrayEquals(image, File(context.filesDir, "avatar.jpg").readBytes())
        assertFalse(File(context.filesDir, "restore-journal.json").exists())
    }

    @Test
    fun selectedBudgetsRestoreByMergeWithoutReplacingBillsOrProfile() = runBlocking {
        val budgets = BudgetRules.encode(listOf(BudgetRule("USD", 0, 1500)))
        context.preferences.edit { it[BudgetRules.key] = budgets }
        val raw = manager.exportSelection(setOf(BackupSection.BUDGETS))
        val selected = CompleteBackup.decode(raw)
        assertTrue(selected.selectionOnly)
        assertTrue(selected.entries.isEmpty())
        assertTrue(selected.categories.isEmpty())
        assertNull(selected.personal!!.avatar)
        assertEquals("", selected.personal.nickname)
        assertEquals(BudgetRules.decode(budgets), BudgetRules.decode(selected.personal.budgets))
        context.preferences.edit { it.remove(BudgetRules.key) }
        assertTrue(runCatching { manager.restore(raw) }.isFailure)
        manager.merge(manager.compareRestore(raw), emptySet())
        assertEquals(123L, repo.dao.allEntries().single().amount)
        assertEquals("备份测试", context.preferences.data.first()[stringPreferencesKey("nickname")])
        assertEquals(
            BudgetRules.decode(budgets),
            BudgetRules.decode(context.preferences.data.first()[BudgetRules.key]!!),
        )
    }

    @Test
    fun legacyBackupsKeepCurrentPersonalization() = runBlocking {
        context.preferences.edit {
            it[TagCatalog.key] = TagCatalog.encode(listOf(ManagedTag(categoryId = 1, name = "旧模板")))
        }
        val raw = repo.backup()
        val image = File(context.filesDir, "avatar.jpg").readBytes()
        repo.dao.clear()
        manager.restore(raw)
        assertNull(context.preferences.data.first()[TagCatalog.key])
        assertEquals(123L, repo.dao.allEntries().single().amount)
        assertEquals("备份测试", context.preferences.data.first()[stringPreferencesKey("nickname")])
        assertArrayEquals(image, File(context.filesDir, "avatar.jpg").readBytes())
        val old = JSONObject(raw).put("formatVersion", 1).put("currency", "CNY")
        val rows = old.getJSONArray("transactions")
        for (i in 0 until rows.length()) rows.getJSONObject(i).remove("currencyCode")
        repo.dao.clear()
        manager.restore(old.toString())
        assertEquals("CNY", repo.dao.allEntries().single().currencyCode)
        val versionThree = JSONObject(manager.export()).put("formatVersion", 3)
        versionThree.getJSONObject("personal").put("fontFamily", "mono").put("glass", false)
        manager.restore(versionThree.toString())
        assertEquals("备份测试", context.preferences.data.first()[stringPreferencesKey("nickname")])
        assertEquals("mono", context.preferences.data.first()[stringPreferencesKey("fontFamily")])
        assertNull(context.preferences.data.first()[booleanPreferencesKey("glass")])
    }

    @Test
    fun invalidInputPreservesDataAndInterruptedRestoreRecovers() = runBlocking {
        val raw = manager.export()
        val bad = JSONObject(raw)
        bad.getJSONObject("personal").put("fontSize", "invalid")
        assertTrue(runCatching { manager.restore(bad.toString()) }.isFailure)
        val badAvatar = JSONObject(raw)
        badAvatar.getJSONObject("personal").put("avatar", "!!!!")
        assertTrue(runCatching { manager.restore(badAvatar.toString()) }.isFailure)
        assertEquals(123L, repo.dao.allEntries().single().amount)
        File(context.filesDir, "restore-journal.json").writeText(raw)
        repo.dao.clear()
        File(context.filesDir, "avatar.jpg").delete()
        context.preferences.edit { it[stringPreferencesKey("nickname")] = "中断状态" }
        manager.export() // Access also recovers a journal left by an interrupted operation.
        assertEquals(123L, repo.dao.allEntries().single().amount)
        assertEquals("备份测试", context.preferences.data.first()[stringPreferencesKey("nickname")])
        assertTrue(File(context.filesDir, "avatar.jpg").exists())
        assertFalse(File(context.filesDir, "restore-journal.json").exists())
    }

    @Test
    fun categoryStatisticsSurviveCompleteRestoreAndLegacyCompleteBackupDefaults() = runBlocking {
        val category = repo.dao.allCategories().first { it.type == "EXPENSE" }
        repo.category(category.copy(excludeStats = true))
        val raw = manager.export()
        assertTrue(
            CompleteBackup.decode(raw).categories.single { it.id == category.id }.excludeStats
        )
        repo.category(category.copy(excludeStats = false))
        manager.restore(raw)
        assertTrue(repo.dao.allCategories().single { it.id == category.id }.excludeStats)
        assertEquals(1, repo.dao.allEntries().size)
        val legacy = JSONObject(raw).put("formatVersion", 11)
        val categories = legacy.getJSONArray("categories")
        for (i in 0 until categories.length()) categories.getJSONObject(i).remove("excludeStats")
        manager.restore(legacy.toString())
        assertTrue(repo.dao.allCategories().none { it.excludeStats })
    }

    @Test
    fun colorsSurviveCompleteOverwriteRestore() = runBlocking {
        val category = repo.dao.allCategories().first { it.type == "EXPENSE" }
        repo.category(category.copy(colorKey = "coral", excludeStats = true))
        val raw = manager.export()
        repo.category(category.copy(colorKey = "green", excludeStats = false))
        manager.restore(raw)
        val restored = repo.dao.allCategories().single { it.id == category.id }
        assertEquals("coral", restored.colorKey)
        assertTrue(restored.excludeStats)
        assertEquals(1, repo.dao.allEntries().size)
    }
}
