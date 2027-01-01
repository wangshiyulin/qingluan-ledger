package com.qingluan.ledger

import androidx.room.*
import java.time.*

suspend fun Repository.saveInstallment(plan: InstallmentPlan) = db.withTransaction {
    Installments.validate(plan, dao.allCategories())
    if (plan.id == 0L) {
        require(plan.paidTerms == 0) { "新分期不能带有已还期数" }
        require(dao.allInstallments().size < 1000) { "分期数量已达上限" }
        dao.addInstallment(plan)
    } else {
        val old = dao.installment(plan.id) ?: error("分期已不存在")
        require(plan.paidTerms == old.paidTerms) { "分期进度已变化，请刷新" }
        if (old.paidTerms > 0)
            require(
                plan.currencyCode == old.currencyCode &&
                    plan.principal == old.principal &&
                    plan.fee == old.fee &&
                    plan.terms == old.terms &&
                    plan.nextDate == old.nextDate &&
                    plan.anchorDay == old.anchorDay
            ) {
                "已入账分期不能修改金额、币种、期数或日期"
            }
        dao.updateInstallment(plan.copy(syncId = installmentSyncId(old)))
    }
}

suspend fun Repository.confirmInstallment(id: Long, expectedPaid: Int) = db.withTransaction {
    val plan = dao.installment(id) ?: error("分期已不存在")
    require(
        plan.enabled &&
            plan.paidTerms == expectedPaid &&
            plan.paidTerms < plan.terms &&
            !LocalDate.parse(plan.nextDate).isAfter(LocalDate.now())
    ) {
        "分期状态已变化或尚未到期，请刷新"
    }
    Installments.validate(plan, dao.allCategories())
    val paid = plan.paidTerms + 1
    val next = if (paid == plan.terms) plan.nextDate else nextInstallmentDate(plan).toString()
    val syncId = stableSyncId("", "installment-entry:${installmentSyncId(plan)}:${plan.paidTerms}")
    if (!hasScheduledEntry(syncId))
        save(
            Entry(
                type = "EXPENSE",
                amount = installmentTermAmount(plan),
                categoryId = plan.categoryId,
                currencyCode = plan.currencyCode,
                occurredAt =
                    LocalDate.parse(plan.nextDate)
                        .atTime(LocalTime.now())
                        .atZone(ZoneId.systemDefault())
                        .toInstant()
                        .toEpochMilli(),
                syncId = syncId,
                accountId = plan.accountId,
                note =
                    "${plan.name}（第${paid}/${plan.terms}期）" +
                        if (plan.note.isBlank()) "" else " ${plan.note}",
            )
        )
    dao.updateInstallment(plan.copy(paidTerms = paid, nextDate = next, enabled = paid < plan.terms))
}

suspend fun Repository.setInstallmentEnabled(id: Long, expectedPaid: Int, enabled: Boolean) =
    db.withTransaction {
        val plan = dao.installment(id) ?: error("分期已不存在")
        require(plan.paidTerms == expectedPaid && plan.paidTerms < plan.terms) { "分期进度已变化或已完成" }
        dao.updateInstallment(plan.copy(enabled = enabled))
    }

suspend fun Repository.deleteInstallment(id: Long, expectedPaid: Int) = db.withTransaction {
    val plan = dao.installment(id) ?: error("分期已不存在")
    require(plan.paidTerms == expectedPaid) { "分期进度已变化，请刷新" }
    dao.deleteInstallment(id)
}
