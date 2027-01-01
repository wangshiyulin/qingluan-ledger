package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.datastore.preferences.core.*
import java.math.BigDecimal
import java.time.LocalDate
import org.json.*

data class BillSearch(
    val keyword: String = "",
    val type: String = "all",
    val categoryId: Long = 0,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    val currency: String = "all",
    val minimum: String = "",
    val maximum: String = "",
    val receipt: String = "any",
    val tagNames: List<String> = emptyList(),
    val tagMode: String = "any",
) {
    fun validate() {
        require(
            keyword.length <= 200 && type in listOf("all", "INCOME", "EXPENSE") && categoryId >= 0
        ) {
            "搜索条件无效"
        }
        require(from == null || to == null || !from.isAfter(to)) { "开始日期不能晚于结束日期" }
        require(currency == "all" || Currencies.contains(currency)) { "币种无效" }
        require(receipt in listOf("any", "yes", "no")) { "票据条件无效" }
        require(tagMode in listOf("any", "all")) { "标签匹配方式无效" }
        require(
            tagNames.size <= 30 &&
                tagNames.distinct().size == tagNames.size &&
                tagNames.all { name ->
                    name == name.trim() &&
                        name.length in 1..300 &&
                        name.none { it.isISOControl() || it in ",，、;；" }
                }
        ) {
            "标签筛选无效"
        }
        listOf(minimum, maximum).forEach {
            require(it.isEmpty() || it.matches(Regex("[0-9]{1,18}(\\.[0-9]{1,8})?"))) { "金额格式无效" }
        }
        require(
            minimum.isEmpty() || maximum.isEmpty() || BigDecimal(minimum) <= BigDecimal(maximum)
        ) {
            "最小金额不能大于最大金额"
        }
    }

    fun predicate(categories: Map<Long, Category> = emptyMap()): (Entry) -> Boolean {
        val min = minimum.takeIf { it.isNotEmpty() }?.let(::BigDecimal)
        val max = maximum.takeIf { it.isNotEmpty() }?.let(::BigDecimal)
        return { entry ->
            val priceMatches =
                if (min == null && max == null) true
                else {
                    val amount =
                        BigDecimal.valueOf(entry.amount, Currencies.get(entry.currencyCode).digits)
                    (min == null || amount >= min) && (max == null || amount <= max)
                }
            val entryTags = TagCatalog.names(entry.tags).toSet()
            val tagsMatch =
                tagNames.isEmpty() ||
                    if (tagMode == "all") tagNames.all { it in entryTags }
                    else tagNames.any { it in entryTags }
            (type == "all" || entry.type == type) &&
                priceMatches &&
                tagsMatch &&
                (from == null || !entry.date().isBefore(from)) &&
                (to == null || !entry.date().isAfter(to)) &&
                (categoryId == 0L || entry.categoryId == categoryId) &&
                (currency == "all" || entry.currencyCode == currency) &&
                (receipt == "any" || entry.receipt.isNotEmpty() == (receipt == "yes")) &&
                (keyword.isBlank() ||
                    entry.note.contains(keyword, true) ||
                    entry.tags.contains(keyword, true) ||
                    categories[entry.categoryId]?.name?.contains(keyword, true) == true)
        }
    }

    fun matches(entry: Entry, category: Category?): Boolean =
        predicate(category?.let { mapOf(it.id to it) } ?: emptyMap())(entry)

    fun json() =
        JSONObject()
            .put("keyword", keyword)
            .put("type", type)
            .put("categoryId", categoryId)
            .put("from", from?.toString() ?: "")
            .put("to", to?.toString() ?: "")
            .put("currency", currency)
            .put("minimum", minimum)
            .put("maximum", maximum)
            .put("receipt", receipt)
            .put("tagNames", JSONArray(tagNames))
            .put("tagMode", tagMode)

    companion object {
        fun decode(j: JSONObject) =
            BillSearch(
                    j.getString("keyword"),
                    j.getString("type"),
                    exactLong(j, "categoryId"),
                    j.getString("from").takeIf { it.isNotEmpty() }?.let(LocalDate::parse),
                    j.getString("to").takeIf { it.isNotEmpty() }?.let(LocalDate::parse),
                    j.getString("currency"),
                    j.getString("minimum"),
                    j.getString("maximum"),
                    j.getString("receipt"),
                    if (j.has("tagNames"))
                        j.getJSONArray("tagNames").let { tags ->
                            require(tags.length() <= 30) { "标签筛选过多" }
                            (0 until tags.length()).map { tags.getString(it) }
                        }
                    else emptyList(),
                    j.optString("tagMode", "any"),
                )
                .also { it.validate() }
    }
}

fun searchPresets(raw: String): Map<String, BillSearch> = runCatching {
    require(raw.length <= 32000)
    val j = JSONObject(raw)
    require(j.length() <= 10)
    j.keys().asSequence().associateWith { key ->
        require(key.length in 1..24)
        BillSearch.decode(j.getJSONObject(key))
    }
}
    .getOrDefault(emptyMap())
