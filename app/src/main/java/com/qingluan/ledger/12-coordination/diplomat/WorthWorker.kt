package com.qingluan.ledger

import android.content.Context
import androidx.work.*
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock

internal fun Context.scheduleWorth() {
    WorkManager.getInstance(this)
        .enqueueUniquePeriodicWork(
            "worth-daily",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<WorthWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(24, TimeUnit.HOURS)
                .build(),
        )
}

internal suspend fun Context.recordWorth(repo: Repository, day: LocalDate) {
    val records = repo.dao.journal()
    val accounts = records.accounts()
    val loans = records.filter { it.kind == "lend" || it.kind == "borrow" }
    val paid =
        records
            .filter { it.kind == "repay" }
            .groupBy { it.parent }
            .mapValues { (_, v) -> v.sumOf { it.amount } }
    val settings = preferences.data.first()
    val main = settings[BudgetRules.mainCurrencyKey] ?: "CNY"
    if (accounts.isEmpty() && loans.isEmpty()) {
        if (settings[planKey] != null)
            writePlanning { it.copy(history = it.history.filterNot { h -> h.day == day }) }
        return
    }
    val totals = balances(records, postings(repo.dao.lightRows(), records))
    val positions =
        walletPositions(
            accounts,
            totals,
            loans,
            loans.associate { it.uid to it.amount - (paid[it.uid] ?: 0L) },
            main,
        )
    val rates =
        if (settings[autoRates] == false) null
        else
            getSharedPreferences("daily_quotes", Context.MODE_PRIVATE)
                .getString("rates", null)
                ?.let { runCatching { ExchangeRates(it) }.getOrNull() }
    val estimate = estimateWallet(positions, main, rates)
    val snapshot = Worth(day, main, estimate.total, estimate.date, estimate.missing, positions)
    writePlanning { plan ->
        plan.copy(
            history =
                (plan.history.filterNot { it.day == day } + snapshot)
                    .sortedBy { it.day }
                    .takeLast(1826)
        )
    }
}

class WorthWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork() =
        withContext(Dispatchers.IO) {
            try {
                ledgerMutex.withLock {
                    val repo = Repository(applicationContext)
                    try {
                        applicationContext.recordWorth(repo, LocalDate.now())
                    } finally {
                        repo.db.close()
                    }
                }
                Result.success()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Result.retry()
            }
        }
}

internal suspend fun LedgerViewModel.recordToday() =
    withContext(Dispatchers.IO) {
        ledgerMutex.withLock {
            getApplication<android.app.Application>().recordWorth(repository, LocalDate.now())
        }
    }
