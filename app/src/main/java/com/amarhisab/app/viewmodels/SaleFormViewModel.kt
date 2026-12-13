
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
import com.amarhisab.app.data.repositories.ValidationField
import com.amarhisab.app.data.repositories.Validators
import com.amarhisab.app.data.repositories.toMessageRes
import com.amarhisab.app.data.models.ProductUnit
import com.amarhisab.app.utils.Quantity
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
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
    val totalPoisha: Long = 0L,

    val selectedDate: Long = System.currentTimeMillis(),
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

    val selectedProductUnit: ProductUnit
        get() = selectedProduct?.unit ?: ProductUnit.PIECE

    val datePickerMillis: Long
        get() = selectedDate

    val canSave: Boolean
        get() = !isLoading &&
            !isSaving &&
            businessId != null &&
            selectedProduct != null &&
            totalPoisha > 0L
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
    val selectedDate: Long = todayStartMillis(),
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

    private val listsFlow = appSettingsRepository
        .observeActiveBusiness()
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

            val product = lists.products.firstOrNull {
                it.id == values.selectedProductId
            } ?: lists.products.firstOrNull()

            val quantityMilli = Quantity.parse(values.quantityText)
            val unitPricePoisha = parseAmountPoisha(values.unitPriceText)

            val total = if (
                quantityMilli != null &&
                product != null &&
                product.unit.accepts(quantityMilli) &&
                unitPricePoisha != null &&
                unitPricePoisha > 0L
            ) {
                Quantity.lineTotalPoisha(
                    quantityMilli,
                    unitPricePoisha
                )
            } else {
                0L
            }

            SaleFormUiState(
                isLoading = false,
                businessId = lists.businessId,
                products = lists.products,
                categories = lists.categories,
                customers = lists.customers,
                selectedProductId = product?.id,
                quantityText = values.quantityText,
                unitPriceText = values.unitPriceText,
                totalPoisha = total,
                selectedDate = values.selectedDate,
                paymentMethod = values.paymentMethod,
                selectedCategoryId = values.selectedCategoryId
                    ?: lists.categories.firstOrNull()?.id,
                selectedCustomerId = values.selectedCustomerId,
                note = values.note,
                errorRes = values.errorRes,
                isSaving = values.isSaving,
                saved = values.saved
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            SaleFormUiState()
        )

    fun onProductSelected(productId: Long) {
        val product = uiState.value.products.firstOrNull {
            it.id == productId
        } ?: return

        form.value = form.value.copy(
            selectedProductId = productId,
            unitPriceText = formatPoisha(product.defaultUnitPricePoisha),
            errorRes = null,
            saved = false
        )
    }

    fun onQuantityChanged(value: String) {
        form.value = form.value.copy(
            quantityText = value,
            errorRes = null,
            saved = false
        )
    }

    fun onUnitPriceChanged(value: String) {
        form.value = form.value.copy(
            unitPriceText = value,
            errorRes = null,
            saved = false
        )
    }

    fun onDateSelected(value: Long) {
        form.value = form.value.copy(
            selectedDate = value,
            errorRes = null,
            saved = false
        )
    }

    fun onPaymentMethodSelected(value: PaymentMethod) {
        form.value = form.value.copy(
            paymentMethod = value,
            errorRes = null
        )
    }

    fun onCategorySelected(value: Long?) {
        form.value = form.value.copy(
            selectedCategoryId = value,
            errorRes = null
        )
    }

    fun onCustomerSelected(value: Long?) {
        form.value = form.value.copy(
            selectedCustomerId = value,
            errorRes = null
        )
    }

    fun onNoteChanged(value: String) {
        form.value = form.value.copy(
            note = value,
            errorRes = null
        )
    }

    fun clearError() {
        form.value = form.value.copy(errorRes = null)
    }

    fun savedMessageShown() {
        form.value = form.value.copy(saved = false)
    }

    fun save() {
        val state = uiState.value

        if (state.isSaving) return

        val businessId = state.businessId
        if (businessId == null) {
            showError(R.string.error_unexpected)
            return
        }

        val product = state.selectedProduct
        if (product == null) {
            showError(R.string.error_required)
            return
        }

        val quantityMilli = Quantity.parse(state.quantityText)
        if (quantityMilli == null || quantityMilli <= 0L) {
            showError(R.string.error_invalid)
            return
        }

        if (!product.unit.accepts(quantityMilli)) {
            showError(R.string.error_quantity_whole)
            return
        }

        val unitPricePoisha = parseAmountPoisha(state.unitPriceText)
        if (unitPricePoisha == null || unitPricePoisha <= 0L) {
            showError(R.string.error_invalid)
            return
        }

        val totalPoisha = try {
            Quantity.lineTotalPoisha(
                quantityMilli,
                unitPricePoisha
            )
        } catch (_: Exception) {
            showError(R.string.error_out_of_range)
            return
        }

        if (totalPoisha <= 0L) {
            showError(R.string.error_out_of_range)
            return
        }

        val dateResult = Validators.date(
            ValidationField.DATE,
            state.selectedDate
        )

        if (dateResult is RepoResult.Failure) {
            showError(dateResult.error.toMessageRes())
            return
        }

        val validDate = (dateResult as RepoResult.Success).value

        form.value = form.value.copy(
            isSaving = true,
            errorRes = null
        )

        viewModelScope.launch {
            try {
                val result = saleRepository.addSale(
                    businessId = businessId,
                    input = SaleInput(
                        productId = product.id,
                        quantityMilli = quantityMilli,
                        unitPricePoisha = unitPricePoisha,
                        transactionDate = validDate,
                        categoryId = state.selectedCategoryId,
                        customerId = state.selectedCustomerId,
                        paymentMethod = state.paymentMethod,
                        note = state.note.trim().ifBlank { null }
                    )
                )

                when (result) {
                    is RepoResult.Success -> {
                        form.value = SaleFormValues(
                            selectedProductId = product.id,
                            unitPriceText = formatPoisha(
                                product.defaultUnitPricePoisha
                            ),
                            selectedDate = todayStartMillis(),
                            paymentMethod = PaymentMethod.CASH,
                            selectedCategoryId = state.selectedCategoryId,
                            isSaving = false,
                            saved = true
                        )
                    }

                    is RepoResult.Failure -> {
                        form.value = form.value.copy(
                            isSaving = false,
                            errorRes = result.error.toMessageRes()
                        )
                    }
                }
            } catch (_: Exception) {
                form.value = form.value.copy(
                    isSaving = false,
                    errorRes = R.string.error_unexpected
                )
            }
        }
    }

    private fun showError(messageRes: Int) {
        form.value = form.value.copy(
            errorRes = messageRes,
            isSaving = false
        )
    }

    private fun parseAmountPoisha(text: String): Long? {
        val normalized = normalizeDigits(text.trim())
            .replace("৳", "")
            .replace(" ", "")

        if (normalized.isBlank()) return null

        val validFormat = Regex(
            "^(?:\\d+|[1-9]\\d{0,2}(?:,\\d{3})+)(?:\\.\\d{1,2})?$"
        )

        if (!validFormat.matches(normalized)) return null

        return try {
            val amount = BigDecimal(normalized.replace(",", ""))
                .movePointRight(2)
                .setScale(0, RoundingMode.HALF_UP)

            if (amount.signum() <= 0) return null
            amount.longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    private fun normalizeDigits(value: String): String {
        val bangla = "০১২৩৪৫৬৭৮৯"
        val english = "0123456789"

        return buildString {
            value.forEach { character ->
                val index = bangla.indexOf(character)
                append(
                    if (index >= 0) english[index]
                    else character
                )
            }
        }
    }

    private fun formatPoisha(poisha: Long): String {
        if (poisha <= 0L) return ""

        return BigDecimal.valueOf(poisha)
            .movePointLeft(2)
            .stripTrailingZeros()
            .toPlainString()
    }
}

private fun todayStartMillis(): Long {
    return Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
