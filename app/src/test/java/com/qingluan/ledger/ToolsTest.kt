package com.qingluan.ledger

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ToolsTest {
    @Test
    fun fullBackupAndRules() {
        val tools =
            LedgerTools(
                listOf(BillTemplate("停车", "EXPENSE", "交通", "CNY", 0, "车库", "", "")),
                listOf(MatchRule("店", "EXPENSE", "购物"), MatchRule("Cafe店", "EXPENSE", "餐饮")),
                setOf("a"),
                listOf(Goal("1", "旅行", "CNY", 10000, LocalDate.now(), 500, "")),
                listOf(Renewal("2", "Claude", "2026-12-31")),
            )
        assertEquals("餐饮", tools.match("cafe店早餐", "EXPENSE"))
        assertNull(tools.match("cafe店早餐", "INCOME"))
        val raw =
            CompleteBackup.encode(
                listOf(Category(1, "交通", "EXPENSE"), Category(2, "工资", "INCOME")),
                emptyList(),
                PersonalBackup(tools = tools.encode()),
            )
        assertEquals(tools, LedgerTools.decode(CompleteBackup.decode(raw).personal!!.tools))
    }

    @Test
    fun monthEndsAndPaused() {
        val rule = RecurringBill(name = "影院", amount = 123, categoryId = 1, nextDate = "2024-01-31")
        val start = LocalDate.parse("2028-02-01")
        assertEquals(
            listOf("2028-02-29", "2028-03-31"),
            renewalDates(rule, start, start.plusMonths(2)).map { it.toString() },
        )
        assertEquals(12, renewalDates(rule, start, start.plusYears(1)).size)
        assertTrue(renewalDates(rule.copy(enabled = false), start, start.plusYears(1)).isEmpty())
    }

    @Test
    fun onlyReviewSameCurrencyAndType() {
        val a = Entry(amount = 123, categoryId = 1, occurredAt = 1000)
        val b = Entry(amount = 123, categoryId = 2, occurredAt = 301000)
        val rows =
            listOf(
                a,
                b,
                b.copy(type = "INCOME"),
                b.copy(currencyCode = "USD"),
                b.copy(occurredAt = 601001),
            )
        val key = duplicatePairs(rows, emptySet()).single().key
        assertTrue(duplicatePairs(rows.reversed(), setOf(key)).isEmpty())
    }

    @Test
    fun serviceIdentities() {
        assertEquals(services.size, services.distinctBy { it.name }.size)
        services.forEach {
            assertNotNull(org.robolectric.RuntimeEnvironment.getApplication().getDrawable(it.icon))
        }
    }
}
