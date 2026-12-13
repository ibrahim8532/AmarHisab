package com.amarhisab.app.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.amarhisab.app.data.models.AppSettings
import com.amarhisab.app.data.models.Business
import com.amarhisab.app.data.models.Customer
import com.amarhisab.app.data.models.DueRecord
import com.amarhisab.app.data.models.ExpenseCategory
import com.amarhisab.app.data.models.IncomeCategory
import com.amarhisab.app.data.models.Payment
import com.amarhisab.app.data.models.Product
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
        SaleItem::class
    ],
    version = 1,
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

    companion object {
        const val DATABASE_NAME = "amar_hisab.db"

        @Volatile
        private var instance: AmarHisabDatabase? = null

        /** Returns the one shared database. Safe to call from any thread. */
        fun getInstance(context: Context): AmarHisabDatabase {
            return instance ?: synchronized(this) {
                instance ?: build(context.applicationContext).also { instance = it }
            }
        }

        private fun build(appContext: Context): AmarHisabDatabase {
            return Room.databaseBuilder(
                appContext,
                AmarHisabDatabase::class.java,
                DATABASE_NAME
            )
                .addCallback(SeedCallback)
                // Never add fallbackToDestructiveMigration(): it would wipe financial data.
                .build()
        }

        /** Creates the single settings row the first time the database file is created. */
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