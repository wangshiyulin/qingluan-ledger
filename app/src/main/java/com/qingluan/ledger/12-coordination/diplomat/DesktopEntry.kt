package com.qingluan.ledger

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Launcher shortcuts only open destinations after the app unlocks. */
object DesktopEntry {
    const val expenseAction = "com.qingluan.ledger.action.ADD_EXPENSE"
    const val incomeAction = "com.qingluan.ledger.action.ADD_INCOME"
    val enabledKey = booleanPreferencesKey("desktopQuickEntry")
    const val transferAction = "com.qingluan.ledger.action.TRANSFER"
    const val searchAction = "com.qingluan.ledger.action.SEARCH"

    private data class Shortcut(
        val id: String,
        val type: String,
        val action: String,
        val label: Int,
        val icon: Int,
    )

    private val entries =
        listOf(
            Shortcut(
                "quick_expense",
                "EXPENSE",
                expenseAction,
                R.string.desktop_entry_expense,
                R.drawable.shortcut_expense,
            ),
            Shortcut(
                "quick_income",
                "INCOME",
                incomeAction,
                R.string.desktop_entry_income,
                R.drawable.shortcut_income,
            ),
            Shortcut(
                "quick_transfer",
                "TRANSFER",
                transferAction,
                R.string.desktop_entry_transfer,
                R.drawable.shortcut_transfer,
            ),
            Shortcut(
                "quick_search",
                "SEARCH",
                searchAction,
                R.string.desktop_entry_search,
                R.drawable.shortcut_search,
            ),
        )
    private val ids = entries.map { it.id }

    fun parse(intent: Intent?): String? = entries.firstOrNull { it.action == intent?.action }?.type

    fun configure(context: Context, enabled: Boolean) {
        val manager =
            context.getSystemService(ShortcutManager::class.java) ?: error("当前系统不支持桌面快捷记账")
        if (enabled) {
            val available =
                entries.take(manager.maxShortcutCountPerActivity.takeIf { it > 0 } ?: entries.size)
            if (manager.dynamicShortcuts.map { it.id }.toSet() != available.map { it.id }.toSet()) {
                val shortcuts = available.mapIndexed { rank, item ->
                    ShortcutInfo.Builder(context, item.id)
                        .setShortLabel(context.getString(item.label))
                        .setIcon(Icon.createWithResource(context, item.icon))
                        .setIntent(
                            Intent()
                                .setComponent(
                                    requireNotNull(
                                        context.packageManager
                                            .getLaunchIntentForPackage(context.packageName)
                                            ?.component
                                    )
                                )
                                .setAction(item.action)
                        )
                        .setRank(rank)
                        .build()
                }
                check(manager.setDynamicShortcuts(shortcuts)) { "系统暂时无法更新快捷方式，请稍后再试" }
            }
            manager.enableShortcuts(ids)
        } else {
            manager.removeDynamicShortcuts(ids)
            manager.disableShortcuts(ids, "已关闭桌面快捷记账")
        }
    }

    suspend fun setEnabled(context: Context, enabled: Boolean) {
        val previous = context.preferences.data.first()[enabledKey] ?: false
        withContext(Dispatchers.IO) { configure(context, enabled) }
        try {
            context.preferences.edit { it[enabledKey] = enabled }
        } catch (error: Exception) {
            withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                runCatching { configure(context, previous) }
            }
            throw error
        }
    }
}
