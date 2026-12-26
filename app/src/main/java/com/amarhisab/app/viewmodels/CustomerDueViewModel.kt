
package com.amarhisab.app.viewmodels

import androidx.lifecycle.ViewModel
import com.amarhisab.app.R
import com.amarhisab.app.ui.UiMessage
import androidx.lifecycle.viewModelScope
import com.amarhisab.app.data.database.DueListItem
import com.amarhisab.app.data.models.Customer
import com.amarhisab.app.data.models.CustomerBalance
import com.amarhisab.app.data.models.DueDirection
import com.amarhisab.app.data.models.DueKind
import com.amarhisab.app.data.models.PaymentMethod
import com.amarhisab.app.data.repositories.AppSettingsRepository
import com.amarhisab.app.data.repositories.CustomerRepository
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

data class CustomerDueUiState(
    val isLoading: Boolean = true,
    val businessId: Long? = null,
    val customers: List<CustomerBalance> = emptyList(),
    val customerDetails: List<Customer> = emptyList(),
    val dues: List<DueListItem> = emptyList(),
    val isSaving: Boolean = false,
    val message: UiMessage? = null
) {
    val totalDuePoisha: Long
        get() = customers.sumOf { it.totalDuePoisha }

    val totalReceivedPoisha: Long
        get() = customers.sumOf { it.totalReceivedPoisha }

    val totalOutstandingPoisha: Long
        get() = customers.sumOf { it.outstandingPoisha }

    val hasCustomers: Boolean
        get() = customers.isNotEmpty()
}

@OptIn(ExperimentalCoroutinesApi::class)
class CustomerDueViewModel(
    private val appSettingsRepository: AppSettingsRepository,
    private val customerRepository: CustomerRepository,
    private val dueRepository: DueRepository,
    private val paymentRepository: PaymentRepository
) : ViewModel() {

    private val operationState =
        MutableStateFlow(false to null as UiMessage?)

    val uiState: StateFlow<CustomerDueUiState> =
        appSettingsRepository.observeActiveBusiness()
            .flatMapLatest { business ->
                if (business == null) {
                    flowOf(CustomerDueUiState(isLoading = false))
                } else {
                    combine(
                        customerRepository.observeBalances(business.id),
                        customerRepository.observeCustomers(business.id),
                        dueRepository.observeDues(
                            business.id,
                            DueDirection.RECEIVABLE,
                            DueKind.DUE
                        ),
                        operationState
                    ) { balances, customerDetails, dues, operation ->
                        CustomerDueUiState(
                            isLoading = false,
                            businessId = business.id,
                            customers = balances,
                            customerDetails = customerDetails,
                            dues = dues.filter {
                                it.due.customerId != null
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
                CustomerDueUiState()
            )

    fun addCustomer(
        name: String,
        phone: String,
        address: String
    ) {
        val businessId = uiState.value.businessId ?: return
        if (operationState.value.first) return

        viewModelScope.launch {
            operationState.value = true to null

            when (
                customerRepository.addCustomer(
                    businessId = businessId,
                    name = name,
                    phone = phone,
                    address = address
                )
            ) {
                is RepoResult.Success ->
                    operationState.value =
                        false to UiMessage(R.string.message_customer_saved, isSuccess = true)

                is RepoResult.Failure ->
                    operationState.value =
                        false to UiMessage(R.string.message_customer_save_failed)
            }
        }
    }

    fun updateCustomer(
        customerId: Long,
        name: String,
        phone: String,
        address: String
    ) {
        val businessId = uiState.value.businessId ?: return
        if (operationState.value.first) return

        viewModelScope.launch {
            operationState.value = true to null

            when (
                customerRepository.updateCustomer(
                    businessId = businessId,
                    customerId = customerId,
                    name = name,
                    phone = phone,
                    address = address
                )
            ) {
                is RepoResult.Success ->
                    operationState.value =
                        false to UiMessage(R.string.message_customer_updated, isSuccess = true)

                is RepoResult.Failure ->
                    operationState.value =
                        false to UiMessage(R.string.message_customer_update_failed)
            }
        }
    }

    fun addCustomerDue(
        customerId: Long,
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
                    false to UiMessage(R.string.message_due_amount_invalid)
                return@launch
            }

            when (
                dueRepository.addDue(
                    businessId,
                    DueInput(
                        direction = DueDirection.RECEIVABLE,
                        kind = DueKind.DUE,
                        principalPoisha = amount,
                        issueDate = System.currentTimeMillis(),
                        customerId = customerId,
                        note = note
                    )
                )
            ) {
                is RepoResult.Success ->
                    operationState.value =
                        false to UiMessage(R.string.message_customer_due_saved, isSuccess = true)

                is RepoResult.Failure ->
                    operationState.value =
                        false to UiMessage(R.string.message_due_save_failed)
            }
        }
    }

    /**
     * Edits a customer due from the history: amount, due date and note.
     * A due linked to a sale can not be edited (DueRepository refuses it), and
     * the new amount can not be below what has already been received.
     */
    fun updateCustomerDue(
        dueId: Long,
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
                    false to UiMessage(R.string.message_due_amount_invalid)
                return@launch
            }

            val alreadyReceived = uiState.value.dues
                .firstOrNull { it.due.id == dueId }
                ?.due?.paidPoisha ?: 0L
            if (amount < alreadyReceived) {
                operationState.value =
                    false to UiMessage(R.string.message_due_below_received)
                return@launch
            }

            when (
                val result = dueRepository.updateDue(
                    businessId = businessId,
                    dueId = dueId,
                    principalPoisha = amount,
                    dueDate = dueDateMillis,
                    note = note
                )
            ) {
                is RepoResult.Success ->
                    operationState.value =
                        false to UiMessage(R.string.message_due_updated, isSuccess = true)

                is RepoResult.Failure ->
                    operationState.value = false to when (result.error) {
                        is RepoError.Blocked ->
                            if (result.error.reason ==
                                BlockReason.DUE_LINKED_TO_SALE
                            ) {
                                UiMessage(R.string.message_due_linked_to_sale)
                            } else {
                                UiMessage(R.string.message_due_update_failed)
                            }
                        else ->
                            UiMessage(R.string.message_due_update_failed)
                    }
            }
        }
    }

    fun receivePayment(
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
                    false to UiMessage(R.string.message_collection_amount_invalid)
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
                        false to UiMessage(R.string.message_customer_collection_saved, isSuccess = true)

                is RepoResult.Failure ->
                    operationState.value =
                        false to UiMessage(R.string.message_collection_save_failed)
            }
        }
    }

    fun clearMessage() {
        operationState.value = false to null
    }
}
