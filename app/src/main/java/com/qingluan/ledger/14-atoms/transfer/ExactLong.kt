package com.qingluan.ledger

import org.json.JSONObject

internal fun exactLong(j: JSONObject, key: String): Long {
    val value = j.get(key)
    require(value is Number) { "数字字段无效" }
    return java.math.BigDecimal(value.toString()).longValueExact()
}
