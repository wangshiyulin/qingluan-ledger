package com.qingluan.ledger

import android.content.Context
import android.util.AtomicFile
import androidx.datastore.preferences.core.*
import androidx.room.withTransaction
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Called under the ViewModel operation mutex. Recovery also runs before seeding. */
class LocalDataManager(private val context: Context, private val repository: Repository) {
    private val journal = AtomicFile(File(context.filesDir, "restore-journal.json"))
    private val avatar = AtomicFile(File(context.filesDir, "avatar.jpg"))

    private fun exists(file: AtomicFile) =
        file.baseFile.exists() || File(file.baseFile.path + ".bak").exists()

    private fun remove(file: AtomicFile) {
        file.delete()
        check(!exists(file)) { "无法清理恢复文件" }
    }

    private fun write(file: AtomicFile, bytes: ByteArray) {
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (e: Throwable) {
            file.failWrite(stream)
            throw e
        }
    }

    private suspend fun snapshot(): CompleteSnapshot {
        val prefs = context.preferences.data.first()
        val image =
            withContext(Dispatchers.IO) {
                if (exists(avatar)) avatar.openRead().use { it.readBytes() } else null
            }
        val p =
            PersonalBackup(
                prefs[stringPreferencesKey("nickname")] ?: "",
                prefs[stringPreferencesKey("theme")] ?: "system",
                appearanceFromPreferences(prefs),
                UiEffects(
                    prefs[booleanPreferencesKey("motion")] ?: true,
                    prefs[booleanPreferencesKey("haptics")] ?: true,
                ),
                image,
                Experience.decode(JSONObject(prefs[stringPreferencesKey("experience")] ?: "{}")),
                prefs[intPreferencesKey("trashRetentionDays")] ?: 30,
                prefs[stringPreferencesKey("searchPresets")] ?: "{}",
                prefs[BudgetRules.mainCurrencyKey] ?: "CNY",
                prefs[BudgetRules.key] ?: "[]",
                prefs[TagCatalog.key] ?: "[]",
                prefs[toolKey] ?: "{}",
                prefs[planKey] ?: "{}",
            )
        return repository.db.withTransaction {
            CompleteSnapshot(
                repository.dao.allCategories(),
                repository.dao.allEntries(),
                p,
                repository.dao.allTrash(),
                repository.dao.allRecurring(),
                repository.dao.allInstallments(),
                journal = repository.activeJournal(),
            )
        }
    }

    suspend fun export(): String {
        recover()
        val data = snapshot()
        return withContext(Dispatchers.Default) {
            CompleteBackup.encode(
                data.categories,
                data.entries,
                data.personal!!,
                data.trash,
                data.recurring,
                data.installments,
                data.journal,
            )
        }
    }

    internal suspend fun exportSelection(sections: Set<BackupSection>): String {
        recover()
        val data = snapshot()
        return withContext(Dispatchers.Default) { CompleteBackup.encodeSelection(data, sections) }
    }

    suspend fun importCsv(raw: String): CsvImportResult {
        val bills = withContext(Dispatchers.Default) { CsvImport.decode(raw) }
        recover()
        return CsvImport.apply(repository, bills)
    }

    suspend fun importBills(
        bills: List<CsvBill>,
        range: TransferRange,
        replace: Boolean,
        skipDuplicates: Boolean,
    ): CsvImportResult {
        recover()
        val old = snapshot()
        withContext(Dispatchers.IO) {
            write(
                journal,
                CompleteBackup.encode(
                        old.categories,
                        old.entries,
                        old.personal!!,
                        old.trash,
                        old.recurring,
                        old.installments,
                        old.journal,
                    )
                    .toByteArray(Charsets.UTF_8),
            )
        }
        try {
            val result =
                repository.db.withTransaction {
                    if (replace)
                        repository.dao
                            .allEntries()
                            .filter { range.contains(it) }
                            .forEach { row ->
                                require(
                                    old.journal.none { it.parent == entrySyncId(row) } &&
                                        row.accountId == null
                                ) {
                                    "选中范围含资金账户或退款报销记录，请改用合并恢复"
                                }
                                repository.dao.delete(row.id)
                            }
                    CsvImport.apply(repository, bills, skipDuplicates)
                }
            withContext(Dispatchers.IO) { remove(journal) }
            return result
        } catch (e: Throwable) {
            withContext(NonCancellable) {
                try {
                    apply(old)
                    withContext(Dispatchers.IO) { remove(journal) }
                } catch (rollback: Throwable) {
                    e.addSuppressed(rollback)
                }
            }
            throw e
        }
    }

