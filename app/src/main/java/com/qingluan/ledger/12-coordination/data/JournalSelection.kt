package com.qingluan.ledger

import org.json.JSONObject

internal fun CompleteSnapshot.selectedJournal(sections: Set<BackupSection>): List<Movement> {
    val active = BackupSection.BILLS in sections
    val ids = hashSetOf<String>()
    if (active) entries.mapTo(ids, ::entrySyncId)
    val archived =
        if (BackupSection.TRASH in sections)
            trash.map { ArchiveJson.entry(JSONObject(it.entryJson)) }
        else emptyList()
    archived.mapTo(ids, ::entrySyncId)
    val links = journal.filter { it.kind in linkedKinds && it.parent in ids }
    val accounts = buildSet {
        addAll(archived.mapNotNull { it.accountId })
        addAll(links.map { it.source })
        if (BackupSection.RECURRING in sections) addAll(recurring.mapNotNull { it.accountId })
        if (BackupSection.INSTALLMENTS in sections) addAll(installments.mapNotNull { it.accountId })
    }
    return journal.filter {
        if (it.kind in linkedKinds) it.parent in ids
        else active || (it.kind == "account" && it.uid in accounts)
    }
}
