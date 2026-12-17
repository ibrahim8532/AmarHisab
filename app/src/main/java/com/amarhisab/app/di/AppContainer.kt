
package com.amarhisab.app.di

import android.content.Context
import com.amarhisab.app.data.database.AmarHisabDatabase
import com.amarhisab.app.data.database.AppSettingsDao
import com.amarhisab.app.data.database.BusinessDao
import com.amarhisab.app.data.database.CashbookDao
import com.amarhisab.app.data.database.CashbookAdjustmentDao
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
import com.amarhisab.app.data.repositories.CashbookAdjustmentRepository
import com.amarhisab.app.data.repositories.CashbookRepository
import com.amarhisab.app.data.repositories.CategoryRepository
import com.amarhisab.app.data.repositories.CustomerRepository
import com.amarhisab.app.data.repositories.DueRepository
import com.amarhisab.app.data.repositories.PaymentRepository
import com.amarhisab.app.data.repositories.ProductRepository
import com.amarhisab.app.data.repositories.SaleRepository
import com.amarhisab.app.data.repositories.TransactionRepository

class AppContainer(context: Context) {

    private val appContext: Context = context.applicationContext

    val database: AmarHisabDatabase by lazy {
        AmarHisabDatabase.getInstance(appContext)
    }

    // DAOs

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

    val cashbookAdjustmentDao: CashbookAdjustmentDao
        get() = database.cashbookAdjustmentDao()

    // Repositories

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

    val saleRepository: SaleRepository by lazy {
        SaleRepository(database, transactionRepository)
    }

    val cashbookRepository: CashbookRepository by lazy {
        CashbookRepository(database)
    }

    val cashbookAdjustmentRepository: CashbookAdjustmentRepository by lazy {
        CashbookAdjustmentRepository(cashbookAdjustmentDao)
    }
}
