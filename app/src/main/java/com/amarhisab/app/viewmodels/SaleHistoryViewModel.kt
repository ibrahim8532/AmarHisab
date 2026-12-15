
package com.amarhisab.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amarhisab.app.data.database.SaleHistoryRow
import com.amarhisab.app.data.repositories.AppSettingsRepository
import com.amarhisab.app.data.repositories.SaleRepository
import java.util.Calendar
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class SaleHistoryUiState(
    val isLoading: Boolean = true,
    val businessId: Long? = null,
    val selectedDateMillis: Long = todayStartMillis(),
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

    private val selectedDate = MutableStateFlow(todayStartMillis())

    val uiState: StateFlow<SaleHistoryUiState> =
        combine(
            appSettingsRepository.observeActiveBusiness(),
            selectedDate
        ) { business, date ->
            business to date
        }.flatMapLatest { (business, date) ->

            if (business == null) {
                flowOf(
                    SaleHistoryUiState(
                        isLoading = false,
                        selectedDateMillis = date
                    )
                )
            } else {
                val start = startOfDay(date)
                val end = nextDayStart(date)

                saleRepository.observeSalesInRange(
                    businessId = business.id,
                    startMillis = start,
                    endMillis = end
                ).map { sales ->
                    SaleHistoryUiState(
                        isLoading = false,
                        businessId = business.id,
                        selectedDateMillis = date,
                        sales = sales
                    )
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SaleHistoryUiState()
        )

    fun selectDate(dateMillis: Long) {
        selectedDate.value = startOfDay(dateMillis)
    }

    fun showToday() {
        selectedDate.value = todayStartMillis()
    }

    fun showPreviousDay() {
        selectedDate.value = Calendar.getInstance().apply {
            timeInMillis = selectedDate.value
            add(Calendar.DAY_OF_YEAR, -1)
        }.timeInMillis.let(::startOfDay)
    }

    fun showNextDay() {
        val today = todayStartMillis()
        val next = Calendar.getInstance().apply {
            timeInMillis = selectedDate.value
            add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis.let(::startOfDay)

        if (next <= today) {
            selectedDate.value = next
        }
    }
}

private fun todayStartMillis(): Long {
    return startOfDay(System.currentTimeMillis())
}

private fun startOfDay(millis: Long): Long {
    return Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

private fun nextDayStart(millis: Long): Long {
    return Calendar.getInstance().apply {
        timeInMillis = startOfDay(millis)
        add(Calendar.DAY_OF_YEAR, 1)
    }.timeInMillis
}
