
package com.amarhisab.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amarhisab.app.data.database.SaleHistoryRow
import com.amarhisab.app.data.repositories.AppSettingsRepository
import com.amarhisab.app.data.repositories.SaleRepository
import java.util.Calendar
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class SaleHistoryUiState(
    val isLoading: Boolean = true,
    val businessId: Long? = null,
    val sales: List<SaleHistoryRow> = emptyList()
) {
    val hasSales: Boolean
        get() = sales.isNotEmpty()
}

@OptIn(ExperimentalCoroutinesApi::class)
class SaleHistoryViewModel(
    private val appSettingsRepository: AppSettingsRepository,
    private val saleRepository: SaleRepository
) : ViewModel() {

    val uiState: StateFlow<SaleHistoryUiState> =
        appSettingsRepository.observeActiveBusiness()
            .flatMapLatest { business ->
                if (business == null) {
                    flowOf(SaleHistoryUiState(isLoading = false))
                } else {
                    val start = todayStartMillis()
                    val end = tomorrowStartMillis()

                    saleRepository.observeSalesInRange(
                        businessId = business.id,
                        startMillis = start,
                        endMillis = end
                    ).map { sales ->
                        SaleHistoryUiState(
                            isLoading = false,
                            businessId = business.id,
                            sales = sales
                        )
                    }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = SaleHistoryUiState()
            )
}

private fun todayStartMillis(): Long {
    return Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

private fun tomorrowStartMillis(): Long {
    return Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
