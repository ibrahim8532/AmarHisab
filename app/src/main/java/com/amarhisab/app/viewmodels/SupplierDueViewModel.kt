
package com.amarhisab.app.viewmodels

import androidx.lifecycle.ViewModel
import com.amarhisab.app.R
import com.amarhisab.app.ui.UiMessage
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
    val message: UiMessage? = null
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
        MutableStateFlow(false to null as UiMessage?)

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
                    false to UiMessage(R.string.message_enter_amount_correctly)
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
                        false to UiMessage(R.string.message_supplier_due_saved, isSuccess = true)

                is RepoResult.Failure ->
                    operationState.value =
                        false to UiMessage(R.string.message_supplier_due_save_failed)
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
                    false to UiMessage(R.string.message_enter_amount_correctly)
                return@launch
            }

            val alreadyPaid = uiState.value.dues
                .firstOrNull { it.due.id == dueId }
                ?.due?.paidPoisha ?: 0L
            if (amount < alreadyPaid) {
                operationState.value =
                    false to UiMessage(R.string.message_due_below_paid)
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
                        false to UiMessage(R.string.message_supplier_due_updated, isSuccess = true)

                is RepoResult.Failure ->
                    operationState.value = false to when (result.error) {
                        is RepoError.Blocked ->
                            if (result.error.reason ==
                                BlockReason.DUE_LINKED_TO_SALE
                            ) {
                                UiMessage(R.string.message_due_linked_to_sale)
                            } else {
                                UiMessage(R.string.message_supplier_due_update_failed)
                            }
                        else ->
                            UiMessage(R.string.message_supplier_due_update_failed)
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
                    false to UiMessage(R.string.message_payment_amount_invalid)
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
                        false to UiMessage(R.string.message_supplier_payment_saved, isSuccess = true)

                is RepoResult.Failure ->
                    operationState.value =
                        false to UiMessage(R.string.message_supplier_payment_failed)
            }
        }
    }

    fun clearMessage() {
        operationState.value = false to null
    }
}
