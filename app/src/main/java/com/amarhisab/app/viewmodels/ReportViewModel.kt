package com.amarhisab.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amarhisab.app.data.database.TransactionTotals
import com.amarhisab.app.data.models.Business
import com.amarhisab.app.data.models.TransactionRecord
import com.amarhisab.app.data.models.TransactionType
import com.amarhisab.app.data.repositories.AppSettingsRepository
import com.amarhisab.app.data.repositories.TransactionRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar

enum class ReportPeriod {
    DAILY,
    MONTHLY,
    YEARLY,
    CUSTOM
}

/** One bar of the "last 7 days" chart: income of a single day. */
data class ReportDayIncome(
    val dayStartMillis: Long,
    val incomePoisha: Long
)

data class ReportUiState(
    val isLoading: Boolean = true,
    val businessId: Long? = null,
    val period: ReportPeriod = ReportPeriod.DAILY,
    /** Start of the selected period (inclusive), epoch milliseconds. */
    val rangeStartMillis: Long = 0L,
    /** End of the selected period (exclusive), epoch milliseconds. */
    val rangeEndMillis: Long = 0L,
    val totalIncomePoisha: Long = 0L,
    val totalExpensePoisha: Long = 0L,
    val netPoisha: Long = 0L,
    val transactionCount: Int = 0,
    /** Income of each of the last 7 days, oldest first, today last. */
    val last7Days: List<ReportDayIncome> = emptyList(),
    /** Transactions of the selected period, newest first. */
    val transactions: List<TransactionRecord> = emptyList()
)

private data class ReportSelection(
    val period: ReportPeriod = ReportPeriod.DAILY,
    /** Any moment inside the selected day / month / year. */
    val anchorMillis: Long = System.currentTimeMillis(),
    val customStartMillis: Long = startOfDay(System.currentTimeMillis()),
    val customEndMillis: Long = startOfDay(System.currentTimeMillis())
)

private data class ReportQuery(
    val business: Business?,
    val selection: ReportSelection
)

private data class ReportData(
    val businessId: Long?,
    val selection: ReportSelection,
    val rangeStartMillis: Long,
    val rangeEndMillis: Long,
    val totals: TransactionTotals?,
    val count: Int,
    val last7Days: List<ReportDayIncome>,
    val transactions: List<TransactionRecord>
)

private fun startOfDay(millis: Long): Long =
    Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

