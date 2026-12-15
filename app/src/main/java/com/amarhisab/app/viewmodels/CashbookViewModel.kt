
package com.amarhisab.app.viewmodels

import androidx.lifecycle.ViewModel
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

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving

    fun addAdjustment(
        type: CashbookAdjustmentType,
        amountPoisha: Long,
        note: String
    ) {
        val businessId = activeBusinessId.value

        if (businessId == null || amountPoisha <= 0L) {
            _message.value = "ব্যবসা বা টাকার পরিমাণ সঠিক নয়।"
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
                _message.value = "হিসাব সংরক্ষণ হয়েছে।"
            } catch (e: IllegalArgumentException) {
                _message.value =
                    if (type == CashbookAdjustmentType.OPENING_BALANCE) {
                        "প্রাথমিক নগদ ব্যালেন্স আগে যোগ করা হয়েছে।"
                    } else {
                        "টাকার পরিমাণ সঠিক নয়।"
                    }
            } catch (e: Exception) {
                _message.value = "সংরক্ষণ করা যায়নি। আবার চেষ্টা করুন।"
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
            _message.value = "তথ্য সঠিক নয়।"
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
                    "হিসাব সংশোধন হয়েছে।"
                } else {
                    "এন্ট্রিটি পাওয়া যায়নি।"
                }
            } catch (e: Exception) {
                _message.value = "সংশোধন করা যায়নি। আবার চেষ্টা করুন।"
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun deleteAdjustment(adjustmentId: Long) {
        val businessId = activeBusinessId.value

        if (businessId == null || adjustmentId <= 0L) {
            _message.value = "এন্ট্রিটি সঠিক নয়।"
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
                    "এন্ট্রি মুছে ফেলা হয়েছে।"
                } else {
                    "এন্ট্রিটি পাওয়া যায়নি।"
                }
            } catch (e: Exception) {
                _message.value = "মুছে ফেলা যায়নি। আবার চেষ্টা করুন।"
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
