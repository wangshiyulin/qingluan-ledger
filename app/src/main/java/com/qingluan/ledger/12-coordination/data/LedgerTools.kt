package com.qingluan.ledger

import androidx.datastore.preferences.core.*
import java.time.*
import org.json.*

internal data class BillTemplate(
    val title: String,
    val type: String,
    val category: String,
    val code: String,
    val amount: Long,
    val note: String,
    val tags: String,
    val account: String,
)

internal data class MatchRule(val keyword: String, val type: String, val category: String)

internal data class Goal(
    val id: String,
    val title: String,
    val code: String,
    val target: Long,
    val deadline: LocalDate,
    val saved: Long,
    val account: String,
)

internal data class Renewal(val id: String, val brand: String, val trial: String)

internal val toolKey = stringPreferencesKey("ledgerTools")

internal data class LedgerTools(
    val templates: List<BillTemplate> = emptyList(),
    val rules: List<MatchRule> = emptyList(),
    val kept: Set<String> = emptySet(),
    val goals: List<Goal> = emptyList(),
    val renewals: List<Renewal> = emptyList(),
) {
    fun match(note: String, type: String): String? =
        rules
            .asSequence()
            .filter { it.type == type && note.contains(it.keyword, true) }
            .maxByOrNull { it.keyword.length }
            ?.category

    fun encode(): String {
        require(
            templates.size <= 100 && rules.size <= 200 && goals.size <= 100 && renewals.size <= 1000
        ) {
            "已达到条目上限"
        }
        // Compact arrays keep user-defined metadata independent from the Room schema.
        val json = JSONObject()
        fun <T> put(key: String, rows: List<T>, fields: (T) -> List<Any>) {
            json.put(key, JSONArray().apply { rows.forEach { put(JSONArray(fields(it))) } })
        }
        put("templates", templates) {
            listOf(it.title, it.type, it.category, it.code, it.amount, it.note, it.tags, it.account)
        }
        put("rules", rules) { listOf(it.keyword, it.type, it.category) }
        put("goals", goals) {
            listOf(
                it.id,
                it.title,
                it.code,
                it.target,
                it.deadline.toString(),
                it.saved,
                it.account,
            )
        }
        put("renewals", renewals) { listOf(it.id, it.brand, it.trial) }
        json.put("kept", JSONArray(kept.toList().takeLast(1000)))
        return json.toString().also { require(it.length <= 800000) { "工具数据过大" } }
    }

    companion object {
        fun decode(raw: String?): LedgerTools {
            if (raw == null || raw == "{}") return LedgerTools()
            require(raw.length <= 800000)
            val json = JSONObject(raw)
            fun <T> read(key: String, parse: (JSONArray) -> T): List<T> {
                val a = json.getJSONArray(key)
                return List(a.length()) { parse(a.getJSONArray(it)) }
            }
            val kept = json.getJSONArray("kept")
            return LedgerTools(
                    read("templates") { a ->
                        BillTemplate(
                                a.getString(0),
                                a.getString(1),
                                a.getString(2),
                                a.getString(3),
                                a.getLong(4),
                                a.getString(5),
                                a.getString(6),
                                a.getString(7),
                            )
                            .also {
                                require(
                                    it.title.isNotBlank() &&
                                        it.type in listOf("INCOME", "EXPENSE") &&
                                        Currencies.contains(it.code) &&
                                        it.amount >= 0 &&
                                        it.note.length <= 1000
                                )
                            }
                    },
                    read("rules") { a ->
                        MatchRule(a.getString(0), a.getString(1), a.getString(2)).also {
                            require(
                                it.keyword.isNotBlank() && it.type in listOf("INCOME", "EXPENSE")
                            )
                        }
                    },
                    List(kept.length()) { kept.getString(it) }.toSet(),
                    read("goals") { a ->
                        Goal(
                                a.getString(0),
                                a.getString(1),
                                a.getString(2),
                                a.getLong(3),
                                LocalDate.parse(a.getString(4)),
                                a.getLong(5),
                                a.getString(6),
                            )
                            .also {
                                require(
                                    it.target > 0 && it.saved >= 0 && Currencies.contains(it.code)
                                )
                            }
                    },
                    read("renewals") { a ->
                        Renewal(a.getString(0), a.getString(1), a.getString(2)).also {
                            if (it.trial.isNotEmpty()) LocalDate.parse(it.trial)
                        }
                    },
                )
                .also {
                    require(
                        it.rules.size <= 200 &&
                            it.templates.size <= 100 &&
                            it.goals.size <= 100 &&
                            it.renewals.size <= 1000 &&
                            it.kept.size <= 1000
                    )
                }
        }
    }
}

internal data class DuplicatePair(val first: Entry, val second: Entry, val key: String)

internal fun duplicatePairs(rows: List<Entry>, kept: Set<String>): List<DuplicatePair> {
    val last = mutableMapOf<Triple<String, String, Long>, Entry>()
    val result = mutableListOf<DuplicatePair>()
    for (row in
        rows.sortedWith(compareByDescending<Entry> { it.occurredAt }.thenBy { entrySyncId(it) })) {
        val next = last.put(Triple(row.type, row.currencyCode, row.amount), row) ?: continue
        if (next.occurredAt - row.occurredAt > 300000L) continue
        val key =
            entrySyncId(row) +
                ":" +
                entrySyncId(next) +
                ":" +
                row.occurredAt +
                ":" +
                next.occurredAt +
                ":" +
                row.amount
        if (key !in kept) result.add(DuplicatePair(row, next, key))
    }
    return result
}

internal fun renewalDates(rule: RecurringBill, start: LocalDate, end: LocalDate): List<LocalDate> {
    if (!rule.enabled || rule.type != "EXPENSE") return emptyList()
    return scheduledDates(rule, start, end)
}

internal fun scheduledDates(
    rule: RecurringBill,
    start: LocalDate,
    end: LocalDate,
): List<LocalDate> {
    if (!rule.enabled) return emptyList()
    var date = LocalDate.parse(rule.nextDate)
    if (date >= end) return emptyList()
    if (date < start) {
        val unit =
            when (rule.frequency) {
                "DAY" -> java.time.temporal.ChronoUnit.DAYS
                "WEEK" -> java.time.temporal.ChronoUnit.WEEKS
                "MONTH" -> java.time.temporal.ChronoUnit.MONTHS
                else -> java.time.temporal.ChronoUnit.YEARS
            }
        val skip = unit.between(date, start) / rule.interval
        if (skip > 0) date = date.plus((skip - 1) * rule.interval, unit)
    }
    val result = mutableListOf<LocalDate>()
    while (date < end) {
        if (date >= start) result.add(date)
        if (date.year >= 2200 && rule.frequency == "YEAR") break
        date =
            runCatching { nextRecurringDate(rule.copy(nextDate = date.toString())) }.getOrNull()
                ?: break
    }
    return result
}
