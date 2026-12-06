package com.qingluan.ledger

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StatisticsCategoriesTest {
    private val cats =
        listOf(
            Category(1, "还款", "EXPENSE", excludeStats = true),
            Category(2, "工资", "INCOME"),
        )
    private val rows =
        listOf(
            Entry(id = 1, amount = 300, categoryId = 1),
            Entry(id = 2, type = "INCOME", amount = 1000, categoryId = 2),
            Entry(id = 3, amount = 200, categoryId = 99),
        )

    @Test
    fun categorySwitchChangesHistoricalAmountsButRetainsBillsAndDays() {
        assertEquals(listOf(rows[1], rows[2]), statisticsEntries(rows, cats))
        assertEquals(Totals(1000, 200), totals(rows, cats))
        assertEquals(Totals(1000, 500), totals(rows, cats.map { it.copy(excludeStats = false) }))
        assertEquals(Totals(1000, 500), totals(rows))
        val profile = profileStats(rows, cats)
        assertEquals(rows.size, profile.count)
        assertEquals(rows.map { it.date() }.distinct().size, profile.days)
        assertEquals(800L, profile.balances.getValue("CNY"))
    }

    @Test
    fun issueRepaymentAmountsAreExcludedOnceWithoutDeletingHistory() {
        val categories =
            listOf(Category(1, "还款", "EXPENSE", excludeStats = true), Category(2, "消费", "EXPENSE"))
        val fixture =
            listOf(
                Entry(id = 1, amount = 16968400, categoryId = 1),
                Entry(id = 2, amount = 27343000, categoryId = 2),
            )
        assertEquals(44311400L, totals(fixture).expense)
        assertEquals(27343000L, totals(fixture, categories).expense)
        assertEquals(2, fixture.size)
    }

    @Test
    fun incomeIsNeverFilteredEvenWithMalformedCategoryOrSharedId() {
        val income = rows[1].copy(categoryId = 1)
        assertEquals(listOf(income), statisticsEntries(listOf(income), cats))
        assertEquals(
            listOf(rows[1]),
            statisticsEntries(listOf(rows[1]), listOf(cats[1].copy(excludeStats = true))),
        )
    }

    @Test
    fun backupRoundTripsFlagAndOldVersionsDefaultToFalse() {
        val raw = Backup.encode(cats, emptyList())
        assertEquals(cats, Backup.decode(raw).first)
        assertEquals(cats, CompleteBackup.decode(raw).categories)
        for (version in 1..2) {
            val old = JSONObject(raw).put("formatVersion", version)
            if (version == 1) old.put("currency", "CNY")
            val categories = old.getJSONArray("categories")
            for (i in 0 until categories.length()) categories
                .getJSONObject(i)
                .remove("excludeStats")
            assertTrue(CompleteBackup.decode(old.toString()).categories.none { it.excludeStats })
        }
    }

    @Test
    fun backupRejectsNonBooleanAndIncomeExclusions() {
        for (invalid in listOf<Any>("true", 1, JSONObject.NULL)) {
            val raw = JSONObject(Backup.encode(cats, emptyList()))
            raw.getJSONArray("categories").getJSONObject(0).put("excludeStats", invalid)
            assertTrue(runCatching { Backup.decode(raw.toString()) }.isFailure)
        }
        val invalid = cats.map { if (it.type == "INCOME") it.copy(excludeStats = true) else it }
        assertTrue(runCatching { Backup.decode(Backup.encode(invalid, emptyList())) }.isFailure)
    }
}
