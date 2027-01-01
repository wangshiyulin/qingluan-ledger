package com.qingluan.ledger

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WalletOverviewTest {
    @Test
    fun convertedTotalsSeparateDebtsMissingQuotesAndDigitalBalances() {
        val rate =
            ExchangeRates(
                """[{"base":"EUR","quote":"CNY","rate":7.8,"date":"2026-01-09"},{"base":"EUR","quote":"JPY","rate":156,"date":"2026-01-08"}]"""
            )
        val positions =
            mapOf(
                "CNY" to PositionTotal(1000.toBigInteger(), 500.toBigInteger()),
                "JPY" to PositionTotal(100.toBigInteger(), 40.toBigInteger()),
                "BTC" to PositionTotal(999.toBigInteger()),
                "USD" to PositionTotal(500.toBigInteger()),
            )
        val result = estimateWallet(positions, "CNY", rate)
        assertEquals("2026-01-08", result.date.toString())
        assertEquals(listOf("BTC", "USD"), result.missing)
        assertEquals(1500.toBigInteger(), result.total.assets)
        assertEquals(700.toBigInteger(), result.total.debt)
        assertEquals(800.toBigInteger(), result.total.net)
        assertEquals(500.toBigInteger(), estimateWallet(positions, "CNY", null).total.net)
    }

    @Test
    fun loanRepaymentsAndLinkedGoalUseCurrentBalance() {
        val account = Movement(kind = "account", currency = "CNY", amount = 1000L)
        val loan = Movement(kind = "borrow", currency = "CNY", amount = 1000L)
        val old = Movement(kind = "lend", currency = "USD", amount = 1000L)
        val balances = mapOf(account.uid to 3200L)
        val grouped =
            walletPositions(
                listOf(account),
                balances,
                listOf(loan, old),
                mapOf(loan.uid to 600L, old.uid to 0L),
                "CNY",
            )
        assertEquals("CNY", grouped.keys.single())
        assertEquals(2600.toBigInteger(), grouped.getValue("CNY").net)
        val goal = Goal("1", "旅行", "CNY", 5000, java.time.LocalDate.now(), 0, account.uid)
        assertEquals(3200L, goal.progressAmount(listOf(account), balances))
        assertNull(goal.progressAmount(emptyList(), balances))
    }

    @Test
    fun iconGroupsHaveRealUniqueResources() {
        assertEquals(brandGroups.values.sumOf { it.size }, banks.size)
        assertTrue(banks.keys.containsAll(listOf("币安 Binance", "欧易 OKX", "盈透证券 IBKR", "中信证券")))
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        banks.values.forEach { assertNotNull(app.getDrawable(it)) }
    }

    @Test
    fun budgetByCurrencyAndCategoryExcludesIncome() {
        val expense = Entry(amount = 1500, categoryId = 3)
        val usage =
            budgetUsage(
                listOf(
                    expense,
                    expense.copy(categoryId = 4),
                    expense.copy(currencyCode = "USD"),
                    expense.copy(type = "INCOME"),
                )
            )
        assertEquals(3000L, usage["CNY" to 0L])
        assertEquals(1500L, usage["CNY" to 3L])
        assertEquals(1500L, usage["USD" to 0L])
    }
}
