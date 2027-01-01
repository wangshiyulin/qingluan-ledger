package com.qingluan.ledger

import androidx.room.*
import java.time.*

fun resolveEntryTime(
    original: Long?,
    date: LocalDate,
    time: LocalTime,
    manual: Boolean,
    changed: Boolean,
    now: Long = System.currentTimeMillis(),
): Long =
    when {
        original != null && !changed -> original
        !manual -> now
        else -> date.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