@OptIn(ExperimentalCoroutinesApi::class)
class ReportViewModel(
    appSettingsRepository: AppSettingsRepository,
    private val transactionRepository: TransactionRepository
) : ViewModel() {

    private val selection = MutableStateFlow(ReportSelection())

    val uiState: StateFlow<ReportUiState> =
        combine(
            appSettingsRepository.observeActiveBusiness(),
            selection
        ) { business, sel ->
            ReportQuery(business, sel)
        }.flatMapLatest { query ->
            val business = query.business
            val range = dateRange(query.selection)

            if (business == null) {
                flowOf(
                    ReportData(
                        businessId = null,
                        selection = query.selection,
                        rangeStartMillis = range.first,
                        rangeEndMillis = range.second,
                        totals = null,
                        count = 0,
                        last7Days = emptyList(),
                        transactions = emptyList()
                    )
                )
            } else {
                val last7Start = last7DaysStart()
                val tomorrow = startOfDay(System.currentTimeMillis()) + DAY_MILLIS

                combine(
                    transactionRepository.observeTotals(
                        business.id,
                        range.first,
                        range.second
                    ),
                    transactionRepository.observeCountInRange(
                        business.id,
                        range.first,
                        range.second
                    ),
                    transactionRepository.observeInRange(
                        business.id,
                        range.first,
                        range.second
                    ),
                    transactionRepository.observeInRange(
                        business.id,
                        last7Start,
                        tomorrow
                    )
                ) { totals, count, transactions, last7Transactions ->
                    ReportData(
                        businessId = business.id,
                        selection = query.selection,
                        rangeStartMillis = range.first,
                        rangeEndMillis = range.second,
                        totals = totals,
                        count = count,
                        last7Days = buildLast7Days(last7Transactions),
                        transactions = transactions
                    )
                }
            }
        }.let { dataFlow ->
            dataFlow
                .combine(selection) { data, sel ->
                    ReportUiState(
                        isLoading = false,
                        businessId = data.businessId,
                        period = sel.period,
                        rangeStartMillis = data.rangeStartMillis,
                        rangeEndMillis = data.rangeEndMillis,
                        totalIncomePoisha =
                            data.totals?.totalIncomePoisha ?: 0L,
                        totalExpensePoisha =
                            data.totals?.totalExpensePoisha ?: 0L,
                        netPoisha = data.totals?.netPoisha ?: 0L,
                        transactionCount = data.count,
                        last7Days = data.last7Days,
                        transactions = data.transactions
                    )
                }
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(5_000),
                    ReportUiState()
                )
        }

    fun showDailyReport() = selectPeriod(ReportPeriod.DAILY)

    fun showMonthlyReport() = selectPeriod(ReportPeriod.MONTHLY)

    fun selectPeriod(period: ReportPeriod) {
        selection.value = selection.value.copy(period = period)
    }

    /** Move the selected day / month / year one step back (-1) or forward (+1). */
    fun shiftPeriod(steps: Int) {
        val current = selection.value
        val calendar = Calendar.getInstance().apply {
            timeInMillis = current.anchorMillis
        }
        when (current.period) {
            ReportPeriod.DAILY ->
                calendar.add(Calendar.DAY_OF_MONTH, steps)
            ReportPeriod.MONTHLY ->
                calendar.add(Calendar.MONTH, steps)
            ReportPeriod.YEARLY ->
                calendar.add(Calendar.YEAR, steps)
            ReportPeriod.CUSTOM -> return
        }
        selection.value = current.copy(anchorMillis = calendar.timeInMillis)
    }

    /** Jump to the day / month / year containing [millis]. */
    fun selectAnchorDate(millis: Long) {
        selection.value = selection.value.copy(anchorMillis = millis)
    }

    /** Custom range; both dates are whole days, order does not matter. */
    fun setCustomRange(startMillis: Long, endMillis: Long) {
        val start = minOf(startOfDay(startMillis), startOfDay(endMillis))
        val end = maxOf(startOfDay(startMillis), startOfDay(endMillis))
        selection.value = selection.value.copy(
            period = ReportPeriod.CUSTOM,
            customStartMillis = start,
            customEndMillis = end
        )
    }

    private fun dateRange(sel: ReportSelection): Pair<Long, Long> {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = sel.anchorMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        return when (sel.period) {
            ReportPeriod.DAILY -> {
                val start = calendar.timeInMillis
                calendar.add(Calendar.DAY_OF_MONTH, 1)
                start to calendar.timeInMillis
            }

            ReportPeriod.MONTHLY -> {
                calendar.set(Calendar.DAY_OF_MONTH, 1)
                val start = calendar.timeInMillis
                calendar.add(Calendar.MONTH, 1)
                start to calendar.timeInMillis
            }

            ReportPeriod.YEARLY -> {
                calendar.set(Calendar.DAY_OF_YEAR, 1)
                val start = calendar.timeInMillis
                calendar.add(Calendar.YEAR, 1)
                start to calendar.timeInMillis
            }

            ReportPeriod.CUSTOM -> {
                val start = startOfDay(sel.customStartMillis)
                val endDay = startOfDay(sel.customEndMillis)
                val end = Calendar.getInstance().apply {
                    timeInMillis = endDay
                    add(Calendar.DAY_OF_MONTH, 1)
                }.timeInMillis
                start to end
            }
        }
    }

    private fun last7DaysStart(): Long {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = startOfDay(System.currentTimeMillis())
            add(Calendar.DAY_OF_MONTH, -6)
        }
        return calendar.timeInMillis
    }

    private fun buildLast7Days(
        transactions: List<TransactionRecord>
    ): List<ReportDayIncome> {
        val firstDay = last7DaysStart()
        return (0..6).map { offset ->
            val dayStart = Calendar.getInstance().apply {
                timeInMillis = firstDay
                add(Calendar.DAY_OF_MONTH, offset)
            }.timeInMillis
            val dayEnd = Calendar.getInstance().apply {
                timeInMillis = dayStart
                add(Calendar.DAY_OF_MONTH, 1)
            }.timeInMillis
            val income = transactions
                .filter {
                    it.type == TransactionType.INCOME &&
                        it.transactionDate >= dayStart &&
                        it.transactionDate < dayEnd
                }
                .sumOf { it.amountPoisha }
            ReportDayIncome(dayStartMillis = dayStart, incomePoisha = income)
        }
    }

    private companion object {
        const val DAY_MILLIS = 24L * 60L * 60L * 1000L
    }
}
