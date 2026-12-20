
package com.amarhisab.app.viewmodels
import com.amarhisab.app.data.repositories.CashbookRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amarhisab.app.data.database.DueTotals
import com.amarhisab.app.data.database.TransactionTotals
import com.amarhisab.app.data.models.Business
import com.amarhisab.app.data.models.DueDirection
import com.amarhisab.app.data.repositories.AppSettingsRepository
import com.amarhisab.app.data.repositories.BusinessRepository
import com.amarhisab.app.data.repositories.CategoryRepository
import com.amarhisab.app.data.repositories.DefaultProduct
import com.amarhisab.app.data.repositories.DueRepository
import com.amarhisab.app.data.repositories.ProductRepository
import com.amarhisab.app.data.repositories.RepoError
import com.amarhisab.app.data.repositories.RepoResult
import com.amarhisab.app.data.repositories.TransactionRepository
import com.amarhisab.app.ui.toMessageRes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

data class DefaultNames(
    val incomeCategories: List<String>,
    val expenseCategories: List<String>,
    val products: List<DefaultProduct>
)

data class DashboardUiState(
    val isLoading: Boolean = true,
    val businessId: Long? = null,
    val businessName: String? = null,
    val totalIncomePoisha: Long = 0L,
    val totalExpensePoisha: Long = 0L,
    val balancePoisha: Long = 0L,
    val cashInHandPoisha: Long = 0L,
    val receivablesPoisha: Long = 0L,
    val payablesPoisha: Long = 0L,

    // Today's income, expense and profit
    val todayIncomePoisha: Long = 0L,
    val todayExpensePoisha: Long = 0L,
    val todayProfitPoisha: Long = 0L,

    val isCreatingBusiness: Boolean = false,
    val setupErrorRes: Int? = null,
    val messageRes: Int? = null
) {
    val hasBusiness: Boolean
        get() = businessId != null
}

class DashboardViewModel(
    private val appSettingsRepository: AppSettingsRepository,
    private val businessRepository: BusinessRepository,
    private val categoryRepository: CategoryRepository,
    private val productRepository: ProductRepository,
    private val transactionRepository: TransactionRepository,
    private val dueRepository: DueRepository
    private val cashbookRepository: CashbookRepository
) : ViewModel() {

    private class DashboardData(
        val business: Business,
        val totals: TransactionTotals,
        val todayTotals: TransactionTotals,
        val receivables: DueTotals,
        val payables: DueTotals
        val cashbookBalancePoisha: Long
    )

    private data class CreationState(
        val isCreating: Boolean = false,
        val setupErrorRes: Int? = null,
        val messageRes: Int? = null
    )

    private val creation = MutableStateFlow(CreationState())

    /**
     * Calculates today's date range using the device's local timezone.
     * End time is exclusive: start of tomorrow.
     */
    private fun todayRange(): Triple<Long, Long, Long> {
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)

        val startMillis = calendar.timeInMillis
        val offsetMillis = calendar.timeZone.getOffset(startMillis).toLong()

        calendar.add(Calendar.DAY_OF_MONTH, 1)
        val endMillis = calendar.timeInMillis

        return Triple(startMillis, endMillis, offsetMillis)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val dataFlow: Flow<DashboardData?> =
        appSettingsRepository.observeActiveBusiness()
            .flatMapLatest<Business?, DashboardData?> { business ->
                if (business == null) {
                    flowOf<DashboardData?>(null)
                } else {
                    val (startMillis, endMillis, _) = todayRange()

                    combine(
                        transactionRepository.observeAllTimeTotals(business.id),
                        transactionRepository.observeTotals(
                            business.id,
                            startMillis,
                            endMillis
                        ),
                        dueRepository.observeTotals(
                            business.id,
                            DueDirection.RECEIVABLE
                        ),
                        dueRepository.observeTotals(
                            business.id,
                            DueDirection.PAYABLE
                        )
                    ) { totals, todayTotals, receivables, payables ->
                        DashboardData(
                            business = business,
                            totals = totals,
                            todayTotals = todayTotals,
                            receivables = receivables,
                            payables = payables
                        )
                        cashbookRepository.observeDay(
    businessId = business.id,
    selectedDateMillis = System.currentTimeMillis()
)
                    }
                }
            }

    val uiState: StateFlow<DashboardUiState> =
        combine(dataFlow, creation) { data, create ->
            DashboardUiState(
                isLoading = false,
                businessId = data?.business?.id,
                businessName = data?.business?.name,

                totalIncomePoisha =
                    data?.totals?.totalIncomePoisha ?: 0L,

                totalExpensePoisha =
                    data?.totals?.totalExpensePoisha ?: 0L,

                balancePoisha =
                    data?.totals?.netPoisha ?: 0L,

                receivablesPoisha =
                    data?.receivables?.outstandingPoisha ?: 0L,

                payablesPoisha =
                    data?.payables?.outstandingPoisha ?: 0L,

                todayIncomePoisha =
                    data?.todayTotals?.totalIncomePoisha ?: 0L,

                todayExpensePoisha =
                    data?.todayTotals?.totalExpensePoisha ?: 0L,

                todayProfitPoisha =
                    data?.todayTotals?.netPoisha ?: 0L,
cashInHandPoisha =
    data?.cashbookBalancePoisha ?: 0L,
                

                isCreatingBusiness = create.isCreating,
                setupErrorRes = create.setupErrorRes,
                messageRes = create.messageRes
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DashboardUiState()
        )

    fun createBusiness(name: String, defaults: DefaultNames) {
        if (creation.value.isCreating) return
        creation.value = CreationState(isCreating = true)

        viewModelScope.launch {
            when (val result = businessRepository.addBusiness(name = name)) {
                is RepoResult.Failure -> {
                    creation.value = CreationState(
                        setupErrorRes = result.error.toMessageRes()
                    )
                }

                is RepoResult.Success -> {
                    val businessId = result.value

                    val categories =
                        categoryRepository.seedDefaultCategories(
                            businessId,
                            defaults.incomeCategories,
                            defaults.expenseCategories
                        )

                    val products =
                        productRepository.seedDefaultProductsWithUnit(
                            businessId,
                            defaults.products
                        )

                    val seedError: RepoError? =
                        (categories as? RepoResult.Failure)?.error
                            ?: (products as? RepoResult.Failure)?.error

                    creation.value = CreationState(
                        messageRes = seedError?.toMessageRes()
                    )
                }
            }
        }
    }

    fun clearSetupError() {
        creation.update { it.copy(setupErrorRes = null) }
    }

    fun messageShown() {
        creation.update { it.copy(messageRes = null) }
    }
}
