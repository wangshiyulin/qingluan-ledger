package com.qingluan.ledger

import androidx.datastore.preferences.core.*

data class PersonalBackup(
    val nickname: String = "",
    val theme: String = "system",
    val appearance: AppAppearance = AppAppearance(),
    val effects: UiEffects = UiEffects(),
    val avatar: ByteArray? = null,
    val experience: Experience = Experience(),
    val trashRetentionDays: Int = 30,
    val searchPresets: String = "{}",
    val mainCurrency: String = "CNY",
    val budgets: String = "[]",
    val managedTags: String = "[]",
    val tools: String = "{}",
    val planning: String = "{}",
)

internal enum class BackupSection(val label: String) {
    BILLS("账单与分类"),
    TRASH("回收站"),
    RECURRING("周期账单"),
    INSTALLMENTS("分期账单"),
    BUDGETS("预算"),
    TAGS("标签模板"),
    PROFILE("资料与应用设置"),
}

data class CompleteSnapshot(
    val categories: List<Category>,
    val entries: List<Entry>,
    val personal: PersonalBackup?,
    val trash: List<TrashRecord> = emptyList(),
    val recurring: List<RecurringBill> = emptyList(),
    val installments: List<InstallmentPlan> = emptyList(),
    val selectionOnly: Boolean = false,
    val includesProfile: Boolean = false,
    val journal: List<Movement> = emptyList(),
)
