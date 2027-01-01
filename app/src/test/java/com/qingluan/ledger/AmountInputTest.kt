package com.qingluan.ledger

import org.junit.Assert.*
import org.junit.Test

class AmountInputTest {
    @Test
    fun keypadOperatorsRespectCurrencyPrecision() {
        assertEquals("10-", expressionAfterKey("10+", "-", false, 2))
        assertEquals("10+0.", expressionAfterKey("10+", ".", false, 2))
        assertNull(expressionAfterKey("10+1.23", "4", false, 2))
        assertEquals("8.50", calculateAmount("10-2+0.5", "CNY"))
    }

    @Test
    fun editAndReplace() {
        assertEquals("0.", amountAfterKey("123", ".", true, 2))
        assertEquals("12", amountAfterKey("123", "⌫", true, 2))
        assertEquals("4", amountAfterKey("123", "4", true, 0))
        assertNull(amountAfterKey("3", ".", false, 0))
        assertNull(amountAfterKey("1.2", ".", false, 2))
        assertNull(amountAfterKey("1.23", "4", false, 2))
        assertEquals("1.234", amountAfterKey("1.23", "4", false, 3))
        assertNull(amountAfterKey("1".repeat(22), "5", false, 2))
    }
}
