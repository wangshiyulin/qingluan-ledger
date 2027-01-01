package com.qingluan.ledger

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.work.*
import javax.crypto.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.*

internal fun Context.autoPrefs() = getSharedPreferences("scheduled", 0)