    private suspend fun apply(data: CompleteSnapshot) {
        repository.db.withTransaction {
            checkJournal(
                data.journal,
                data.entries + data.trash.map { ArchiveJson.entry(JSONObject(it.entryJson)) },
            )
            repository.dao.clearJournal()
            data.journal.forEach { repository.dao.putMovement(it) }
            repository.dao.clearInstallments()
            repository.dao.clearRecurring()
            repository.dao.clearTrash()
            repository.dao.clear()
            repository.dao.clearCategories()
            data.categories.forEach { repository.dao.add(it) }
            data.entries.forEach { repository.dao.insert(it) }
            data.trash.forEach { repository.dao.addTrash(it) }
            data.recurring.forEach { repository.dao.addRecurring(it) }
            data.installments.forEach { repository.dao.addInstallment(it) }
            // Legacy bill-only restores replace category IDs but carry no tag-template ownership.
            if (data.personal == null)
                context.preferences.edit {
                    it.remove(TagCatalog.key)
                    it.remove(toolKey)
                    it.remove(planKey)
                }
            data.personal?.let { p ->
                withContext(Dispatchers.IO) {
                    if (p.avatar == null) remove(avatar) else write(avatar, p.avatar)
                }
                context.preferences.edit { prefs ->
                    prefs[stringPreferencesKey("experience")] = p.experience.json().toString()
                    prefs[intPreferencesKey("trashRetentionDays")] = p.trashRetentionDays
                    prefs[stringPreferencesKey("searchPresets")] = p.searchPresets
                    prefs[BudgetRules.mainCurrencyKey] = p.mainCurrency
                    prefs[BudgetRules.key] = p.budgets
                    prefs[TagCatalog.key] = p.managedTags
                    prefs[toolKey] = p.tools
                    prefs[planKey] = p.planning
                    prefs[stringPreferencesKey("nickname")] = p.nickname
                    prefs[stringPreferencesKey("theme")] = p.theme
                    prefs[stringPreferencesKey("palette")] = p.appearance.palette
                    prefs[stringPreferencesKey("fontSize")] = p.appearance.fontSize
                    prefs[intPreferencesKey("customFontPercent")] = p.appearance.customFontPercent
                    prefs[stringPreferencesKey("fontFamily")] = p.appearance.fontFamily
                    prefs[booleanPreferencesKey("motion")] = p.effects.motion
                    prefs[booleanPreferencesKey("haptics")] = p.effects.haptics
                    prefs.remove(booleanPreferencesKey("glass"))
                    prefs[longPreferencesKey("avatarRevision")] = System.nanoTime()
                }
            }
        }
    }

    suspend fun recover() =
        withContext(Dispatchers.IO) {
            if (exists(journal)) {
                val old = journal.openRead().use { CompleteBackup.decode(Backup.read(it)) }
                apply(old)
                remove(journal)
            }
        }

    internal suspend fun compareRestore(raw: String): RestoreComparison {
        recover()
        val local = snapshot()
        return withContext(Dispatchers.Default) {
            val incoming = CompleteBackup.decode(raw)
            RestoreComparison(local, incoming, mergeSnapshots(local, incoming))
        }
    }

    internal suspend fun merge(comparison: RestoreComparison, choices: Set<String>) {
        recover()
        val old = snapshot()
        require(sameSnapshot(old, comparison.local)) { "本机数据已变化，请关闭预览后重新比较" }
        val next =
            withContext(Dispatchers.Default) {
                mergeSnapshots(old, comparison.incoming, choices).snapshot.also {
                    // Enforce all backup limits and references before the first write.
                    CompleteBackup.decode(
                        CompleteBackup.encode(
                            it.categories,
                            it.entries,
                            it.personal!!,
                            it.trash,
                            it.recurring,
                            it.installments,
                            it.journal,
                        )
                    )
                }
            }
        restoreSnapshot(next, old)
    }

    suspend fun restore(raw: String) {
        val next = withContext(Dispatchers.Default) { CompleteBackup.decode(raw) }
        require(!next.selectionOnly) { "自选备份只能合并恢复" }
        recover()
        val old = snapshot()
        restoreSnapshot(next, old)
    }

    private suspend fun restoreSnapshot(next: CompleteSnapshot, old: CompleteSnapshot) {
        withContext(Dispatchers.IO) {
            write(
                journal,
                CompleteBackup.encode(
                        old.categories,
                        old.entries,
                        old.personal!!,
                        old.trash,
                        old.recurring,
                        old.installments,
                        old.journal,
                    )
                    .toByteArray(Charsets.UTF_8),
            )
        }
        try {
            apply(next)
            withContext(Dispatchers.IO) { remove(journal) }
        } catch (failure: Throwable) {
            withContext(NonCancellable) {
                try {
                    apply(old)
                    withContext(Dispatchers.IO) { remove(journal) }
                } catch (rollback: Throwable) {
                    failure.addSuppressed(rollback)
                }
            }
            throw failure
        }
    }
}
