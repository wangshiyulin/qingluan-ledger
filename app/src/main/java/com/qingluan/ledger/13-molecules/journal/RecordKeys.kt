package com.qingluan.ledger

internal fun entrySyncId(e: Entry) = stableSyncId(e.syncId, "entry:${e.id}:${e.createdAt}")

internal fun recurringSyncId(r: RecurringBill) =
    stableSyncId(r.syncId, "recurring:${r.id}:${r.name}:${r.currencyCode}")

internal fun installmentSyncId(p: InstallmentPlan) =
    stableSyncId(p.syncId, "installment:${p.id}:${p.name}:${p.currencyCode}")
