
package com.amarhisab.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amarhisab.app.R
import com.amarhisab.app.data.models.Customer
import com.amarhisab.app.data.models.IncomeCategory
import com.amarhisab.app.data.models.PaymentMethod
import com.amarhisab.app.data.models.Product
import com.amarhisab.app.data.repositories.AppSettingsRepository
import com.amarhisab.app.data.repositories.CategoryRepository
import com.amarhisab.app.data.repositories.CustomerRepository
import com.amarhisab.app.data.repositories.ProductRepository
import com.amarhisab.app.data.repositories.RepoError
import com.amarhisab.app.data.repositories.RepoResult
import com.amarhisab.app.data.repositories.SaleInput
import com.amarhisab.app.data.repositories.SaleRepository
import com.amarhisab.app.data.repositories.Validators
import com.amarhisab.app.ui.toMessageRes
import com.amarhisab.app.utils.Money
import com.amarhisab.app.utils.Quantity
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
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

data class SaleFormUiState(
    val isLoading: Boolean = true,
    val businessId: Long? = null,
    val products: List<Product> = emptyList(),
    val categories: List<IncomeCategory> = emptyList(),
    val customers: List<Customer> = emptyList(),

    val selectedProductId: Long? = null,
    val quantityText: String = "1",
    val unitPriceText: String = "",
    val totalPoisha: Long? = null,

    val selectedDate: LocalDate = LocalDate.now(),
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val selectedCategoryId: Long? = null,
    val selectedCustomerId: Long? = null,
    val note: String = "",

    val errorRes: Int? = null,
    val isSaving: Boolean = false,
    val saved: Boolean = false
) {
    val selectedProduct: Product?
        get() = products.firstOrNull { it.id == selectedProductId }

    val selectedProductUnit
        get() = selectedProduct?.unit

    val datePickerMillis: Long
        get() = selectedDate.atStartOfDay(ZoneOffset.UTC)
            .toInstant().toEpochMilli()

    val canSave: Boolean
        get() = businessId != null &&
            selectedProductId != null &&
            !isSaving
}

private data class SaleLists(
    val businessId: Long? = null,
    val products: List<Product> = emptyList(),
    val categories: List<IncomeCategory> = emptyList(),
    val customers: List<Customer> = emptyList()
)

private data class SaleFormValues(
    val selectedProductId: Long? = null,
    val quantityText: String = "1",
    val unitPriceText: String = "",
    val selectedDate: LocalDate = LocalDate.now(),
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val selectedCategoryId: Long? = null,
    val selectedCustomerId: Long? = null,
    val note: String = "",
    val errorRes: Int? = null,
    val isSaving: Boolean = false,
    val saved: Boolean = false
)

