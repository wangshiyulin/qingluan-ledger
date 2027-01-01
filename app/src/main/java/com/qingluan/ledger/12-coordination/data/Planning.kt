package com.qingluan.ledger

import android.content.Context
import androidx.datastore.preferences.core.*
import java.time.*
import org.json.*

internal val planKey = stringPreferencesKey("financePlan131")

internal data class CardCycle(val account: String, val close: Int, val due: Int, val minimum: Long)

internal data class CashPlan(
    val code: String,
    val accounts: Set<String>,
    val reserved: Long,
    val essentials: Long,
)

internal data class Audit(
    val account: String,
    val day: LocalDate,
    val bank: Long,
    val checked: Set<String>,
    val opening: Long,
)

internal data class Worth(
    val day: LocalDate,
    val code: String,
    val total: PositionTotal,
    val quoteDay: LocalDate?,
    val missing: List<String>,
    val original: Map<String, PositionTotal>,
)

internal data class Planning(
    val cards: List<CardCycle> = emptyList(),
    val liquidity: List<CashPlan> = emptyList(),
    val audits: List<Audit> = emptyList(),
    val history: List<Worth> = emptyList(),
) {
    fun encode(): String {
        fun values(rows: List<List<Any>>) =
            JSONArray().apply { rows.forEach { put(JSONArray(it)) } }
        val data =
            JSONObject()
                .put(
                    "cards",
                    values(cards.map { listOf(it.account, it.close, it.due, it.minimum) }),
                )
                .put(
                    "cash",
                    values(
                        liquidity.map {
                            listOf(
                                it.code,
                                JSONArray(it.accounts.toList()),
                                it.reserved,
                                it.essentials,
                            )
                        }
                    ),
                )
                .put(
                    "audits",
                    values(
                        audits.map {
                            listOf(
                                it.account,
                                it.day.toString(),
                                it.bank,
                                JSONArray(it.checked.toList()),
                                it.opening,
                            )
                        }
                    ),
                )
                .put(
                    "worth",
                    values(
                        history.map { day ->
                            listOf(
                                day.day.toString(),
                                day.code,
                                day.total.assets.toString(),
                                day.total.debt.toString(),
                                day.quoteDay?.toString().orEmpty(),
                                JSONArray(day.missing),
                                values(
                                    day.original.map { (k, p) ->
                                        listOf(k, p.assets.toString(), p.debt.toString())
                                    }
                                ),
                            )
                        }
                    ),
                )
        return data.toString().also { require(it.length <= 3000000) { "资金管理数据已满，请清理旧对账记录" } }
    }

    companion object {
        fun decode(raw: String?): Planning {
            if (raw == null || raw == "{}") return Planning()
            require(raw.length <= 3000000)
            val o = JSONObject(raw)
            fun <T> JSONArray.rows(block: (JSONArray) -> T) =
                List(length()) { block(getJSONArray(it)) }
            fun JSONArray.strings() = List(length()) { getString(it) }
            fun JSONArray.code(i: Int) = getString(i).also { require(Currencies.contains(it)) }
            fun JSONArray.amount(i: Int) = getLong(i).also { require(it >= 0) }
            fun JSONArray.position(i: Int): PositionTotal {
                fun big(j: Int) =
                    getString(j)
                        .also { require(it.length <= 80) }
                        .toBigInteger()
                        .also { require(it.signum() >= 0) }
                return PositionTotal(big(i), big(i + 1))
            }
            return Planning(
                o.getJSONArray("cards").rows { a ->
                    CardCycle(a.getString(0), a.getInt(1), a.getInt(2), a.amount(3)).also {
                        require(it.close in 1..31 && it.due in 1..31)
                    }
                },
                o.getJSONArray("cash").rows { a ->
                    CashPlan(
                        a.code(0),
                        a.getJSONArray(1).strings().toSet(),
                        a.amount(2),
                        a.amount(3),
                    )
                },
                o.getJSONArray("audits").rows { a ->
                    Audit(
                        a.getString(0),
                        LocalDate.parse(a.getString(1)),
                        a.getLong(2),
                        a.getJSONArray(3).strings().toSet(),
                        a.getLong(4),
                    )
                },
                o.getJSONArray("worth").rows { a ->
                    Worth(
                        LocalDate.parse(a.getString(0)),
                        a.code(1),
                        a.position(2),
                        a.getString(4).takeIf { it.isNotBlank() }?.let(LocalDate::parse),
                        a.getJSONArray(5).strings(),
                        a.getJSONArray(6).rows { it.code(0) to it.position(1) }.toMap(),
                    )
                },
            )
        }
    }
}

internal suspend fun Context.writePlanning(update: (Planning) -> Planning) {
    preferences.edit { p -> p[planKey] = update(Planning.decode(p[planKey])).encode() }
}
