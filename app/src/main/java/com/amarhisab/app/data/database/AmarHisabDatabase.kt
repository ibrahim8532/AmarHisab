
package com.amarhisab.app.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.amarhisab.app.data.models.AppSettings
import com.amarhisab.app.data.models.Business
import com.amarhisab.app.data.models.CashbookAdjustment
import com.amarhisab.app.data.models.Customer
import com.amarhisab.app.data.models.DueRecord
import com.amarhisab.app.data.models.ExpenseCategory
import com.amarhisab.app.data.models.IncomeCategory
import com.amarhisab.app.data.models.Payment
import com.amarhisab.app.data.models.Product
import com.amarhisab.app.data.models.SaleDraft
import com.amarhisab.app.data.models.SaleItem
import com.amarhisab.app.data.models.TransactionRecord

@Database(
    entities = [
        Business::class,
        Customer::class,
        IncomeCategory::class,
        ExpenseCategory::class,
        TransactionRecord::class,
        DueRecord::class,
        Payment::class,
        AppSettings::class,
        Product::class,
        SaleItem::class,
        CashbookAdjustment::class,
        SaleDraft::class
    ],
    version = 4,
    exportSchema = true
)
abstract class AmarHisabDatabase : RoomDatabase() {

    abstract fun businessDao(): BusinessDao
    abstract fun customerDao(): CustomerDao
    abstract fun incomeCategoryDao(): IncomeCategoryDao
    abstract fun expenseCategoryDao(): ExpenseCategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun dueRecordDao(): DueRecordDao
    abstract fun paymentDao(): PaymentDao
    abstract fun appSettingsDao(): AppSettingsDao
    abstract fun productDao(): ProductDao
    abstract fun saleItemDao(): SaleItemDao
    abstract fun cashbookDao(): CashbookDao
    abstract fun cashbookAdjustmentDao(): CashbookAdjustmentDao
    abstract fun saleDraftDao(): SaleDraftDao

    companion object {

        const val DATABASE_NAME = "amar_hisab.db"

        /** Keep in sync with the @Database version above. */
        const val CURRENT_VERSION = 4

        @Volatile
        private var instance: AmarHisabDatabase? = null

        /**
         * Version 1 -> 2:
         * Adds cashbook adjustments without deleting existing data.
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {

            override fun migrate(db: SupportSQLiteDatabase) {

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cashbook_adjustments` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `businessId` INTEGER NOT NULL,
                        `type` TEXT NOT NULL,
                        `amountPoisha` INTEGER NOT NULL,
                        `effectiveDate` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `deletedAt` INTEGER,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`businessId`)
                            REFERENCES `businesses`(`id`)
                            ON UPDATE NO ACTION
                            ON DELETE RESTRICT
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS
                    `index_cashbook_adjustments_businessId`
                    ON `cashbook_adjustments` (`businessId`)
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS
                    `index_cashbook_adjustments_businessId_effectiveDate`
                    ON `cashbook_adjustments` (`businessId`, `effectiveDate`)
                    """.trimIndent()
                )
            }
        }

        /**
 * Version 2 -> 3:
 * Adds business type without deleting existing business data.
 */
private val MIGRATION_2_3 = object : Migration(2, 3) {

    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            ALTER TABLE `businesses`
            ADD COLUMN `businessType` TEXT NOT NULL DEFAULT 'OTHER'
            """.trimIndent()
        )
    }
}


        /**
         * Version 3 -> 4:
         * Adds the batch sale draft table. Existing data is untouched;
         * a restored v3 backup runs this migration on first open.
         */
        private val MIGRATION_3_4 = object : Migration(3, 4) {

            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sale_drafts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `businessId` INTEGER NOT NULL,
                        `requestId` TEXT NOT NULL,
                        `isInProgress` INTEGER NOT NULL,
                        `payload` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`businessId`)
                            REFERENCES `businesses`(`id`)
                            ON UPDATE NO ACTION
                            ON DELETE RESTRICT
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS
                    `index_sale_drafts_businessId`
                    ON `sale_drafts` (`businessId`)
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS
                    `index_sale_drafts_businessId_isInProgress`
                    ON `sale_drafts` (`businessId`, `isInProgress`)
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AmarHisabDatabase {
            return instance ?: synchronized(this) {
                instance ?: build(context.applicationContext).also {
                    instance = it
                }
            }
        }

        /**
         * Closes the open database and forgets the instance.
         * Used by backup restore before the database file is replaced;
         * the app process restarts right after, so repositories never
         * keep using this closed instance.
         */
        fun closeInstance() {
            synchronized(this) {
                instance?.close()
                instance = null
            }
        }

        private fun build(
            appContext: Context
        ): AmarHisabDatabase {

            return Room.databaseBuilder(
                appContext,
                AmarHisabDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .addCallback(SeedCallback)
                // Never use fallbackToDestructiveMigration().
                // Financial records must not be erased.
                .build()
        }

        private object SeedCallback : RoomDatabase.Callback() {

            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)

                db.execSQL(
                    "INSERT OR IGNORE INTO app_settings " +
                        "(id, activeBusinessId, languageCode, themeMode, lastBackupAt) " +
                        "VALUES (1, NULL, 'bn', 'SYSTEM', NULL)"
                )
            }
        }
    }
}
