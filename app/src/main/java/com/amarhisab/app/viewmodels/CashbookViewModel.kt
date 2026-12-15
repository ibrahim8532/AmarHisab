
package com.amarhisab.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amarhisab.app.data.models.CashbookUiState
import com.amarhisab.app.data.repositories.AppSettingsRepository
import com.amarhisab.app.data.repositories.CashbookRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class CashbookViewModel(
    appSettingsRepository: AppSettingsRepository,
    private val cashbookRepository: CashbookRepository
) : ViewModel() {

    private val selectedDate = MutableStateFlow(
        System.currentTimeMillis()
    )

    val uiState: StateFlow<CashbookUiState> =
        combine(
            appSettingsRepository.observeActiveBusiness(),
            selectedDate
        ) { business, date ->
            business to date
        }.flatMapLatest { (business, date) ->

            if (business == null) {
                flowOf(
                    CashbookUiState(
                        isLoading = false,
                        selectedDateMillis = date
                    )
                )
            } else {
                cashbookRepository.observeDay(
                    businessId = business.id,
                    selectedDateMillis = date
                )
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CashbookUiState()
        )

    fun selectDate(dateMillis: Long) {
        selectedDate.value = dateMillis
    }

    fun showToday() {
        selectedDate.value = System.currentTimeMillis()
    }

    fun showPreviousDay() {
        val calendar = java.util.Calendar.getInstance().apply {
            timeInMillis = selectedDate.value
            add(java.util.Calendar.DAY_OF_MONTH, -1)
        }
        selectedDate.value = calendar.timeInMillis
    }

    fun showNextDay() {
        val calendar = java.util.Calendar.getInstance().apply {
            timeInMillis = selectedDate.value
            add(java.util.Calendar.DAY_OF_MONTH, 1)
        }

        if (calendar.timeInMillis <= System.currentTimeMillis()) {
            selectedDate.value = calendar.timeInMillis
        }
    }
}
