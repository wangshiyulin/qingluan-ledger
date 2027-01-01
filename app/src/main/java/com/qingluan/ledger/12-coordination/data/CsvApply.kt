package com.qingluan.ledger

import androidx.room.withTransaction

suspend fun CsvImport.apply(
    repository: Repository,
    bills: List<CsvBill>,
    skipDuplicates: Boolean = true,
): CsvImportResult =
    repository.db.withTransaction {
        val categories = repository.dao.allCategories().toMutableList()
        val accounts = repository.dao.journal().accounts().associateBy { it.uid }
        require(
            bills.all {
                it.accountId == null || accounts[it.accountId]?.currency == it.currency
            }
        ) {
            "账户币种不匹配"
        }
        val existing = repository.dao.allEntries()
        val duplicates = duplicateFlags(categories, existing, bills)
        val sums =
            existing.groupBy { it.currencyCode }.mapValues { totals(it.value) }.toMutableMap()
        var added = 0
        var skipped = 0
        bills.forEachIndexed { index, bill ->
            var category = categories.find { it.type == bill.type && it.name == bill.category }
            if (category == null) {
                require(categories.size < 5000) { "分类数量超过限制" }
                val next =
                    Category(
                        name = bill.category,
                        type = bill.type,
                        sortOrder =
                            (categories.filter { it.type == bill.type }.maxOfOrNull { it.sortOrder }
                                ?: -1) + 1,
                    )
                category = next.copy(id = repository.dao.add(next))
                categories.add(category)
            }
            if ((skipDuplicates || bill.externalId != null) && duplicates[index]) skipped++
            else {
                val total = sums[bill.currency] ?: Totals(0, 0)
                sums[bill.currency] =
                    if (bill.type == "INCOME")
                        total.copy(income = Math.addExact(total.income, bill.amount))
                    else total.copy(expense = Math.addExact(total.expense, bill.amount))
                repository.dao.insert(
                    Entry(
                        type = bill.type,
                        amount = bill.amount,
                        categoryId = category.id,
                        occurredAt = bill.occurredAt,
                        note = bill.note,
                        tags = bill.tags,
                        receipt = bill.receipt,
                        accountId = bill.accountId,
                        syncId = bill.externalId ?: java.util.UUID.randomUUID().toString(),
                        currencyCode = bill.currency,
                    )
                )
                require(existing.size + added + 1 <= 100000) { "账单数量超过限制" }
                added++
            }
        }
        CsvImportResult(added, skipped)
    }
