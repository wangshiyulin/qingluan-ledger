package com.qingluan.ledger

import androidx.room.*
import java.util.UUID
import org.json.*

/** One immutable journal identity per movement, including both legs of a transfer. */
@Entity(tableName = "journal", indices = [Index("parent"), Index("source"), Index("target")])
data class Movement(
    @PrimaryKey val uid: String = UUID.randomUUID().toString(),
    val kind: String,
    val currency: String,
    val amount: Long,
    val name: String = "",
    val source: String = "",
    val target: String = "",
    val received: Long = 0,
    val parent: String = "",
    val due: String = "",
    val time: Long = System.currentTimeMillis(),
    val closed: Boolean = false,
    val position: Int = 0,
    val iconKey: String = "wallet",
    val colorKey: String = "auto",
    @ColumnInfo(defaultValue = "''") val accountType: String = "",
    @ColumnInfo(defaultValue = "''") val lastFour: String = "",
    @ColumnInfo(defaultValue = "1") val trackBalance: Boolean = true,
    @ColumnInfo(defaultValue = "''") val badge: String = "",
    @ColumnInfo(defaultValue = "0") val pearl: Boolean = false,
) {
    fun json() =
        JSONObject()
            .put("uid", uid)
            .put("kind", kind)
            .put("currency", currency)
            .put("amount", amount)
            .put("name", name)
            .put("source", source)
            .put("target", target)
            .put("received", received)
            .put("parent", parent)
            .put("due", due)
            .put("time", time)
            .put("closed", closed)
            .put("position", position)
            .put("iconKey", iconKey)
            .put("colorKey", colorKey)
            .put("accountType", accountType)
            .put("lastFour", lastFour)
            .put("trackBalance", trackBalance)
            .put("badge", badge)
            .put("pearl", pearl)

    companion object {
        fun read(j: JSONObject) =
            Movement(
                j.getString("uid"),
                j.getString("kind"),
                j.getString("currency"),
                j.getLong("amount"),
                j.getString("name"),
                j.getString("source"),
                j.getString("target"),
                j.getLong("received"),
                j.getString("parent"),
                j.getString("due"),
                j.getLong("time"),
                j.getBoolean("closed"),
                j.getInt("position"),
                j.optString("iconKey", "wallet"),
                j.optString("colorKey", "auto"),
                j.optString("accountType", ""),
                j.optString("lastFour", ""),
                j.optBoolean("trackBalance", true),
                j.optString("badge", ""),
                j.optBoolean("pearl", false),
            )
    }
}

internal val cardFinishKeys = setOf("midnight", "silver", "ivory", "visa", "mastercard")
