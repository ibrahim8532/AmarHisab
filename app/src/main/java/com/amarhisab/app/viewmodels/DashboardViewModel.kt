package com.amarhisab.app.viewmodels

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

/**
 * Names of the default categories and products for a new business, already
 * translated. The screen builds this from string resources (the ViewModel has no
 * Context), then passes it to [DashboardViewModel.createBusiness].
 * Each default product carries its unit (every product is PIECE for now).
 */
data class DefaultNames(
    val incomeCategories: List<String>,
    val expenseCategories: List<String>,
    val products: List<DefaultProduct>
)

/**
 * Everything the Dashboard shows. All money is Long poisha.
 * When [hasBusiness] is false the screen shows the "create your business" card.
 */
data class DashboardUiState(
    val isLoading: Boolean = true,
    val businessId: Long? = null,
    val businessName: String? = null,
    val totalIncomePoisha: Long = 0L,
    val totalExpensePoisha: Long = 0L,
    /** Total income minus total expenses (calculated with BigDecimal in Money). */
    val balancePoisha: Long = 0L,
    val receivablesPoisha: Long = 0L,
    val payablesPoisha: Long = 0L,
    val isCreatingBusiness: Boolean = false,
    /** String resource id of the error under the business-name field, or null. */
    val setupErrorRes: Int? = null,
    /** String resource id of a one-time message (for a Snackbar), or null. */
    val messageRes: Int? = null
) {
    val hasBusiness: Boolean
        get() = businessId != null
}

/**
 * ViewModel of the Dashboard. It holds no Context. Database work happens inside the
 * repositories (on the IO dispatcher), never on the main thread.
 */
class DashboardViewModel(
    private val appSettingsRepository: AppSettingsRepository,
    private val businessRepository: BusinessRepository,
    private val categoryRepository: CategoryRepository,
    private val productRepository: ProductRepository,
    private val transactionRepository: TransactionRepository,
    private val dueRepository: DueRepository
) : ViewModel() {

    private class DashboardData(
        val business: Business,
        val totals: TransactionTotals,
        val receivables: DueTotals,
        val payables: DueTotals
    )

    private data class CreationState(
        val isCreating: Boolean = false,
        val setupErrorRes: Int? = null,
        val messageRes: Int? = null
    )

    private val creation = MutableStateFlow(CreationState())

    /**
     * Follows the active business. When the active business changes, the totals
     * switch to the new business automatically, so data never mixes.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val dataFlow: Flow<DashboardData?> =
        appSettingsRepository.observeActiveBusiness()
            .flatMapLatest<Business?, DashboardData?> { business ->
                if (business == null) {
                    flowOf<DashboardData?>(null)
                } else {
                    combine(
                        transactionRepository.observeAllTimeTotals(business.id),
                        dueRepository.observeTotals(business.id, DueDirection.RECEIVABLE),
                        dueRepository.observeTotals(business.id, DueDirection.PAYABLE)
                    ) { totals, receivables, payables ->
                        DashboardData(business, totals, receivables, payables)
                    }
                }
            }

    val uiState: StateFlow<DashboardUiState> =
        combine(dataFlow, creation) { data, create ->
            DashboardUiState(
                isLoading = false,
                businessId = data?.business?.id,
                businessName = data?.business?.name,
                totalIncomePoisha = data?.totals?.totalIncomePoisha ?: 0L,
                totalExpensePoisha = data?.totals?.totalExpensePoisha ?: 0L,
                balancePoisha = data?.totals?.netPoisha ?: 0L,
                receivablesPoisha = data?.receivables?.outstandingPoisha ?: 0L,
                payablesPoisha = data?.payables?.outstandingPoisha ?: 0L,
                isCreatingBusiness = create.isCreating,
                setupErrorRes = create.setupErrorRes,
                messageRes = create.messageRes
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DashboardUiState()
        )

    /**
     * Creates the first business (it becomes the active one automatically), then adds
     * the default income and expense categories and the default products (each with
     * its unit). A second tap while this is running is ignored.
     */
    fun createBusiness(name: String, defaults: DefaultNames) {
        if (creation.value.isCreating) return
        creation.value = CreationState(isCreating = true)

        viewModelScope.launch {
            when (val result = businessRepository.addBusiness(name = name)) {
                is RepoResult.Failure -> {
                    creation.value = CreationState(setupErrorRes = result.error.toMessageRes())
                }
                is RepoResult.Success -> {
                    val businessId = result.value
                    val categories = categoryRepository.seedDefaultCategories(
                        businessId,
                        defaults.incomeCategories,
                        defaults.expenseCategories
                    )
                    val products = productRepository.seedDefaultProductsWithUnit(
                        businessId,
                        defaults.products
                    )
                    // The business already exists, so a seeding problem is shown as a
                    // message, not as an error on the name field.
                    val seedError: RepoError? =
                        (categories as? RepoResult.Failure)?.error
                            ?: (products as? RepoResult.Failure)?.error
                    creation.value = CreationState(messageRes = seedError?.toMessageRes())
                }
            }
        }
    }

    /** Call when the user edits the business-name field, to remove the old error. */
    fun clearSetupError() {
        creation.update { it.copy(setupErrorRes = null) }
    }

    /** Call after the one-time message has been shown. */
    fun messageShown() {
        creation.update { it.copy(messageRes = null) }
    }
}