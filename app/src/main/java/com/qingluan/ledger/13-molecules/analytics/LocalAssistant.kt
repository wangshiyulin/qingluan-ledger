package com.qingluan.ledger

import kotlin.math.*

private val starterTerms =
    mapOf(
        "餐饮" to listOf("午饭", "早饭", "晚饭", "午餐", "早餐", "晚餐", "外卖", "咖啡", "奶茶"),
        "交通" to listOf("地铁", "公交", "打车", "出租车", "加油", "停车费"),
        "居住" to listOf("房租", "物业费", "水费", "电费"),
        "医疗" to listOf("医院", "看病", "挂号", "买药"),
        "娱乐" to listOf("电影票", "演唱会"),
        "工资" to listOf("薪资", "发薪", "月薪"),
    )

/** Local weighted nearest neighbours. Discard digits so order numbers do not become features. */
internal fun recommendCategory(
    note: String,
    history: List<Entry>,
    categories: List<Category>,
): Long? {
    fun clean(s: String) = s.lowercase().filter { it.isLetter() }.take(80)
    val query = clean(note)
    if (query.length < 2) return null
    val allowed = categories.mapTo(hashSetOf()) { it.id }
    val tokens = query.windowed(2).toSet()
    val votes = mutableMapOf<Long, Double>()
    val neighbours =
        history
            .asSequence()
            .filter { it.categoryId in allowed && it.note.isNotBlank() }
            .take(1500)
            .mapNotNull { row ->
                val text = clean(row.note)
                if (text.length < 2) return@mapNotNull null
                val features = text.windowed(2).toSet()
                val similarity =
                    tokens.count { it in features } / sqrt(tokens.size.toDouble() * features.size)
                if (similarity < .48) null else row.categoryId to similarity
            }
            .sortedByDescending { it.second }
            .take(7)
    for ((id, score) in neighbours) votes[id] = (votes[id] ?: 0.0) + score * score
    if (votes.isEmpty()) {
        val match = categories.filter {
            val name = clean(it.name)
            (name.length >= 2 && name in query) || starterTerms[name].orEmpty().any { it in query }
        }
        return match.singleOrNull()?.id
    }
    return votes
        .maxByOrNull { it.value }
        ?.takeIf { it.value >= .45 && it.value >= votes.values.sum() * .65 }
        ?.key
}
