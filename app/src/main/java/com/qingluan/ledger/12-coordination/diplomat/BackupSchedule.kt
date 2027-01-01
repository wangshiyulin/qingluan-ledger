package com.qingluan.ledger

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.work.*
import java.util.concurrent.TimeUnit
import javax.crypto.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.*

private const val backupWorkName = "ledger.scheduled.password"

internal fun schedule(c: Context, days: Int, wifi: Boolean, local: Boolean) {
    val work = WorkManager.getInstance(c)
    if (days == 0) {
        work.cancelUniqueWork(backupWorkName)
        return
    }
    val limits =
        Constraints.Builder()
            .setRequiredNetworkType(
                if (local) NetworkType.NOT_REQUIRED
                else if (wifi) NetworkType.UNMETERED else NetworkType.CONNECTED
            )
            .build()
    val task =
        PeriodicWorkRequestBuilder<BackupWorker>(days.toLong(), TimeUnit.DAYS)
            .setConstraints(limits)
            .build()
    work.enqueueUniquePeriodicWork(
        backupWorkName,
        ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
        task,
    )
}
