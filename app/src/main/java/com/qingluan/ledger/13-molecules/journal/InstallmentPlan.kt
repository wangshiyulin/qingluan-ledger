package com.qingluan.ledger

import androidx.room.*
import java.time.*

@Entity(
    tableName = "installment_plans",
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
data class InstallmentPlan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val categoryId: Long,
    val currencyCode: String = "CNY",
    val principal: Long,
    val fee: Long = 0,
    val terms: Int,
    val paidTerms: Int = 0,
    val nextDate: String = LocalDate.now().toString(),
    val anchorDay: Int = LocalDate.parse(nextDate).dayOfMonth,
    val enabled: Boolean = true,
    val note: String = "",
    @ColumnInfo(defaultValue = "''") val syncId: String = java.util.UUID.randomUUID().toString(),
    val accountId: String? = null,
)
