
package com.amarhisab.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amarhisab.app.data.database.DueListItem
import com.amarhisab.app.data.models.DueDirection
import com.amarhisab.app.data.models.DueKind
import com.amarhisab.app.data.models.PaymentMethod
import com.amarhisab.app.data.repositories.AppSettingsRepository
import com.amarhisab.app.data.repositories.DueInput
import com.amarhisab.app.data.repositories.DueRepository
import com.amarhisab.app.data.repositories.BlockReason
import com.amarhisab.app.data.repositories.PaymentInput
import com.amarhisab.app.data.repositories.PaymentRepository
import com.amarhisab.app.data.repositories.RepoError
import com.amarhisab.app.data.repositories.RepoResult
import com.amarhisab.app.data.repositories.Validators
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SupplierDueUiState(
    val isLoading: Boolean = true,
    val businessId: Long? = null,
    val dues: List<DueListItem> = emptyList(),
    val totalDuePoisha: Long = 0L,
    val totalPaidPoisha: Long = 0L,
    val isSaving: Boolean = false,
    val message: String? = null
) {
    val outstandingPoisha: Long
        get() = (totalDuePoisha - totalPaidPoisha).coerceAtLeast(0L)
}

@OptIn(ExperimentalCoroutinesApi::class)
class SupplierDueViewModel(
    appSettingsRepository: AppSettingsRepository,
    private val dueRepository: DueRepository,
    private val paymentRepository: PaymentRepository
) : ViewModel() {

    private val operationState =
        MutableStateFlow(false to null as String?)

    val uiState: StateFlow<SupplierDueUiState> =
        appSettingsRepository.observeActiveBusiness()
            .flatMapLatest { business ->
                if (business == null) {
                    combine(
                        flowOf(emptyList<DueListItem>()),
                        operationState
                    ) { _, operation ->
                        SupplierDueUiState(
                            isLoading = false,
                            isSaving = operation.first,
                            message = operation.second
                        )
                    }
                } else {
                    combine(
                        dueRepository.observeDues(
                            business.id,
                            DueDirection.PAYABLE,
                            DueKind.DUE
                        ),
                        operationState
                    ) { dues, operation ->
                        SupplierDueUiState(
                            isLoading = false,
                            businessId = business.id,
                            dues = dues,
                            totalDuePoisha = dues.sumOf {
                                it.due.principalPoisha
                            },
                            totalPaidPoisha = dues.sumOf {
                                it.due.paidPoisha
                            },
                            isSaving = operation.first,
                            message = operation.second
                        )
                    }
                }
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                SupplierDueUiState()
            )

    fun addSupplierDue(
        supplierName: String,
        amountText: String,
        note: String
    ) {
        val businessId = uiState.value.businessId ?: return
        if (operationState.value.first) return

        viewModelScope.launch {
            operationState.value = true to null

            val amount = Validators.amountText(amountText).getOrNull()

            if (amount == null) {
                operationState.value =
                    false to "টাকার পরিমাণ সঠিকভাবে লিখুন।"
                return@launch
            }

            when (
                dueRepository.addDue(
                    businessId,
                    DueInput(
                        direction = DueDirection.PAYABLE,
                        kind = DueKind.DUE,
                        principalPoisha = amount,
                        issueDate = System.currentTimeMillis(),
                        partyName = supplierName,
                        note = note
                    )
                )
            ) {
                is RepoResult.Success ->
                    operationState.value =
                        false to "সাপ্লাইয়ারের বাকি সংরক্ষণ হয়েছে।"

                is RepoResult.Failure ->
                    operationState.value =
                        false to "সংরক্ষণ করা যায়নি। নাম ও টাকার পরিমাণ যাচাই করুন।"
            }
        }
    }

    /**
     * Edits a supplier due: supplier name, amount, due date and note.
     * The new amount can not be below what has already been paid.
     */
    fun updateSupplierDue(
        dueId: Long,
        supplierName: String,
        amountText: String,
        dueDateMillis: Long?,
        note: String
    ) {
        val businessId = uiState.value.businessId ?: return
        if (operationState.value.first) return

        viewModelScope.launch {
            operationState.value = true to null

            val amount = Validators.amountText(amountText).getOrNull()

            if (amount == null) {
                operationState.value =
                    false to "টাকার পরিমাণ সঠিকভাবে লিখুন।"
                return@launch
            }

            val alreadyPaid = uiState.value.dues
                .firstOrNull { it.due.id == dueId }
                ?.due?.paidPoisha ?: 0L
            if (amount < alreadyPaid) {
                operationState.value =
                    false to "বাকির পরিমাণ ইতিমধ্যে পরিশোধ করা টাকার চেয়ে কম দেওয়া যাবে না।"
                return@launch
            }

            when (
                val result = dueRepository.updateDue(
                    businessId = businessId,
                    dueId = dueId,
                    principalPoisha = amount,
                    partyName = supplierName,
                    dueDate = dueDateMillis,
                    note = note
                )
            ) {
                is RepoResult.Success ->
                    operationState.value =
                        false to "সাপ্লাইয়ারের বাকির তথ্য আপডেট হয়েছে।"

                is RepoResult.Failure ->
                    operationState.value = false to when (result.error) {
                        is RepoError.Blocked ->
                            if (result.error.reason ==
                                BlockReason.DUE_LINKED_TO_SALE
                            ) {
                                "বিক্রির সঙ্গে যুক্ত বাকি এখান থেকে সম্পাদনা করা যায় না।"
                            } else {
                                "বাকি সম্পাদনা করা যায়নি। নাম ও টাকার পরিমাণ যাচাই করুন।"
                            }
                        else ->
                            "বাকি সম্পাদনা করা যায়নি। নাম ও টাকার পরিমাণ যাচাই করুন।"
                    }
            }
        }
    }

    fun paySupplierDue(
        dueId: Long,
        amountText: String
    ) {
        val businessId = uiState.value.businessId ?: return
        if (operationState.value.first) return

        viewModelScope.launch {
            operationState.value = true to null

            val amount = Validators.amountText(amountText).getOrNull()

            if (amount == null) {
                operationState.value =
                    false to "পরিশোধের টাকার পরিমাণ সঠিক নয়।"
                return@launch
            }

            when (
                paymentRepository.addPayment(
                    businessId,
                    PaymentInput(
                        dueId = dueId,
                        amountPoisha = amount,
                        paymentDate = System.currentTimeMillis(),
                        requestId = PaymentRepository.newRequestId(),
                        paymentMethod = PaymentMethod.CASH
                    )
                )
            ) {
                is RepoResult.Success ->
                    operationState.value =
                        false to "টাকা পরিশোধের হিসাব সংরক্ষণ হয়েছে।"

                is RepoResult.Failure ->
                    operationState.value =
                        false to "পরিশোধ করা যায়নি। বাকি টাকার চেয়ে বেশি দেবেন না।"
            }
        }
    }

    fun clearMessage() {
        operationState.value = false to null
    }
}
