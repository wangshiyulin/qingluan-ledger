package com.qingluan.ledger

import java.util.UUID
import org.json.JSONObject

internal fun readSyncId(json: JSONObject): String =
    json.optString("syncId", "").also {
        require(
            it.isEmpty() || runCatching { UUID.fromString(it).toString() == it }.getOrDefault(false)
        ) {
            "记录标识无效"
        }
    }

// Legacy records get a deterministic identity, persisted on the first merge. Database IDs may
// subsequently change when independently created records from different devices collide.
internal fun stableSyncId(value: String, legacy: String): String = value.ifEmpty {
    UUID.nameUUIDFromBytes(legacy.toByteArray(Charsets.UTF_8)).toString()
}
