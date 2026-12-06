package com.qingluan.ledger

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StatisticsPagesTest {
    private val repayment = Category(1, "还款", "EXPENSE", excludeStats = true)
    private val food = Category(2, "餐饮", "EXPENSE")
    private val salary = Category(3, "工资", "INCOME", excludeStats = true)
    private val categories = listOf(repayment, food, salary)

    private fun bill(id: Long, day: Int, amount: Long, category: Category) =
        Entry(
            id = id,
            type = category.type,
            amount = amount,
            categoryId = category.id,
            occurredAt =
                LocalDate.of(2026, 1, day).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            tags = "生活、生活",
        )

    @Test
    fun annualAmountsExcludeRepaymentWhileCountsAndRecordedDaysRemainReal() {
        val spending = bill(1, 2, 1200, food)
        val excluded = bill(2, 3, 90000, repayment)
        val income = bill(3, 4, 100000, salary)
        val report =
            annualReport(
                listOf(spending, excluded, income),
                2026,
                "CNY",
                ZoneOffset.UTC,
                categories,
            )

        assertEquals(Totals(100000, 1200), report.total)
        assertEquals(3, report.count)
        assertEquals(3, report.days)
        assertEquals(AnnualMonth(1, 100000, 1200), report.months.first())
        assertEquals(listOf(2L to 1200L), report.categories)
        assertEquals(listOf(spending), report.largest)
    }

    @Test
    fun allExcludedYearStillHasRealHistoryAndZeroFinancialStatistics() {
        val rows = listOf(bill(1, 2, 90000, repayment))
        val report = annualReport(rows, 2026, "CNY", ZoneOffset.UTC, categories)
        assertEquals(Totals(0, 0), report.total)
        assertEquals(1, report.count)
        assertEquals(1, report.days)
        assertNull(report.peakMonth)
        assertTrue(report.categories.isEmpty())
        assertTrue(report.largest.isEmpty())
        assertEquals(90000L, annualReport(rows, 2026, "CNY", ZoneOffset.UTC).total.expense)
    }

    @Test
    fun tagAmountsFollowCategorySettingsWithoutLosingBillCountsOrHistoricalTags() {
        val rows =
            listOf(
                bill(1, 2, 1200, food),
                bill(2, 3, 90000, repayment).copy(tags = "生活、还款"),
            )
        assertEquals(
            listOf(TagTotal("生活", 2, 1200), TagTotal("还款", 1, 0)),
            tagTotals(rows, categories),
        )
        assertEquals(91200L, tagTotals(rows).first().amount)
        val enabled = categories.map { it.copy(excludeStats = false) }
        assertEquals(91200L, tagTotals(rows, enabled).first().amount)
    }
}
