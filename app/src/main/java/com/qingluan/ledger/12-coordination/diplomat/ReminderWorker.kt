package com.qingluan.ledger

import android.app.*
import android.content.*
import androidx.room.withTransaction
import androidx.work.*
import java.time.*
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock

internal const val REMINDER_ACTION = "com.qingluan.ledger.action.REMINDERS"
internal val reminderTopics =
    linkedMapOf(
        "recurring" to "周期账单",
        "plan" to "分期账单",
        "borrow" to "借入还款",
        "lend" to "借出收款",
        "claim" to "待报销",
        "credit" to "信用卡还款",
    )
internal val reminderModes = linkedMapOf("normal" to "响铃和振动", "vibrate" to "仅振动", "silent" to "静默")

internal fun Context.reminders() = getSharedPreferences("bill-reminders", Context.MODE_PRIVATE)

internal fun Context.scheduleReminders() {
    val work = WorkManager.getInstance(this)
    val prefs = reminders()
    val manager = getSystemService(NotificationManager::class.java)!!
    if (!prefs.getBoolean("enabled", false)) {
        manager.cancel(1203)
        work.cancelUniqueWork(REMINDER_ACTION)
        return
    }
    val now = ZonedDateTime.now()
    val hour = prefs.getInt("hour", 9)
    val start = now.withHour(hour).withMinute(0).withSecond(0).withNano(0)
    val delay = Duration.between(now, start).toMillis().coerceAtLeast(0L)
    work.enqueueUniquePeriodicWork(
        REMINDER_ACTION,
        ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
        PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.HOURS)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build(),
    )
}

internal fun reminderCounts(
    until: String,
    rules: List<RecurringBill>,
    plans: List<InstallmentPlan>,
    journal: List<Movement>,
    entries: Set<String>,
): Map<String, Int> {
    val paid =
        journal
            .filter { it.kind == "repay" || it.kind == "paid" }
            .groupBy { it.parent to it.kind }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
    val counts =
        mutableMapOf(
            "recurring" to rules.count { it.enabled && it.nextDate <= until },
            "plan" to plans.count { it.enabled && it.paidTerms < it.terms && it.nextDate <= until },
        )
    for (m in journal) {
        if (m.closed) continue
        val due =
            when (m.kind) {
                "borrow",
                "lend" ->
                    m.due.isNotBlank() &&
                        m.due <= until &&
                        (paid[m.uid to "repay"] ?: 0L) < m.amount
                "claim" -> m.parent in entries && (paid[m.parent to "paid"] ?: 0L) < m.amount
                else -> false
            }
        if (due) counts[m.kind] = (counts[m.kind] ?: 0) + 1
    }
    return counts
}

class ReminderWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result =
        withContext(Dispatchers.IO) {
            val c = applicationContext
            val p = c.reminders()
            val manager = c.getSystemService(NotificationManager::class.java)!!
            val now = LocalDateTime.now()
            val today = now.toLocalDate()
            if (
                !p.getBoolean("enabled", false) ||
                    !manager.areNotificationsEnabled() ||
                    now.hour < p.getInt("hour", 9) ||
                    p.getString("last", "") == today.toString()
            )
                return@withContext Result.success()
            try {
                val until = today.plusDays(p.getInt("lead", 0).toLong()).toString()
                val counts = ledgerMutex.withLock {
                    val repo = Repository(c)
                    try {
                        repo.db.withTransaction {
                            val dao = repo.dao
                            val journal = dao.journal()
                            val ids =
                                if (
                                    p.getBoolean("claim", false) &&
                                        journal.any { it.kind == "claim" && !it.closed }
                                )
                                    dao.lightRows().mapTo(hashSetOf(), ::entrySyncId)
                                else emptySet()
                            val cycles = Planning.decode(c.preferences.data.first()[planKey]).cards
                            val cardsDue =
                                if (cycles.isEmpty()) 0
                                else {
                                    val flows = postings(dao.lightRows(), journal)
                                    journal.accounts().count { a ->
                                        val cycle =
                                            cycles.find { it.account == a.uid }
                                                ?: return@count false
                                        !a.closed &&
                                            a.accountType == "信用卡" &&
                                            cardStatus(a, cycle, today, flows).let {
                                                it.due.toString() <= until && it.unpaid.signum() > 0
                                            }
                                    }
                                }
                            reminderCounts(
                                until,
                                dao.allRecurring(),
                                dao.allInstallments(),
                                journal,
                                ids,
                            ) + ("credit" to cardsDue)
                        }
                    } finally {
                        repo.db.close()
                    }
                }
                val parts = reminderTopics.mapNotNull { (key, label) ->
                    val count = counts[key] ?: 0
                    if (count > 0 && p.getBoolean(key, key != "claim")) "$label $count 项" else null
                }
                ensureActive()
                if (parts.isNotEmpty() && p.getBoolean("enabled", false)) {
                    val mode = p.getString("mode", "normal") ?: "normal"
                    val channel =
                        NotificationChannel(
                            "bills-$mode",
                            "账单提醒 · " + reminderModes[mode],
                            if (mode == "silent") NotificationManager.IMPORTANCE_LOW
                            else NotificationManager.IMPORTANCE_DEFAULT,
                        )
                    if (mode != "normal") channel.setSound(null, null)
                    channel.enableVibration(mode != "silent")
                    manager.createNotificationChannel(channel)
                    val intent =
                        Intent(REMINDER_ACTION)
                            .setComponent(
                                requireNotNull(
                                    c.packageManager
                                        .getLaunchIntentForPackage(c.packageName)
                                        ?.component
                                )
                            )
                    val tap =
                        PendingIntent.getActivity(
                            c,
                            1203,
                            intent,
                            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                        )
                    val text = parts.joinToString(" · ")
                    val notification =
                        Notification.Builder(c, channel.id)
                            .setSmallIcon(R.drawable.ic_reminder)
                            .setContentTitle("青鸾记账 · 账单待办")
                            .setContentText(text)
                            .setStyle(Notification.BigTextStyle().bigText(text))
                            .setContentIntent(tap)
                            .setVisibility(Notification.VISIBILITY_PRIVATE)
                            .setAutoCancel(true)
                            .build()
                    if (
                        manager.getNotificationChannel(channel.id).importance !=
                            NotificationManager.IMPORTANCE_NONE
                    ) {
                        manager.notify(1203, notification)
                        p.edit().putString("last", today.toString()).apply()
                    }
                }
                Result.success()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (runAttemptCount < 2) Result.retry() else Result.success()
            }
        }
}
