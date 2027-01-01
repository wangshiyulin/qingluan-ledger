package com.qingluan.ledger

import java.time.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlanningTest {
    private val today = LocalDate.of(2027, 3, 3)
    private val account =
        Movement(currency = "CNY", kind = "account", name = "卡", accountType = "信用卡", amount = -10000L)
    private val cycle = CardCycle(account.uid, 31, 15, 2000L)

    private fun post(amount: Long) =
        Posting(
            account.uid,
            amount,
            today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            "转账",
        )

    @Test
    fun shortMonthAndRepayment() {
        val s = cardStatus(account, cycle, today, listOf(post(1500), post(-800)))
        assertEquals(today.minusDays(3), s.cutoff)
        assertEquals(today.withDayOfMonth(15), s.due)
        assertEquals(8500.toBigInteger(), s.unpaid)
        assertEquals(500.toBigInteger(), s.minimum)
        assertEquals(800.toBigInteger(), s.pending)
    }

    @Test
    fun auditDetectsChanges() {
        val p = post(1500)
        val saved = Audit(account.uid, today, -8500, setOf(p.auditKey()), account.amount)
        assertFalse(saved.review(account, listOf(p)))
        assertTrue(saved.review(account, listOf(post(1499))))
        assertTrue(saved.review(account, emptyList()))
        assertTrue(saved.review(account.copy(amount = -9000), listOf(p)))
    }

    @Test
    fun forecastByCurrency() {
        val income =
            RecurringBill(
                name = "工资",
                categoryId = 2,
                type = "INCOME",
                amount = 15000,
                nextDate = today.plusDays(1).toString(),
            )
        val events =
            plannedFlows(
                today,
                20,
                "CNY",
                listOf(income, income.copy(currencyCode = "USD")),
                emptyList(),
                listOf(account),
                listOf(cycle),
                emptyList(),
            )
        val days = cashProjection(0.toBigInteger(), events, today, 20)
        assertEquals(2, events.size)
        assertEquals(15000.toBigInteger(), days[1].closing)
        assertEquals(5000.toBigInteger(), days.last().closing)
    }

    @Test
    fun planningRoundTrip() {
        val total = PositionTotal(debt = 10000.toBigInteger())
        val plan =
            Planning(
                listOf(cycle),
                listOf(CashPlan("CNY", setOf(account.uid), 100, 200)),
                listOf(Audit(account.uid, today, -10000, emptySet(), -10000)),
                listOf(Worth(today, "CNY", total, null, listOf("USD"), mapOf("CNY" to total))),
            )
        assertEquals(plan, Planning.decode(plan.encode()))
        assertTrue(
            runCatching {
                    Planning.decode(plan.copy(cards = listOf(cycle.copy(close = 0))).encode())
                }
                .isFailure
        )
    }
}
