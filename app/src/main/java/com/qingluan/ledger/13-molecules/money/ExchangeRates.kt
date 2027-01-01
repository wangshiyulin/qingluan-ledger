package com.qingluan.ledger

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import okhttp3.*
import org.json.JSONArray

internal val autoRates = booleanPreferencesKey("autoRates")

internal data class ReferenceQuote(val ratio: BigDecimal, val date: LocalDate) {
    fun convert(amount: Long, from: String, to: String): Long? = runCatching {
        BigDecimal(Money.text(amount, from))
            .multiply(ratio)
            .movePointRight(Currencies.get(to).digits)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    }
        .getOrNull()

    fun unit() = ratio.round(java.math.MathContext(6)).stripTrailingZeros().toPlainString()
}

internal class ExchangeRates(json: String, val offline: Boolean = false) {
    private val values =
        buildMap<String, ReferenceQuote> {
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val code = item.getString("quote")
                if (item.getString("base") != "EUR" || !Currencies.contains(code) || code == "EUR")
                    continue
                val rate = item.getString("rate").toBigDecimal()
                if (rate.signum() > 0 && rate.scale() in -20..30)
                    put(code, ReferenceQuote(rate, LocalDate.parse(item.getString("date"))))
            }
            require(isNotEmpty())
            put("EUR", ReferenceQuote(BigDecimal.ONE, LocalDate.MAX))
        }

    fun quote(from: String, to: String): ReferenceQuote? {
        if (from == to) return null
        val a = values[from] ?: return null
        val b = values[to] ?: return null
        return ReferenceQuote(
            b.ratio.divide(a.ratio, java.math.MathContext.DECIMAL128),
            minOf(a.date, b.date),
        )
    }
}

private val ratesClient by lazy {
    OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).followRedirects(false).build()
}

internal fun fetchRates(context: Context, force: Boolean): ExchangeRates? {
    val cache = context.getSharedPreferences("daily_quotes", Context.MODE_PRIVATE)
    val today = LocalDate.now().toString()
    val old = cache.getString("rates", null)
    fun cached(offline: Boolean) = old?.let {
        runCatching { ExchangeRates(it, offline) }.getOrNull()
    }
    if (!force && today == cache.getString("day", null))
        cached(false)?.let {
            return it
        }
    return runCatching {
        val request = Request.Builder().url("https://api.frankfurter.dev/v2/rates").build()
        ratesClient.newCall(request).execute().use {
            check(it.isSuccessful)
            val raw = requireNotNull(it.body).string()
            val table = ExchangeRates(raw)
            cache.edit().putString("day", today).putString("rates", raw).apply()
            table
        }
    }
        .getOrElse { cached(true) }
}
