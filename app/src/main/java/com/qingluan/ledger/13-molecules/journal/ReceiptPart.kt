package com.qingluan.ledger

import androidx.room.*

@Entity(
    tableName = "receipt_parts",
    primaryKeys = ["bill", "part"],
    foreignKeys =
        [
            ForeignKey(
                entity = Entry::class,
                parentColumns = ["id"],
                childColumns = ["bill"],
                onDelete = ForeignKey.CASCADE,
            )
        ],
)
data class ReceiptPart(val bill: Long, val part: Int, val payload: String)
