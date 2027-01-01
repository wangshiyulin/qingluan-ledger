package com.qingluan.ledger

import android.content.Intent
import androidx.datastore.preferences.core.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FlowFeaturesTest {
    @Test
    fun quote() {
        val rates =
            ExchangeRates(
                """[{"quote":"USD","date":"2026-10-02","base":"EUR","rate":1.2},{"quote":"CNY","date":"2026-10-01","base":"EUR","rate":8.4},{"quote":"JPY","date":"2026-10-02","base":"EUR","rate":180}]"""
            )
        val quote = requireNotNull(rates.quote("USD", "CNY"))
        assertEquals("2026-10-01", quote.date.toString())
        assertEquals(700L, quote.convert(100L, "USD", "CNY"))
        assertEquals(2L, rates.quote("USD", "JPY")?.convert(1, "USD", "JPY"))
        assertEquals(120L, rates.quote("EUR", "USD")?.convert(100, "EUR", "USD"))
        assertNull(quote.convert(Long.MAX_VALUE, "USD", "CNY"))
        assertNull(rates.quote("GBP", "USD"))
    }

    @Test
    fun privacyAndRouting() {
        val p = mutablePreferencesOf()
        assertFalse(widgetMayShow(p, false))
        p[widgetAmounts] = true
        assertTrue(widgetMayShow(p, false))
        assertFalse(widgetMayShow(p, true))
        p[booleanPreferencesKey("appLock")] = true
        assertFalse(widgetMayShow(p, false))
        p[booleanPreferencesKey("appLock")] = false
        p[stringPreferencesKey("experience")] = """{"hideAmounts":true}"""
        assertFalse(widgetMayShow(p, false))
        assertEquals("INCOME", widgetRequest(Intent("com.qingluan.ledger.widget.INCOME")))
        assertNull(widgetRequest(Intent(DesktopEntry.incomeAction)))
    }
}
