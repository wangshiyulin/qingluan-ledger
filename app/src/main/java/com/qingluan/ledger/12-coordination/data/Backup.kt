package com.qingluan.ledger

import androidx.datastore.preferences.core.*
import androidx.room.*
import kotlinx.coroutines.flow.*
import org.json.*

object Backup {
    fun read(input: java.io.InputStream): String {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            require(out.size() + n <= backupByteLimit) { "备份超过64MB限制" }
            out.write(buffer, 0, n)
        }
        return out.toString("UTF-8")
    }

    private fun number(o: JSONObject, k: String): Long {
        val v = o.get(k)
        require(v is Number)
        return java.math.BigDecimal(v.toString()).longValueExact()
    }

    fun encode(cs: List<Category>, es: List<Entry>): String =
        JSONObject()
            .put("formatVersion", 4)
            .put("currency", "MULTI")
            .put(
                "categories",
                JSONArray().apply {
                    cs.forEach {
                        put(
                            JSONObject()
                                .put("id", it.id)
                                .put("name", it.name)
                                .put("type", it.type)
                                .put("iconKey", it.iconKey)
                                .put("sortOrder", it.sortOrder)
                                .put("isDefault", it.isDefault)
                                .put("excludeStats", it.excludeStats)
                                .put("colorKey", it.colorKey)
                        )
                    }
                },
            )
            .put(
                "transactions",
                JSONArray().apply {
                    es.forEach {
                        put(
                            JSONObject()
                                .put("id", it.id)
                                .put("type", it.type)
                                .put("amount", it.amount)
                                .put("categoryId", it.categoryId)
                                .put("occurredAt", it.occurredAt)
                                .put("note", it.note)
                                .put("createdAt", it.createdAt)
                                .put("updatedAt", it.updatedAt)
                                .put("currencyCode", it.currencyCode)
                                .put("tags", it.tags)
                                .put("receipt", it.receipt)
                                .put("syncId", it.syncId)
                                .put("accountId", it.accountId)
                        )
                    }
                },
            )
            .toString(2)

    fun decode(raw: String): Pair<List<Category>, List<Entry>> =
        decodeLedger(raw, allowPartialCategories = false)

    internal fun decodeLedger(
        raw: String,
        allowPartialCategories: Boolean,
    ): Pair<List<Category>, List<Entry>> {
        val j = JSONObject(raw)
        val version = number(j, "formatVersion")
        require(
            (version == 1L && j.getString("currency") == "CNY") ||
                (version in 2L..4L && j.getString("currency") == "MULTI")
        ) {
            "不支持的备份版本或币种"
        }
        val ca = j.getJSONArray("categories")
        val ea = j.getJSONArray("transactions")
        require(ca.length() <= 5000 && ea.length() <= 100000) { "备份记录数超过限制" }
        val cs =
            (0 until ca.length()).map {
                val c = ca.getJSONObject(it)
                Category(
                    number(c, "id"),
                    c.getString("name"),
                    c.getString("type"),
                    c.getString("iconKey"),
                    Math.toIntExact(number(c, "sortOrder")),
                    c.getBoolean("isDefault"),
                    if (c.has("excludeStats")) {
                        val value = c.get("excludeStats")
                        require(value is Boolean) { "分类统计设置无效" }
                        value
                    } else false,
                    if (c.has("colorKey")) {
                        val value = c.get("colorKey")
                        require(value is String && value in CategoryColorKeys.labels) { "分类颜色无效" }
                        value
                    } else "auto",
                )
            }
        val es =
            (0 until ea.length()).map {
                val e = ea.getJSONObject(it)
                Entry(
                    number(e, "id"),
                    e.getString("type"),
                    number(e, "amount"),
                    number(e, "categoryId"),
                    number(e, "occurredAt"),
                    e.getString("note"),
                    number(e, "createdAt"),
                    number(e, "updatedAt"),
                    if (version == 1L) "CNY" else e.getString("currencyCode"),
                    e.optString("tags", ""),
                    e.optString("receipt", ""),
                    readSyncId(e),
                    e.optString("accountId").ifBlank { null },
                )
            }
        require(
            cs.map { it.id }.distinct().size == cs.size &&
                es.map { it.id }.distinct().size == es.size
        )
        if (!allowPartialCategories)
            require(listOf("INCOME", "EXPENSE").all { t -> cs.any { it.type == t } })
        require(
            cs.all {
                it.id > 0 &&
                    it.name.isNotBlank() &&
                    it.type in listOf("INCOME", "EXPENSE") &&
                    it.iconKey in CategoryIcons.labels.keys &&
                    (!it.excludeStats || it.type == "EXPENSE") &&
                    it.colorKey in CategoryColorKeys.labels
            }
        )
        val categoriesById = cs.associateBy { it.id }
        require(
            es.all { e ->
                e.id > 0 &&
                    e.amount > 0 &&
                    Currencies.contains(e.currencyCode) &&
                    categoriesById[e.categoryId]?.type == e.type
            }
        )
        es.forEach { validateBillExtras(it.tags, it.receipt) }
        es.groupBy { it.currencyCode }.values.forEach { totals(it) }
        return cs to es
    }
}
