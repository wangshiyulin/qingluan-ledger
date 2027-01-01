package com.qingluan.ledger

import android.app.PendingIntent
import android.appwidget.*
import android.content.*
import android.graphics.*
import android.widget.RemoteViews
import androidx.datastore.preferences.core.*
import androidx.room.withTransaction
import java.time.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.*

internal val widgetAmounts = booleanPreferencesKey("widgetAmounts")
private const val PREFIX = "com.qingluan.ledger.widget."
private val widgetActions =
    mapOf(
        R.id.widget_add_income to "INCOME",
        R.id.widget_add_expense to "EXPENSE",
        R.id.widget_add_search to "SEARCH",
        R.id.widget_add_transfer to "TRANSFER",
    )

internal fun widgetRequest(intent: Intent) =
    intent.action
        ?.takeIf { it.startsWith(PREFIX) }
        ?.removePrefix(PREFIX)
        ?.takeIf { it in widgetActions.values }

private val widgetLock = Mutex()

internal enum class WidgetStyle(
    val title: String,
    val grid: String,
    val layout: Int,
    val receiver: Class<out AppWidgetProvider>,
) {
    MONTH("本月收支", "4 × 2", R.layout.month_widget, MonthWidget::class.java),
    TODAY("今日速记", "2 × 2", R.layout.today_widget, TodayWidget::class.java),
    QUICK("快捷操作", "4 × 1", R.layout.quick_widget, QuickWidget::class.java),
    WEEK("近七天支出", "4 × 2", R.layout.week_widget, WeekWidget::class.java),
    BUDGET("预算进度", "2 × 2", R.layout.budget_widget, BudgetWidget::class.java),
    RECENT("最近账单", "4 × 2", R.layout.recent_widget, RecentWidget::class.java),
}

internal fun refreshWidgets(context: Context) {
    for (style in WidgetStyle.entries) {
        val component = ComponentName(context, style.receiver)
        val ids = AppWidgetManager.getInstance(context).getAppWidgetIds(component)
        if (ids.isNotEmpty())
            context.sendBroadcast(
                Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .setComponent(component)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            )
    }
}

internal fun widgetMayShow(p: Preferences, protected: Boolean) =
    p[widgetAmounts] == true &&
        !protected &&
        p[booleanPreferencesKey("appLock")] != true &&
        p[booleanPreferencesKey("hidePreview")] != true &&
        !Experience.decode(org.json.JSONObject(p[stringPreferencesKey("experience")] ?: "{}"))
            .hideAmounts

internal data class WidgetData(val rows: List<Entry>, val cats: List<Category>)

