package com.qingluan.ledger

import androidx.room.*
import org.json.*

val movementNames =
    mapOf(
        "account" to "账户",
        "adjust" to "余额校准",
        "transfer" to "转账",
        "refund" to "退款",
        "claim" to "待报销",
        "paid" to "报销到账",
        "lend" to "借出",
        "borrow" to "借入",
        "repay" to "归还",
    )
val linkedKinds = setOf("refund", "claim", "paid")

fun List<Movement>.accounts() = filter { it.kind == "account" }.sortedBy { it.position }

fun List<Movement>.settled(id: String) =
    asSequence()
        .filter { it.parent == id && it.kind in setOf("refund", "paid", "repay") }
        .fold(0L) { a, m -> Math.addExact(a, m.amount) }

fun checkJournal(records: List<Movement>, entries: List<Entry>) {
    val byId = records.associateBy { it.uid }
    require(byId.size == records.size && records.size <= 100000)
    val accounts = records.accounts().associateBy { it.uid }
    val bills = entries.associateBy(::entrySyncId)
    entries.forEach { e ->
        e.accountId?.let { require(accounts[it]?.currency == e.currencyCode) { "账单账户币种不符" } }
    }
    records.forEach { m ->
        require(
            m.kind in movementNames &&
                m.uid.isNotBlank() &&
                Currencies.contains(m.currency) &&
                m.name.length <= 200 &&
                m.accountType.length <= 24 &&
                m.badge.length <= 24000 &&
                (m.lastFour.isEmpty() ||
                    m.lastFour.length == 4 && m.lastFour.all { it in '0'..'9' }) &&
                (m.colorKey in CategoryColorKeys.labels ||
                    (m.kind == "account" && m.colorKey in cardFinishKeys)) &&
                m.iconKey in CategoryIcons.labels
        )
        if (m.due.isNotEmpty()) java.time.LocalDate.parse(m.due)
        require(
            m.amount != Long.MIN_VALUE && (m.kind in listOf("account", "adjust") || m.amount > 0)
        )
        if (m.source.isNotBlank()) require(accounts[m.source]?.currency == m.currency) { "账户币种不符" }
        if (m.kind == "transfer") {
            val other = accounts[m.target]
            require(
                m.source != "" &&
                    other != null &&
                    m.target != m.source &&
                    m.received > 0 &&
                    (other.currency != m.currency || m.received == m.amount)
            ) {
                "请选择不同账户并确认到账金额"
            }
        } else require(m.target == "" && m.received == 0L)
        if (m.kind == "adjust") require(m.source != "")
        if (m.kind in linkedKinds) {
            val bill = bills[m.parent]
            require(bill != null && bill.type == "EXPENSE" && bill.currencyCode == m.currency) {
                "关联支出不存在或币种已变化"
            }
        } else if (m.kind == "repay") {
            val loan = byId[m.parent]
            require(
                loan != null && loan.kind in listOf("lend", "borrow") && loan.currency == m.currency
            ) {
                "借贷记录无效"
            }
        } else require(m.parent == "")
    }
    records
        .filter { it.parent != "" }
        .groupBy { it.parent }
        .forEach { (id, list) ->
            val limit = bills[id]?.amount ?: byId.getValue(id).amount
            require(list.settled(id) <= limit) { "累计金额超过原金额" }
            val claims = list.filter { it.kind == "claim" }
            require(claims.size <= 1 && claims.all { it.amount <= limit }) { "请检查预计报销金额" }
            val paid = list.filter { it.kind == "paid" }.sumOf { it.amount }
            require(paid <= (claims.firstOrNull()?.amount ?: 0L)) { "报销超出申请金额" }
        }
}
