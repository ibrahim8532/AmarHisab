package com.amarhisab.app.di

import android.content.Context
import com.amarhisab.app.data.database.AmarHisabDatabase
import com.amarhisab.app.data.database.AppSettingsDao
import com.amarhisab.app.data.database.BusinessDao
import com.amarhisab.app.data.database.CustomerDao
import com.amarhisab.app.data.database.DueRecordDao
import com.amarhisab.app.data.database.ExpenseCategoryDao
import com.amarhisab.app.data.database.IncomeCategoryDao
import com.amarhisab.app.data.database.PaymentDao
import com.amarhisab.app.data.database.TransactionDao

/**
 * Manual dependency container. Created once by AmarHisabApp.
 *
 * It only ever uses the application context (never an Activity), and it gets the
 * database from AmarHisabDatabase.getInstance, so there is exactly one database.
 * The database file is opened lazily on first use, which keeps app start-up fast.
 *
 * Repositories (Section 2D) will be added here.
 */
class AppContainer(context: Context) {

    private val appContext: Context = context.applicationContext

    val database: AmarHisabDatabase by lazy {
        AmarHisabDatabase.getInstance(appContext)
    }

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
}