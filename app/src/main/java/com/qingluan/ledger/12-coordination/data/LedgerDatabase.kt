package com.qingluan.ledger

import androidx.datastore.preferences.core.*
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.*
import org.json.*

@Database(
    entities =
        [
            Entry::class,
            Movement::class,
            ReceiptPart::class,
            Category::class,
            TrashRecord::class,
            RecurringBill::class,
            InstallmentPlan::class,
        ],
    version = 10,
    exportSchema = true,
)
abstract class LedgerDb : RoomDatabase() {
    abstract fun dao(): LedgerDao

    companion object {
        val MIGRATION_9_10 =
            object : Migration(9, 10) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "ALTER TABLE journal ADD COLUMN accountType TEXT NOT NULL DEFAULT ''"
                    )
                    db.execSQL("ALTER TABLE journal ADD COLUMN lastFour TEXT NOT NULL DEFAULT ''")
                    db.execSQL(
                        "ALTER TABLE journal ADD COLUMN trackBalance INTEGER NOT NULL DEFAULT 1"
                    )
                    db.execSQL("ALTER TABLE journal ADD COLUMN badge TEXT NOT NULL DEFAULT ''")
                    db.execSQL("ALTER TABLE journal ADD COLUMN pearl INTEGER NOT NULL DEFAULT 0")
                }
            }
        val MIGRATION_8_9 =
            object : Migration(8, 9) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE receipt_parts (bill INTEGER NOT NULL, part INTEGER NOT NULL, payload TEXT NOT NULL, PRIMARY KEY(bill,part), FOREIGN KEY(bill) REFERENCES transactions(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
                    )
                    db.execSQL(
                        "WITH RECURSIVE parts(bill,part) AS (SELECT id,0 FROM transactions WHERE receipt<>'' UNION ALL SELECT bill,part+1 FROM parts JOIN transactions ON id=bill WHERE length(receipt)>(part+1)*262144) INSERT INTO receipt_parts SELECT bill,part,substr(receipt,1+part*262144,262144) FROM parts JOIN transactions ON id=bill"
                    )
                    db.query(
                            "SELECT COUNT(*) FROM transactions WHERE receipt<>'' AND receipt<>COALESCE((SELECT group_concat(payload,'') FROM (SELECT payload FROM receipt_parts WHERE bill=transactions.id ORDER BY part)),'')"
                        )
                        .use { check(it.moveToFirst() && it.getInt(0) == 0) { "票据迁移校验失败" } }
                    db.execSQL("UPDATE transactions SET receipt='1' WHERE receipt<>''")
                    for (table in listOf("transactions", "recurring_bills", "installment_plans")) db
                        .execSQL("ALTER TABLE $table ADD COLUMN accountId TEXT")
                    db.execSQL(
                        "CREATE TABLE journal (uid TEXT NOT NULL PRIMARY KEY,kind TEXT NOT NULL,currency TEXT NOT NULL,amount INTEGER NOT NULL,name TEXT NOT NULL,source TEXT NOT NULL,target TEXT NOT NULL,received INTEGER NOT NULL,parent TEXT NOT NULL,due TEXT NOT NULL,time INTEGER NOT NULL,closed INTEGER NOT NULL,position INTEGER NOT NULL,iconKey TEXT NOT NULL,colorKey TEXT NOT NULL)"
                    )
                    for (key in listOf("parent", "source", "target")) db.execSQL(
                        "CREATE INDEX index_journal_$key ON journal($key)"
                    )
                }
            }
        val MIGRATION_7_8 =
            object : Migration(7, 8) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "ALTER TABLE categories ADD COLUMN colorKey TEXT NOT NULL DEFAULT 'auto'"
                    )
                }
            }

        val MIGRATION_6_7 =
            object : Migration(6, 7) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "ALTER TABLE categories ADD COLUMN excludeStats INTEGER NOT NULL DEFAULT 0"
                    )
                }
            }

        val MIGRATION_5_6 =
            object : Migration(5, 6) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    listOf("transactions", "recurring_bills", "installment_plans").forEach { table
                        ->
                        db.execSQL("ALTER TABLE $table ADD COLUMN syncId TEXT NOT NULL DEFAULT ''")
                    }
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS index_transactions_syncId ON transactions(syncId)"
                    )
                }
            }

        val MIGRATION_4_5 =
            object : Migration(4, 5) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS installment_plans (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, categoryId INTEGER NOT NULL, currencyCode TEXT NOT NULL, principal INTEGER NOT NULL, fee INTEGER NOT NULL, terms INTEGER NOT NULL, paidTerms INTEGER NOT NULL, nextDate TEXT NOT NULL, anchorDay INTEGER NOT NULL, enabled INTEGER NOT NULL, note TEXT NOT NULL, FOREIGN KEY(categoryId) REFERENCES categories(id) ON UPDATE NO ACTION ON DELETE RESTRICT)"
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS index_installment_plans_categoryId ON installment_plans(categoryId)"
                    )
                }
            }
        val MIGRATION_3_4 =
            object : Migration(3, 4) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS trash_entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, entryJson TEXT NOT NULL, categoryName TEXT NOT NULL, iconKey TEXT NOT NULL, deletedAt INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS index_trash_entries_deletedAt ON trash_entries(deletedAt)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS recurring_bills (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, type TEXT NOT NULL, amount INTEGER NOT NULL, currencyCode TEXT NOT NULL, categoryId INTEGER NOT NULL, note TEXT NOT NULL, nextDate TEXT NOT NULL, frequency TEXT NOT NULL, interval INTEGER NOT NULL, anchorDay INTEGER NOT NULL, anchorMonth INTEGER NOT NULL, enabled INTEGER NOT NULL, FOREIGN KEY(categoryId) REFERENCES categories(id) ON UPDATE NO ACTION ON DELETE RESTRICT)"
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS index_recurring_bills_categoryId ON recurring_bills(categoryId)"
                    )
                }
            }
        val MIGRATION_2_3 =
            object : Migration(2, 3) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE transactions ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
                    db.execSQL(
                        "ALTER TABLE transactions ADD COLUMN receipt TEXT NOT NULL DEFAULT ''"
                    )
                }
            }
        val MIGRATION_1_2 =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "ALTER TABLE transactions ADD COLUMN currencyCode TEXT NOT NULL DEFAULT 'CNY'"
                    )
                }
            }
    }
}