internal fun widgetViews(
    context: Context,
    p: Preferences,
    style: WidgetStyle,
    day: LocalDate,
    code: String,
    data: WidgetData?,
): RemoteViews {
    val views = RemoteViews(context.packageName, style.layout)
    fun action(id: Int, type: String) {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        launch.action = PREFIX + type
        launch.flags =
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        views.setOnClickPendingIntent(
            id,
            PendingIntent.getActivity(
                context,
                id,
                launch,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
        )
    }
    action(R.id.widget_root, "OPEN")

    if (style in listOf(WidgetStyle.QUICK, WidgetStyle.MONTH, WidgetStyle.TODAY))
        widgetActions.forEach { (id, type) ->
            if (style != WidgetStyle.TODAY || type in listOf("INCOME", "EXPENSE")) action(id, type)
        }
    if (style == WidgetStyle.QUICK) return views
    val rows = data?.let { statisticsEntries(it.rows, it.cats) }
    val current = rows?.filter { YearMonth.from(it.date()) == YearMonth.from(day) }
    val income = p.tone(true).dark.toInt()
    val expense = p.tone(false).dark.toInt()
    fun amount(value: Long?) = value?.let { Money.text(it, code) } ?: "••••"
    views.setTextViewText(R.id.widget_title, style.title + "  ·  " + code)
    when (style) {
        WidgetStyle.MONTH,
        WidgetStyle.TODAY -> {
            val today = style == WidgetStyle.TODAY
            val total = current?.let {
                totals(if (today) it.filter { e -> e.date() == day } else it)
            }
            views.setTextViewText(
                R.id.widget_title,
                if (today) "今日支出 · $code" else "${day.monthValue} 月结余   /   $code",
            )
            views.setTextViewText(
                R.id.widget_balance,
                amount(if (today) total?.expense else total?.balance),
            )
            if (!today) {
                views.setTextViewText(R.id.widget_income, "收入  " + amount(total?.income))
                views.setTextViewText(R.id.widget_expense, "支出  " + amount(total?.expense))
                views.setTextColor(R.id.widget_income, income)
                views.setTextColor(R.id.widget_expense, expense)
            }
        }
        WidgetStyle.RECENT -> {
            val items = listOf(R.id.widget_item0, R.id.widget_item1, R.id.widget_item2)
            val sums = listOf(R.id.widget_sum0, R.id.widget_sum1, R.id.widget_sum2)
            val recent = data?.rows?.sortedByDescending { it.occurredAt }?.take(3)
            items.forEachIndexed { i, id ->
                val e = recent?.getOrNull(i)
                val label =
                    if (e == null)
                        when {
                            data == null -> "••••"
                            i == 0 -> "暂无账单"
                            else -> ""
                        }
                    else {
                        val date = e.date()
                        (if (date == day) "今天" else "${date.monthValue}/${date.dayOfMonth}") +
                            "   " +
                            (data.cats.find { it.id == e.categoryId }?.name ?: "其他")
                    }
                views.setTextViewText(id, label)
                views.setTextViewText(
                    sums[i],
                    if (e == null) "" else (if (e.type == "INCOME") "+" else "−") + amount(e.amount),
                )
                if (e != null)
                    views.setTextColor(sums[i], if (e.type == "INCOME") income else expense)
            }
        }
        WidgetStyle.WEEK -> {
            val values = rows?.let { list ->
                LongArray(7) { i ->
                    list
                        .filter { it.date() == day.minusDays(6L - i) && it.type == "EXPENSE" }
                        .sumOf { it.amount }
                }
            }
            views.setTextViewText(R.id.widget_balance, amount(values?.sum()))
            views.setImageViewBitmap(R.id.widget_chart, weeklyChart(day, values, expense))
        }
        WidgetStyle.BUDGET -> {
            val limit =
                if (data == null) null
                else
                    effectiveBudgetRules(BudgetRules.decode(p[BudgetRules.key] ?: "[]"), day)
                        .find { it.categoryId == 0L && it.currency == code }
                        ?.limit
            views.setImageViewBitmap(
                R.id.widget_chart,
                budgetChart(current?.let { totals(it).expense }, limit, income, expense),
            )
        }
    }
    return views
}

private fun weeklyChart(day: LocalDate, values: LongArray?, accent: Int): Bitmap {
    val bmp = Bitmap.createBitmap(630, 128, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val pen =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 24f
        }
    val peak = values?.maxOrNull()?.coerceAtLeast(1) ?: 1L
    repeat(7) { i ->
        val x = 45f + i * 90f
        pen.color = 0x20ffffff
        canvas.drawRoundRect(x - 14, 4f, x + 14, 84f, 14f, 14f, pen)
        pen.color = accent
        val h = values?.get(i)?.let { it.toFloat() / peak * 80 } ?: 0f
        if (h > 0)
            canvas.drawRoundRect(x - 14, 84f - h.coerceAtLeast(7f), x + 14, 84f, 14f, 14f, pen)
        pen.color = if (i == 6) Color.WHITE else 0xffc6c4ca.toInt()
        canvas.drawText(
            if (i == 6) "今" else day.minusDays(6L - i).dayOfMonth.toString(),
            x,
            119f,
            pen,
        )
    }
    return bmp
}

private fun budgetChart(spent: Long?, limit: Long?, good: Int, over: Int): Bitmap {
    val bmp = Bitmap.createBitmap(240, 200, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val fraction = if (limit == null || spent == null) 0f else spent.toFloat() / limit
    val pen =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x25ffffff
            style = Paint.Style.STROKE
            strokeWidth = 16f
            strokeCap = Paint.Cap.ROUND
        }
    canvas.drawArc(35f, 16f, 205f, 186f, 135f, 270f, false, pen)
    pen.color = if (fraction > 1) over else good
    canvas.drawArc(35f, 16f, 205f, 186f, 135f, 270f * fraction.coerceIn(0f, 1f), false, pen)
    pen.style = Paint.Style.FILL
    pen.color = Color.WHITE
    pen.textAlign = Paint.Align.CENTER
    pen.textSize = 34f
    val label =
        when {
            spent == null -> "••••"
            limit == null -> "未设置"
            fraction > 9.99f -> "999%+"
            else -> "${(fraction*100).toInt()}%"
        }
    canvas.drawText(label, 120f, 112f, pen)
    pen.textSize = 24f
    canvas.drawText(if (fraction > 1) "已超支" else "本月已用", 120f, 190f, pen)
    return bmp
}

class TodayWidget : MonthWidget()

class QuickWidget : MonthWidget()

class WeekWidget : MonthWidget()

class BudgetWidget : MonthWidget()

class RecentWidget : MonthWidget()

open class MonthWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                widgetLock.withLock {
                    val day = LocalDate.now()
                    val style =
                        WidgetStyle.entries.first { it.receiver == this@MonthWidget.javaClass }
                    val views = runCatching {
                        val p = context.preferences.data.first()
                        val protection =
                            context.getSharedPreferences("amount_privacy", Context.MODE_PRIVATE)
                        val protected =
                            protection.contains("method") ||
                                protection.getBoolean("widgetConcealed", false) ||
                                protection.getBoolean("concealed", false)
                        val code =
                            p[BudgetRules.mainCurrencyKey]?.takeIf(Currencies::contains) ?: "CNY"
                        val summary =
                            if (style != WidgetStyle.QUICK && widgetMayShow(p, protected))
                                readData(context, day, code, style)
                            else null
                        widgetViews(context, p, style, day, code, summary)
                    }
                        .getOrElse {
                            widgetViews(context, emptyPreferences(), style, day, "CNY", null)
                        }
                    manager.updateAppWidget(ids, views)
                }
            } finally {
                result?.finish()
            }
        }
    }

    private suspend fun readData(
        context: Context,
        day: LocalDate,
        code: String,
        style: WidgetStyle,
    ): WidgetData {
        val store = Repository(context.applicationContext)
        try {
            return store.db.withTransaction {
                val rows =
                    store.dao.lightRows().filter {
                        it.currencyCode == code &&
                            when (style) {
                                WidgetStyle.RECENT -> true
                                WidgetStyle.WEEK ->
                                    it.date() >= day.minusDays(6) && it.date() <= day
                                else -> YearMonth.from(it.date()) == YearMonth.from(day)
                            }
                    }
                WidgetData(netEntries(rows, store.dao.journal()), store.dao.allCategories())
            }
        } finally {
            store.db.close()
        }
    }
}
