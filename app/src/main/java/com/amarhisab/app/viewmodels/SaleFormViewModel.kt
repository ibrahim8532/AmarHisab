package com.amarhisab.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amarhisab.app.R
import com.amarhisab.app.data.models.Customer
import com.amarhisab.app.data.models.IncomeCategory
import com.amarhisab.app.data.models.PaymentMethod
import com.amarhisab.app.data.models.Product
import com.amarhisab.app.data.models.ProductUnit
import com.amarhisab.app.data.repositories.AppSettingsRepository
import com.amarhisab.app.data.repositories.CategoryRepository
import com.amarhisab.app.data.repositories.CustomerRepository
import com.amarhisab.app.data.repositories.ProductRepository
import com.amarhisab.app.data.repositories.RepoResult
import com.amarhisab.app.data.repositories.SaleInput
import com.amarhisab.app.data.repositories.SaleRepository
import com.amarhisab.app.data.repositories.ValidationField
import com.amarhisab.app.data.repositories.Validators
import com.amarhisab.app.ui.toMessageRes
import com.amarhisab.app.utils.Quantity
import java.math.BigDecimal
import java.util.Calendar
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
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

@OptIn(ExperimentalCoroutinesApi::class)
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

            val priceText = values.unitPriceText.ifBlank {
                product?.defaultUnitPricePoisha
                    ?.let(::formatPoisha)
                    .orEmpty()
            }

            val quantityMilli = Quantity.parse(values.quantityText)
            val unitPricePoisha = parseAmountPoisha(priceText)

            val total = if (
                quantityMilli != null &&
                product != null &&
                product.unit.accepts(quantityMilli) &&
                unitPricePoisha != null
            ) {
                Quantity.lineTotalPoisha(
                    unitPricePoisha,
                    quantityMilli
                ) ?: 0L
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
                unitPriceText = priceText,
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
            unitPriceText = formatPoisha(
                product.defaultUnitPricePoisha
            ),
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

        if (state.isSaving || form.value.isSaving) return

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

        val priceResult = Validators.amountText(state.unitPriceText)

        val unitPricePoisha = when (priceResult) {
            is RepoResult.Success -> priceResult.value
            is RepoResult.Failure -> {
                showError(priceResult.error.toMessageRes())
                return
            }
        }

        val totalPoisha = Quantity.lineTotalPoisha(
            unitPricePoisha,
            quantityMilli
        )

        if (totalPoisha == null || totalPoisha <= 0L) {
            showError(R.string.error_out_of_range)
            return
        }

        val dateResult = Validators.date(
            ValidationField.DATE,
            state.selectedDate
        )

        val validDate = when (dateResult) {
            is RepoResult.Success -> dateResult.value
            is RepoResult.Failure -> {
                showError(dateResult.error.toMessageRes())
                return
            }
        }

        // আজকের বিক্রি হলে বর্তমান সময় যুক্ত হবে।
        val saleDate = saleDateWithCurrentTime(validDate)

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
                        transactionDate = saleDate,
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
            } catch (e: CancellationException) {
                throw e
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
            BigDecimal(normalized.replace(",", ""))
                .movePointRight(2)
                .longValueExact()
                .takeIf { it > 0L }
        } catch (_: ArithmeticException) {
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

    private fun formatPoisha(poisha: Long?): String {
        if (poisha == null || poisha <= 0L) return ""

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

private fun saleDateWithCurrentTime(selectedDate: Long): Long {
    val selected = Calendar.getInstance().apply {
        timeInMillis = selectedDate
    }

    val now = Calendar.getInstance()

    val isToday =
        selected.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
        selected.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)

    if (isToday) {
        selected.set(Calendar.HOUR_OF_DAY, now.get(Calendar.HOUR_OF_DAY))
        selected.set(Calendar.MINUTE, now.get(Calendar.MINUTE))
        selected.set(Calendar.SECOND, now.get(Calendar.SECOND))
        selected.set(Calendar.MILLISECOND, now.get(Calendar.MILLISECOND))
    }

    return selected.timeInMillis
}