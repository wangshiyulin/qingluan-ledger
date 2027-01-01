package com.qingluan.ledger

import androidx.room.*
import java.time.*
import org.json.*

val frequencyNames = linkedMapOf("DAY" to "天", "WEEK" to "周", "MONTH" to "月", "YEAR" to "年")

fun nextRecurringDate(rule: RecurringBill): LocalDate {
    val date = LocalDate.parse(rule.nextDate)
    val next =
        when (rule.frequency) {
            "DAY" -> date.plusDays(rule.interval.toLong())
            "WEEK" -> date.plusWeeks(rule.interval.toLong())
            "MONTH" ->
                YearMonth.from(date).plusMonths(rule.interval.toLong()).let {
                    it.atDay(minOf(rule.anchorDay, it.lengthOfMonth()))
                }
            "YEAR" ->
                YearMonth.of(Math.addExact(date.year, rule.interval), rule.anchorMonth).let {
                    it.atDay(minOf(rule.anchorDay, it.lengthOfMonth()))
                }
            else -> error("周期类型无效")
        }
    require(next.year in 1970..2200) { "下次日期超出支持范围" }
    return next
}

fun validateRecurring(rule: RecurringBill, categories: List<Category>) {
    require(
        rule.id >= 0 && rule.name.isNotBlank() && rule.name.length <= 50 && rule.note.length <= 1000
    ) {
        "周期账单名称或备注无效"
    }
    require(
        rule.type in listOf("INCOME", "EXPENSE") &&
            rule.amount > 0 &&
            Currencies.contains(rule.currencyCode)
    ) {
        "周期账单金额或币种无效"
    }
    require(categories.any { it.id == rule.categoryId && it.type == rule.type }) {
        "周期账单分类不存在或类型不符"
    }
    require(
        rule.frequency in frequencyNames &&
            rule.interval in 1..365 &&
            rule.anchorDay in 1..31 &&
            rule.anchorMonth in 1..12
    ) {
        "周期设置无效"
    }
    require(LocalDate.parse(rule.nextDate).year in 1970..2200) { "周期日期超出支持范围" }
    nextRecurringDate(rule)
}
