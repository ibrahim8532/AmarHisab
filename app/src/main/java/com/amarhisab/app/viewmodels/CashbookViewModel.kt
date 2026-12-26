
package com.amarhisab.app.viewmodels

import androidx.lifecycle.ViewModel
import com.amarhisab.app.R
import com.amarhisab.app.ui.UiMessage
import androidx.lifecycle.viewModelScope
import com.amarhisab.app.data.models.CashbookAdjustmentType
import com.amarhisab.app.data.models.CashbookUiState
import com.amarhisab.app.data.repositories.AppSettingsRepository
import com.amarhisab.app.data.repositories.CashbookAdjustmentRepository
import com.amarhisab.app.data.repositories.CashbookRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class CashbookViewModel(
    appSettingsRepository: AppSettingsRepository,
    private val cashbookRepository: CashbookRepository,
    private val adjustmentRepository: CashbookAdjustmentRepository
) : ViewModel() {

    private val selectedDate =
        MutableStateFlow(System.currentTimeMillis())

    private val activeBusinessId = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<CashbookUiState> =
        combine(
            appSettingsRepository.observeActiveBusiness(),
            selectedDate
        ) { business, date ->
            activeBusinessId.value = business?.id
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

    private val _message = MutableStateFlow<UiMessage?>(null)
    val message: StateFlow<UiMessage?> = _message

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving

    fun addAdjustment(
        type: CashbookAdjustmentType,
        amountPoisha: Long,
        note: String
    ) {
        val businessId = activeBusinessId.value

        if (businessId == null || amountPoisha <= 0L) {
            _message.value = UiMessage(R.string.message_cashbook_invalid_business_amount)
            return
        }

        viewModelScope.launch {
            _isSaving.value = true
            try {
                adjustmentRepository.add(
                    businessId = businessId,
                    type = type,
                    amountPoisha = amountPoisha,
                    effectiveDate = selectedDate.value,
                    note = note
                )
                _message.value = UiMessage(R.string.message_cashbook_saved, isSuccess = true)
            } catch (e: IllegalArgumentException) {
                _message.value =
                    if (type == CashbookAdjustmentType.OPENING_BALANCE) {
                        UiMessage(R.string.message_cashbook_opening_exists)
                    } else {
                        UiMessage(R.string.message_cashbook_amount_invalid)
                    }
            } catch (e: Exception) {
                _message.value = UiMessage(R.string.message_cashbook_save_failed)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun updateAdjustment(
        adjustmentId: Long,
        amountPoisha: Long,
        effectiveDate: Long,
        note: String
    ) {
        val businessId = activeBusinessId.value

        if (businessId == null || adjustmentId <= 0L || amountPoisha <= 0L) {
            _message.value = UiMessage(R.string.message_cashbook_details_invalid)
            return
        }

        viewModelScope.launch {
            _isSaving.value = true
            try {
                val updated = adjustmentRepository.update(
                    businessId = businessId,
                    adjustmentId = adjustmentId,
                    amountPoisha = amountPoisha,
                    effectiveDate = effectiveDate,
                    note = note
                )
                _message.value = if (updated) {
                    UiMessage(R.string.message_cashbook_updated, isSuccess = true)
                } else {
                    UiMessage(R.string.message_entry_not_found)
                }
            } catch (e: Exception) {
                _message.value = UiMessage(R.string.message_cashbook_update_failed)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun deleteAdjustment(adjustmentId: Long) {
        val businessId = activeBusinessId.value

        if (businessId == null || adjustmentId <= 0L) {
            _message.value = UiMessage(R.string.message_entry_invalid)
            return
        }

        viewModelScope.launch {
            _isSaving.value = true
            try {
                val deleted = adjustmentRepository.delete(
                    businessId = businessId,
                    adjustmentId = adjustmentId
                )
                _message.value = if (deleted) {
                    UiMessage(R.string.message_cashbook_deleted, isSuccess = true)
                } else {
                    UiMessage(R.string.message_entry_not_found)
                }
            } catch (e: Exception) {
                _message.value = UiMessage(R.string.message_cashbook_delete_failed)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }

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
