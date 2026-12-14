
package com.amarhisab.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amarhisab.app.data.database.TransactionTotals
import com.amarhisab.app.data.models.Business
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
    MONTHLY
}

data class ReportUiState(
    val isLoading: Boolean = true,
    val businessId: Long? = null,
    val period: ReportPeriod = ReportPeriod.DAILY,
    val totalIncomePoisha: Long = 0L,
    val totalExpensePoisha: Long = 0L,
    val netPoisha: Long = 0L,
    val transactionCount: Int = 0
)

private data class ReportQuery(
    val business: Business?,
    val period: ReportPeriod
)

private data class ReportData(
    val businessId: Long?,
    val period: ReportPeriod,
    val totals: TransactionTotals?,
    val count: Int
)

@OptIn(ExperimentalCoroutinesApi::class)
class ReportViewModel(
    appSettingsRepository: AppSettingsRepository,
    private val transactionRepository: TransactionRepository
) : ViewModel() {

    private val selectedPeriod =
        MutableStateFlow(ReportPeriod.DAILY)

    val uiState: StateFlow<ReportUiState> =
        combine(
            appSettingsRepository.observeActiveBusiness(),
            selectedPeriod
        ) { business, period ->
            ReportQuery(business, period)
        }.flatMapLatest { query ->
            val business = query.business

            if (business == null) {
                flowOf(
                    ReportData(
                        businessId = null,
                        period = query.period,
                        totals = null,
                        count = 0
                    )
                )
            } else {
                val range = dateRange(query.period)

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
                    )
                ) { totals, count ->
                    ReportData(
                        businessId = business.id,
                        period = query.period,
                        totals = totals,
                        count = count
                    )
                }
            }
        }.let { dataFlow ->
            dataFlow
                .combine(selectedPeriod) { data, period ->
                    ReportUiState(
                        isLoading = false,
                        businessId = data.businessId,
                        period = period,
                        totalIncomePoisha =
                            data.totals?.totalIncomePoisha ?: 0L,
                        totalExpensePoisha =
                            data.totals?.totalExpensePoisha ?: 0L,
                        netPoisha = data.totals?.netPoisha ?: 0L,
                        transactionCount = data.count
                    )
                }
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(5_000),
                    ReportUiState()
                )
        }

    fun showDailyReport() {
        selectedPeriod.value = ReportPeriod.DAILY
    }

    fun showMonthlyReport() {
        selectedPeriod.value = ReportPeriod.MONTHLY
    }

    private fun dateRange(period: ReportPeriod): Pair<Long, Long> {
        val calendar = Calendar.getInstance()

        when (period) {
            ReportPeriod.DAILY -> {
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)

                val start = calendar.timeInMillis

                calendar.add(Calendar.DAY_OF_MONTH, 1)

                return start to calendar.timeInMillis
            }

            ReportPeriod.MONTHLY -> {
                calendar.set(Calendar.DAY_OF_MONTH, 1)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)

                val start = calendar.timeInMillis

                calendar.add(Calendar.MONTH, 1)

                return start to calendar.timeInMillis
            }
        }
    }
}
