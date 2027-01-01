package com.qingluan.ledger

import androidx.room.*
import java.time.*
import org.json.*

@Entity(tableName = "trash_entries", indices = [Index("deletedAt")])
data class TrashRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryJson: String,
    val categoryName: String,
    val iconKey: String,
    val deletedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "recurring_bills",
    foreignKeys =
        [
            ForeignKey(
                entity = Category::class,
                parentColumns = ["id"],
                childColumns = ["categoryId"],
                onDelete = ForeignKey.RESTRICT,
            )
        ],
    indices = [Index("categoryId")],
)
data class RecurringBill(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String = "EXPENSE",
    val amount: Long,
    val currencyCode: String = "CNY",
    val categoryId: Long,
    val note: String = "",
    val nextDate: String = LocalDate.now().toString(),
    val frequency: String = "MONTH",
    val interval: Int = 1,
    val anchorDay: Int = LocalDate.parse(nextDate).dayOfMonth,
    val anchorMonth: Int = LocalDate.parse(nextDate).monthValue,
    val enabled: Boolean = true,
    @ColumnInfo(defaultValue = "''") val syncId: String = java.util.UUID.randomUUID().toString(),
    val accountId: String? = null,
)
