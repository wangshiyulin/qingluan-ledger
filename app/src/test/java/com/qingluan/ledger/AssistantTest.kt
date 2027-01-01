package com.qingluan.ledger

import org.junit.Assert.*
import org.junit.Test

class AssistantTest {
    @Test
    fun noteClassification() {
        val cats = listOf(Category(1, "餐饮", "EXPENSE"), Category(2, "交通", "EXPENSE"))
        assertEquals(2L, recommendCategory("下班坐地铁", emptyList(), cats))
        val trip = Entry(amount = 100, categoryId = 2, note = "地铁通勤")
        assertEquals(2L, recommendCategory("地铁通勤 12月", listOf(trip), cats))
        assertNull(recommendCategory("地铁通勤", listOf(trip, trip.copy(categoryId = 1)), cats))
        assertNull(recommendCategory("地铁通勤", listOf(trip), cats.take(1)))
        assertEquals(1L, recommendCategory("公司餐饮", emptyList(), cats))
    }
}