class SaleFormViewModel(
    private val appSettingsRepository: AppSettingsRepository,
    private val productRepository: ProductRepository,
    private val categoryRepository: CategoryRepository,
    private val customerRepository: CustomerRepository,
    private val saleRepository: SaleRepository
) : ViewModel() {

    private val form = MutableStateFlow(SaleFormValues())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val listsFlow: Flow<SaleLists> =
        appSettingsRepository.observeActiveBusiness()
            .flatMapLatest { business ->
                if (business == null) {
                    flowOf(SaleLists())
                } else {
                    combine(
                        productRepository.observeProducts(business.id),
                        categoryRepository.observeIncomeCategories(business.id),
                        customerRepository.observeCustomers(business.id)
                    ) { products, categories, customers ->
                        SaleLists(
                            businessId = business.id,
                            products = products,
                            categories = categories,
                            customers = customers
                        )
                    }
                }
            }

    val uiState: StateFlow<SaleFormUiState> =
        combine(listsFlow, form) { lists, values ->

            val productId = values.selectedProductId
                ?: lists.products.firstOrNull()?.id

            val categoryId = values.selectedCategoryId
                ?: lists.categories.firstOrNull()?.id

            val selectedProduct = lists.products
                .firstOrNull { it.id == productId }

            val quantity = Quantity.parse(values.quantityText)

            val total = if (
                selectedProduct != null &&
                quantity != null &&
                selectedProduct.unit.accepts(quantity)
            ) {
                val price = Money.parse(values.unitPriceText)
                if (price != null && price > 0L) {
                    Quantity.lineTotalPoisha(price, quantity)
                } else {
                    null
                }
            } else {
                null
            }

            SaleFormUiState(
                isLoading = false,
                businessId = lists.businessId,
                products = lists.products,
                categories = lists.categories,
                customers = lists.customers,
                selectedProductId = productId,
                quantityText = values.quantityText,
                unitPriceText = values.unitPriceText,
                totalPoisha = total,
                selectedDate = values.selectedDate,
                paymentMethod = values.paymentMethod,
                selectedCategoryId = categoryId,
                selectedCustomerId = values.selectedCustomerId,
                note = values.note,
                errorRes = values.errorRes,
                isSaving = values.isSaving,
                saved = values.saved
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SaleFormUiState()
        )

    fun onProductSelected(productId: Long?) {
        val product = uiState.value.products
            .firstOrNull { it.id == productId }

        form.update {
            it.copy(
                selectedProductId = productId,
                unitPriceText = product?.defaultUnitPricePoisha?.let { price ->
                    Money.toBigDecimal(price).stripTrailingZeros().toPlainString()
                } ?: "",
                errorRes = null,
                saved = false
            )
        }
    }

    fun onQuantityChanged(value: String) {
        form.update {
            it.copy(
                quantityText = value,
                errorRes = null,
                saved = false
            )
        }
    }

    fun onUnitPriceChanged(value: String) {
        form.update {
            it.copy(
                unitPriceText = value,
                errorRes = null,
                saved = false
            )
        }
    }

    fun onDateSelected(dateMillis: Long?) {
        if (dateMillis == null) return

        val date = java.time.Instant.ofEpochMilli(dateMillis)
            .atZone(ZoneOffset.UTC)
            .toLocalDate()

        form.update {
            it.copy(
                selectedDate = date,
                errorRes = null,
                saved = false
            )
        }
    }

    fun onPaymentMethodSelected(method: PaymentMethod) {
        form.update {
            it.copy(
                paymentMethod = method,
                errorRes = null
            )
        }
    }

    fun onCategorySelected(categoryId: Long?) {
        form.update {
            it.copy(
                selectedCategoryId = categoryId,
                errorRes = null
            )
        }
    }

    fun onCustomerSelected(customerId: Long?) {
        form.update {
            it.copy(
                selectedCustomerId = customerId,
                errorRes = null
            )
        }
    }

    fun onNoteChanged(value: String) {
        form.update {
            it.copy(
                note = value,
                errorRes = null
            )
        }
    }

    fun clearError() {
        form.update { it.copy(errorRes = null) }
    }

    fun savedMessageShown() {
        form.update { it.copy(saved = false) }
    }

    fun save() {
        if (form.value.isSaving) return

        viewModelScope.launch {
            val state = uiState.value
            val businessId = state.businessId
                ?: return@launch showError(R.string.error_not_found)

            val product = state.selectedProduct
                ?: return@launch showError(R.string.error_not_found)

            val quantityMilli = Quantity.parse(state.quantityText)
                ?: return@launch showError(R.string.error_invalid)

            // Every current product is sold by PIECE.
            // Fractional quantities such as 2.5 are not allowed.
            if (!product.unit.accepts(quantityMilli)) {
                return@launch showError(R.string.error_quantity_whole)
            }

            val unitPrice = when (
                val result = Validators.amountText(state.unitPriceText)
            ) {
                is RepoResult.Success -> result.value
                is RepoResult.Failure -> {
                    return@launch showError(result.error.toMessageRes())
                }
            }

            val transactionDate = state.selectedDate
                .atTime(LocalTime.now())
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()

            val validDate = when (
                val result = Validators.date(
                    com.amarhisab.app.data.repositories.ValidationField.DATE,
                    transactionDate
                )
            ) {
                is RepoResult.Success -> result.value
                is RepoResult.Failure -> {
                    return@launch showError(result.error.toMessageRes())
                }
            }

            form.update {
                it.copy(
                    isSaving = true,
                    errorRes = null,
                    saved = false
                )
            }

            try {
                when (
                    val result = saleRepository.addSale(
                        businessId = businessId,
                        input = SaleInput(
                            productId = product.id,
                            quantityMilli = quantityMilli,
                            unitPricePoisha = unitPrice,
                            transactionDate = validDate,
                            categoryId = state.selectedCategoryId,
                            customerId = state.selectedCustomerId,
                            paymentMethod = state.paymentMethod,
                            note = state.note
                        )
                    )
                ) {
                    is RepoResult.Success -> {
                        form.update {
                            it.copy(
                                quantityText = "1",
                                unitPriceText = product.defaultUnitPricePoisha?.let {
                                    Money.toBigDecimal(it)
                                        .stripTrailingZeros()
                                        .toPlainString()
                                } ?: "",
                                note = "",
                                isSaving = false,
                                errorRes = null,
                                saved = true
                            )
                        }
                    }

                    is RepoResult.Failure -> {
                        form.update {
                            it.copy(
                                isSaving = false,
                                errorRes = result.error.toMessageRes()
                            )
                        }
                    }
                }
            } catch (exception: Exception) {
                form.update {
                    it.copy(
                        isSaving = false,
                        errorRes = R.string.error_unexpected
                    )
                }
            }
        }
    }

    private fun showError(resourceId: Int) {
        form.update {
            it.copy(
                isSaving = false,
                errorRes = resourceId,
                saved = false
            )
        }
    }
}
