package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*

internal val formats =
    linkedMapOf("json" to "JSON", "csv" to "CSV", "xlsx" to "Excel（XLSX）", "encrypted" to "加密 JSON")
