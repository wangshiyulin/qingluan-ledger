package com.qingluan.ledger

import androidx.room.*
import java.time.*

fun entrySubtitle(entry: Entry, display: Experience): String = buildList {
    if (display.showTime)
        add(
            java.time.Instant.ofEpochMilli(entry.occurredAt)
                .atZone(java.time.ZoneId.systemDefault())
                .toLocalTime()
                .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
        )
    if (display.showNote && entry.note.isNotBlank()) add(entry.note)
    if (display.showTags && entry.tags.isNotBlank()) add(entry.tags)
    if (entry.receipt.isNotBlank()) add("票据")
}
    .joinToString(" · ")
