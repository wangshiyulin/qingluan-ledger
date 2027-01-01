package com.qingluan.ledger

import androidx.room.*
import java.time.*
import org.json.JSONObject

/** Earlier terms receive one extra minor unit; all terms add up to principal plus fee. */
fun installmentTermAmount(plan: InstallmentPlan, index: Int = plan.paidTerms): Long {
    require(plan.terms in 1..120 && index in 0 until plan.terms) { "分期期数无效" }
    val total = Math.addExact(plan.principal, plan.fee)
    require(plan.principal > 0 && plan.fee >= 0 && total >= plan.terms) { "分期金额无效" }
    return total / plan.terms + if (index < total % plan.terms) 1 else 0
}

fun nextInstallmentDate(plan: InstallmentPlan): LocalDate =
    YearMonth.from(LocalDate.parse(plan.nextDate))
        .plusMonths(1)
        .let { it.atDay(minOf(plan.anchorDay, it.lengthOfMonth())) }
        .also { require(it.year in 1970..2200) { "分期日期超出支持范围" } }

object Installments {
    fun validate(plan: InstallmentPlan, categories: List<Category>) {
        require(
            plan.id >= 0 &&
                plan.name.isNotBlank() &&
                plan.name.length <= 50 &&
                plan.note.length <= 900
        ) {
            "分期名称或备注无效"
        }
        require(Currencies.contains(plan.currencyCode)) { "分期币种无效" }
        require(plan.terms in 1..120 && plan.paidTerms in 0..plan.terms) { "分期期数无效" }
        installmentTermAmount(plan, 0)
        require(categories.any { it.id == plan.categoryId && it.type == "EXPENSE" }) { "请选择支出分类" }
        require(plan.anchorDay in 1..31) { "分期日期无效" }
        val date = LocalDate.parse(plan.nextDate)
        require(
            date.year in 1970..2200 &&
                date.dayOfMonth == minOf(plan.anchorDay, date.lengthOfMonth())
        ) {
            "分期日期与还款日不符"
        }
        // Ensure the complete remaining schedule is representable before saving or restoring.
        val finalMonth =
            YearMonth.from(date)
                .plusMonths((plan.terms - plan.paidTerms - 1).coerceAtLeast(0).toLong())
        require(finalMonth.year in 1970..2200) { "分期结束日期超出支持范围" }
    }

    fun encode(plan: InstallmentPlan): JSONObject =
        JSONObject()
            .put("id", plan.id)
            .put("name", plan.name)
            .put("categoryId", plan.categoryId)
            .put("currencyCode", plan.currencyCode)
            .put("principal", plan.principal)
            .put("fee", plan.fee)
            .put("terms", plan.terms)
            .put("paidTerms", plan.paidTerms)
            .put("nextDate", plan.nextDate)
            .put("anchorDay", plan.anchorDay)
            .put("enabled", plan.enabled)
            .put("note", plan.note)
            .put("syncId", plan.syncId)
            .put("accountId", plan.accountId)

    private fun number(j: JSONObject, key: String): Long {
        val value = j.get(key)
        require(value is Number) { "分期数值无效" }
        return java.math.BigDecimal(value.toString()).longValueExact()
    }

    fun decode(j: JSONObject): InstallmentPlan =
        InstallmentPlan(
            id = number(j, "id"),
            name = j.getString("name"),
            categoryId = number(j, "categoryId"),
            currencyCode = j.getString("currencyCode"),
            principal = number(j, "principal"),
            fee = number(j, "fee"),
            terms = Math.toIntExact(number(j, "terms")),
            paidTerms = Math.toIntExact(number(j, "paidTerms")),
            nextDate = j.getString("nextDate"),
            anchorDay = Math.toIntExact(number(j, "anchorDay")),
            enabled = j.getBoolean("enabled"),
            note = j.getString("note"),
            syncId = readSyncId(j),
            accountId = j.optString("accountId").ifBlank { null },
        )
}
