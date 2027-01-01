package com.qingluan.ledger

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore

val Context.preferences by preferencesDataStore("appearance")

internal val disableAi = booleanPreferencesKey("disableAi")
internal val aiCategory = booleanPreferencesKey("aiCategory")
