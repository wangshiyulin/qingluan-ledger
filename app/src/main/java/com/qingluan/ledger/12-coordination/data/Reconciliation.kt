package com.qingluan.ledger

import java.time.*

internal fun Posting.localDay() =
    Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate()

internal fun Posting.auditKey() =
    java.util.UUID.nameUUIDFromBytes("$identity|$time|$delta|$title".toByteArray()).toString()

internal fun Posting.affects(a: Movement) = account == a.uid && (a.trackBalance || !automatic)

internal fun Audit.review(account: Movement, flows: List<Posting>): Boolean {
    val current = flows.filter { it.affects(account) && it.localDay() <= day }
    return opening != account.amount || current.mapTo(hashSetOf()) { it.auditKey() } != checked
}
