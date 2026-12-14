
package com.amarhisab.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amarhisab.app.data.models.CustomerBalance
import com.amarhisab.app.data.repositories.AppSettingsRepository
import com.amarhisab.app.data.repositories.CustomerRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class CustomerDueUiState(
    val isLoading: Boolean = true,
    val businessId: Long? = null,
    val customers: List<CustomerBalance> = emptyList()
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
    private val customerRepository: CustomerRepository
) : ViewModel() {

    val uiState: StateFlow<CustomerDueUiState> =
        appSettingsRepository.observeActiveBusiness()
            .flatMapLatest { business ->

                if (business == null) {
                    flowOf(
                        CustomerDueUiState(
                            isLoading = false
                        )
                    )
                } else {
                    customerRepository.observeBalances(business.id)
                        .map { balances ->
                            CustomerDueUiState(
                                isLoading = false,
                                businessId = business.id,
                                customers = balances
                            )
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = CustomerDueUiState()
            )
}
