package com.qingluan.ledger

import androidx.room.*
import java.math.BigDecimal

object Money {
    fun parse(s: String, currencyCode: String = "CNY"): Long? =
        try {
            val digits = Currencies.get(currencyCode).digits
            val pattern = if (digits == 0) "[0-9]+" else "[0-9]+(\\.[0-9]{0,$digits})?"
            if (!s.matches(Regex(pattern))) null
            else BigDecimal(s).movePointRight(digits).longValueExact().takeIf { it > 0 }
        } catch (_: Exception) {
            null
        }

    fun text(amount: Long, currencyCode: String = "CNY"): String =
        BigDecimal.valueOf(amount, Currencies.get(currencyCode).digits).toPlainString()
}
