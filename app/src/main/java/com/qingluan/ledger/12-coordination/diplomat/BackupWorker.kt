package com.qingluan.ledger

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.work.*
import javax.crypto.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.*

class BackupWorker(val context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = runScheduledBackup(context, runAttemptCount)
}
