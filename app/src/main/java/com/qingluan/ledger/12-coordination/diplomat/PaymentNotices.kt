package com.qingluan.ledger

import android.app.*
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.security.MessageDigest
import java.util.UUID

internal const val PAYMENT_ACTION = "com.qingluan.ledger.action.PAYMENT"
internal const val PAYMENT_CHANNEL = "payment-prompt"
private const val Lifetime = 86400000L
private val sources = mapOf("com.tencent.mm" to "微信支付", "com.eg.android.AlipayGphone" to "支付宝")
private val titles =
    Regex("""^(微信支付|支付宝|支付宝支付|支付成功|付款成功|扣款成功|微信支付凭证|支付凭证|付款凭证|消费提醒|支付宝通知)(?:[：: ]|$)""")
private val success = Regex("""支付成功|付款成功|扣款成功|成功付款|成功支付|已付款|已支付|已扣款|支付凭证|付款凭证|付款金额|支付金额|消费金额""")
private val excluded =
    Regex(
        """退款|退回|收款|收到|入账|到账|收入|转账|红包|失败|取消|撤销|待支付|验证码|申请|代付|免密协议|还款|充值|余额|外币|美元|日元|港币|优惠券|[?？]"""
    )
private val price =
    Regex(
        """(?<![\d.,+-])(?:[¥￥]\s*((?:\d{1,3}(?:,\d{3})+|\d+)(?:\.\d{1,2})?)(?![\d.,])|((?:\d{1,3}(?:,\d{3})+|\d+)(?:\.\d{1,2})?)\s*元)"""
    )

internal fun paymentCents(pkg: String, title: String, body: String): Long? {
    if (
        pkg !in sources ||
            title.length > 80 ||
            body.length > 512 ||
            !titles.containsMatchIn(title.trim())
    )
        return null
    if (pkg == "com.tencent.mm" && !title.startsWith("微信支付")) return null
    val text = "$title $body"
    if (excluded.containsMatchIn(text) || !success.containsMatchIn(text)) return null
    val match = price.findAll(text).singleOrNull() ?: return null
    return Money.parse((match.groupValues[1] + match.groupValues[2]).replace(",", ""), "CNY")
}

internal data class PaymentDraft(
    val id: String,
    val source: String,
    val amount: Long,
    val time: Long,
)

private fun Context.promptPrefs() = getSharedPreferences("payment-prompts", Context.MODE_PRIVATE)

internal fun Context.paymentEnabled() = promptPrefs().getBoolean("enabled", false)

internal fun Context.listenerGranted() =
    getSystemService(NotificationManager::class.java)!!.isNotificationListenerAccessGranted(
        ComponentName(this, PaymentListener::class.java)
    )

internal fun Context.setPaymentEnabled(enabled: Boolean) {
    val p = promptPrefs()
    if (enabled) p.edit().putBoolean("enabled", true).apply()
    else {
        p.edit().clear().apply()
        val manager = getSystemService(NotificationManager::class.java)!!
        manager.activeNotifications
            .filter { it.notification.channelId == PAYMENT_CHANNEL }
            .forEach { manager.cancel(it.tag, it.id) }
    }
}

// Only ticket digests and expiration times are persisted. No notification text or amounts on disk.
private fun digest(value: String) =
    android.util.Base64.encodeToString(
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray()),
        android.util.Base64.NO_WRAP,
    )

internal fun Context.paymentDraft(ticket: String): PaymentDraft? {
    if (ticket.length !in 40..160 || !paymentEnabled() || !listenerGranted()) return null
    val parts = ticket.split('|')
    if (parts.size != 4) return null
    val now = System.currentTimeMillis()
    val t = parts[3].toLongOrNull() ?: return null
    if (now - t !in 0..Lifetime || promptPrefs().getLong(digest(ticket), 0L) <= now) return null
    return PaymentDraft(
        parts[0],
        sources[parts[1]] ?: return null,
        parts[2].toLongOrNull()?.takeIf { it > 0 } ?: return null,
        t,
    )
}

internal fun Context.discardPayment(ticket: String) {
    promptPrefs().edit().remove(digest(ticket)).apply()
}

class PaymentListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (
            sbn.packageName !in sources ||
                sbn.user != android.os.Process.myUserHandle() ||
                !paymentEnabled()
        )
            return
        val n = sbn.notification
        if (
            n.flags and Notification.FLAG_GROUP_SUMMARY != 0 ||
                n.category == Notification.CATEGORY_MESSAGE ||
                n.extras.containsKey(Notification.EXTRA_MESSAGES)
        )
            return
        val now = System.currentTimeMillis()
        if (now - sbn.postTime !in 0..120000L) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (!manager.areNotificationsEnabled()) return
        val title = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
        val body =
            (n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                    ?: n.extras.getCharSequence(Notification.EXTRA_TEXT))
                ?.toString() ?: return
        val cents = paymentCents(sbn.packageName, title, body) ?: return
        val prefs = promptPrefs()
        val event = digest(sbn.key + "|" + cents)
        if (prefs.getLong(event, 0L) > now) return
        val id = UUID.randomUUID().toString()
        val ticket = listOf(id, sbn.packageName, cents, sbn.postTime).joinToString("|")
        val component = packageManager.getLaunchIntentForPackage(packageName)?.component ?: return
        val intent =
            Intent(PAYMENT_ACTION)
                .setComponent(component)
                .setIdentifier(id)
                .putExtra("ticket", ticket)
        val pending =
            PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE,
            )
        manager.createNotificationChannel(
            NotificationChannel(PAYMENT_CHANNEL, "支付后记账", NotificationManager.IMPORTANCE_HIGH)
        )
        val notice =
            Notification.Builder(this, PAYMENT_CHANNEL)
                .setSmallIcon(R.drawable.ic_reminder)
                .setContentTitle("要记下这笔支出吗？")
                .setContentText("点击核对金额和分类")
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setTimeoutAfter(Lifetime)
                .setVisibility(Notification.VISIBILITY_SECRET)
                .build()
        val edit = prefs.edit()
        prefs.all.forEach { (key, value) -> if (value is Long && value <= now) edit.remove(key) }
        edit.putLong(event, now + 60000L).putLong(digest(ticket), now + Lifetime).apply()
        try {
            manager.notify(id, 1, notice)
        } catch (_: SecurityException) {
            discardPayment(ticket)
        }
    }
}
