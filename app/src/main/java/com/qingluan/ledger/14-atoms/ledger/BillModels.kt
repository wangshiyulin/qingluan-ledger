package com.qingluan.ledger

import androidx.room.*
import java.time.*

object CategoryColorKeys {
    val labels =
        linkedMapOf(
            "auto" to "跟随配色",
            "rose" to "玫瑰",
            "coral" to "珊瑚",
            "orange" to "橙色",
            "amber" to "琥珀",
            "lime" to "青柠",
            "green" to "绿色",
            "teal" to "青绿",
            "cyan" to "青色",
            "blue" to "蓝色",
            "indigo" to "靛蓝",
            "purple" to "紫色",
            "pink" to "粉色",
        )
}

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val iconKey: String = "circle",
    val sortOrder: Int = 0,
    val isDefault: Boolean = false,
    @ColumnInfo(defaultValue = "0") val excludeStats: Boolean = false,
    @ColumnInfo(defaultValue = "'auto'") val colorKey: String = "auto",
)

@Entity(
    tableName = "transactions",
    foreignKeys =
        [
            ForeignKey(
                entity = Category::class,
                parentColumns = ["id"],
                childColumns = ["categoryId"],
                onDelete = ForeignKey.RESTRICT,
            )
        ],
    indices = [Index("categoryId"), Index("occurredAt"), Index("syncId")],
)
data class Entry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String = "EXPENSE",
    val amount: Long,
    val categoryId: Long,
    val occurredAt: Long = System.currentTimeMillis(),
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "'CNY'") val currencyCode: String = "CNY",
    @ColumnInfo(defaultValue = "''") val tags: String = "",
    @ColumnInfo(defaultValue = "''") val receipt: String = "",
    @ColumnInfo(defaultValue = "''") val syncId: String = java.util.UUID.randomUUID().toString(),
    val accountId: String? = null,
)

fun Entry.date(): LocalDate =
    Instant.ofEpochMilli(occurredAt).atZone(ZoneId.systemDefault()).toLocalDate()

data class DateSpan(val start: LocalDate, val end: LocalDate, val unit: String = "custom") {
    val days
        get() = java.time.temporal.ChronoUnit.DAYS.between(start, end)

    fun contains(e: Entry): Boolean {
        val date = e.date()
        return !date.isBefore(start) && date.isBefore(end)
    }

    companion object {
        fun month(d: LocalDate) =
            DateSpan(d.withDayOfMonth(1), d.withDayOfMonth(1).plusMonths(1), "month")

        fun year(d: LocalDate) =
            DateSpan(d.withDayOfYear(1), d.withDayOfYear(1).plusYears(1), "year")
    }
}
