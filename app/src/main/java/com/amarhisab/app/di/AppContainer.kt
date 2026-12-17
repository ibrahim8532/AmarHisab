package com.amarhisab.app.di

import android.content.Context
import com.amarhisab.app.data.database.AmarHisabDatabase
import com.amarhisab.app.data.database.AppSettingsDao
import com.amarhisab.app.data.database.BusinessDao
import com.amarhisab.app.data.database.CashbookDao
import com.amarhisab.app.data.database.CustomerDao
import com.amarhisab.app.data.database.DueRecordDao
import com.amarhisab.app.data.database.ExpenseCategoryDao
import com.amarhisab.app.data.database.IncomeCategoryDao
import com.amarhisab.app.data.database.PaymentDao
import com.amarhisab.app.data.database.ProductDao
import com.amarhisab.app.data.database.SaleItemDao
import com.amarhisab.app.data.database.TransactionDao
import com.amarhisab.app.data.repositories.AppSettingsRepository
import com.amarhisab.app.data.repositories.BusinessRepository
import com.amarhisab.app.data.repositories.CashbookRepository
import com.amarhisab.app.data.repositories.CategoryRepository
import com.amarhisab.app.data.repositories.CustomerRepository
import com.amarhisab.app.data.repositories.DueRepository
import com.amarhisab.app.data.repositories.PaymentRepository
import com.amarhisab.app.data.repositories.ProductRepository
import com.amarhisab.app.data.repositories.SaleRepository
import com.amarhisab.app.data.repositories.TransactionRepository

/**
 * Manual dependency container. Created once by AmarHisabApp.
 *
 * It only ever uses the application context (never an Activity), and it gets the
 * database from AmarHisabDatabase.getInstance, so there is exactly one database.
 * The database file and every repository are created lazily on first use, which
 * keeps app start-up fast. Every repository receives this same database instance;
 * their IO dispatcher and clock use the defaults defined in each repository.
 */
class AppContainer(context: Context) {

    private val appContext: Context = context.applicationContext

    val database: AmarHisabDatabase by lazy {
        AmarHisabDatabase.getInstance(appContext)
    }

    // ---------- DAOs ----------

    val businessDao: BusinessDao
        get() = database.businessDao()

    val customerDao: CustomerDao
        get() = database.customerDao()

    val incomeCategoryDao: IncomeCategoryDao
        get() = database.incomeCategoryDao()

    val expenseCategoryDao: ExpenseCategoryDao
        get() = database.expenseCategoryDao()

    val transactionDao: TransactionDao
        get() = database.transactionDao()

    val dueRecordDao: DueRecordDao
        get() = database.dueRecordDao()

    val paymentDao: PaymentDao
        get() = database.paymentDao()

    val appSettingsDao: AppSettingsDao
        get() = database.appSettingsDao()

    val productDao: ProductDao
        get() = database.productDao()

    val saleItemDao: SaleItemDao
        get() = database.saleItemDao()

    val cashbookDao: CashbookDao
        get() = database.cashbookDao()

    // ---------- Repositories (used by ViewModels) ----------

    val businessRepository: BusinessRepository by lazy {
        BusinessRepository(database)
    }

    val appSettingsRepository: AppSettingsRepository by lazy {
        AppSettingsRepository(database)
    }

    val customerRepository: CustomerRepository by lazy {
        CustomerRepository(database)
    }

    val categoryRepository: CategoryRepository by lazy {
        CategoryRepository(database)
    }

    val transactionRepository: TransactionRepository by lazy {
        TransactionRepository(database)
    }

    val dueRepository: DueRepository by lazy {
        DueRepository(database)
    }

    val paymentRepository: PaymentRepository by lazy {
        PaymentRepository(database)
    }

    val productRepository: ProductRepository by lazy {
        ProductRepository(database)
    }

    /** Saves a sale as an income plus its product line, using the shared transactionRepository. */
    val saleRepository: SaleRepository by lazy {
        SaleRepository(database, transactionRepository)
    }

    /** Read-only cash-in / cash-out calculated from transactions and payments. */
    val cashbookRepository: CashbookRepository by lazy {
        CashbookRepository(database)
    }
}