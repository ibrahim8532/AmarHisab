
package com.amarhisab.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amarhisab.app.R
import com.amarhisab.app.data.models.Business
import com.amarhisab.app.data.models.Customer
import com.amarhisab.app.data.models.IncomeCategory
import com.amarhisab.app.data.models.PaymentMethod
import com.amarhisab.app.data.models.Product
import com.amarhisab.app.data.models.ProductUnit
import com.amarhisab.app.data.repositories.AppClock
import com.amarhisab.app.data.repositories.AppSettingsRepository
import com.amarhisab.app.data.repositories.BlockReason
import com.amarhisab.app.data.repositories.CategoryRepository
import com.amarhisab.app.data.repositories.CustomerRepository
import com.amarhisab.app.data.repositories.MultiSaleInput
import com.amarhisab.app.data.repositories.ProductRepository
import com.amarhisab.app.data.repositories.RepoError
import com.amarhisab.app.data.repositories.RepoResult
import com.amarhisab.app.data.repositories.SaleLineInput
import com.amarhisab.app.data.repositories.SaleRepository
import com.amarhisab.app.data.repositories.ValidationField
import com.amarhisab.app.data.repositories.Validators
import com.amarhisab.app.ui.toMessageRes
import com.amarhisab.app.utils.Money
import com.amarhisab.app.utils.Quantity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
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
 * One editable product row in the sale form.
 */
data class SaleLineUiState(
    val productId: Long? = null,
    val productName: String = "",
    val unit: ProductUnit? = null,
    val quantityText: String = "",
    val unitPriceText: String = "",
    val lineTotalPoisha: Long? = null,
    val productErrorRes: Int? = null,
    val quantityErrorRes: Int? = null,
    val priceErrorRes: Int? = null
) {
    /** A completely untouched extra row: safe to ignore when saving. */
    val isBlank: Boolean
        get() = productId == null &&
            quantityText.isBlank() &&
            unitPriceText.isBlank()
}

/**
 * Everything displayed by the sale form.
 * All money values are Long poisha.
 */
data class SaleFormUiState(
    val isLoading: Boolean = true,
    val businessId: Long? = null,
    val products: List<Product> = emptyList(),
    val categories: List<IncomeCategory> = emptyList(),
    val customers: List<Customer> = emptyList(),

    // Multiple product rows
    val saleLines: List<SaleLineUiState> = emptyList(),

    // Backward-compatible fields for the existing single-product screen
    val selectedProductId: Long? = null,
    val selectedUnit: ProductUnit? = null,
    val quantityText: String = "",
    val unitPriceText: String = "",

    // Totals
    val totalPoisha: Long? = null,
    val receivedNowText: String = "",
    val creditPoisha: Long? = null,

    val creditDueDate: LocalDate? = null,
    val selectedDate: LocalDate = LocalDate.now(),
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val selectedCategoryId: Long? = null,
    val selectedCustomerId: Long? = null,
    val noteText: String = "",

    val productErrorRes: Int? = null,
    val quantityErrorRes: Int? = null,
    val priceErrorRes: Int? = null,
    val receivedErrorRes: Int? = null,
    val customerErrorRes: Int? = null,
    val noteErrorRes: Int? = null,
    val formErrorRes: Int? = null,

    val isSaving: Boolean = false,
    val saved: Boolean = false
) {
    val canSave: Boolean
        get() = !isLoading && businessId != null && !isSaving && !saved

    val datePickerMillis: Long
        get() = selectedDate.atStartOfDay(ZoneOffset.UTC)
            .toInstant().toEpochMilli()

    val creditDueDatePickerMillis: Long?
        get() = creditDueDate
            ?.atStartOfDay(ZoneOffset.UTC)
            ?.toInstant()
            ?.toEpochMilli()
}

/**
 * ViewModel for a sale containing one or more products.
 */
class SaleFormViewModel(
    appSettingsRepository: AppSettingsRepository,
    productRepository: ProductRepository,
    categoryRepository: CategoryRepository,
    private val customerRepository: CustomerRepository,
    private val saleRepository: SaleRepository,
    private val clock: AppClock = AppClock.System
) : ViewModel() {

    private val requestId = UUID.randomUUID().toString()

    private class Lists(
        val business: Business?,
        val products: List<Product>,
        val categories: List<IncomeCategory>,
        val customers: List<Customer>
    )

    private data class LineDraft(
        val productId: Long? = null,
        val quantityText: String = "",
        val unitPriceText: String = ""
    )

    private data class FormInput(
        val lines: List<LineDraft> = emptyList(),
        val receivedNowText: String = "",
        val creditDueDate: LocalDate? = null,
        val selectedDate: LocalDate,
        val paymentMethod: PaymentMethod = PaymentMethod.CASH,
        val categoryId: Long? = null,
        val categoryTouched: Boolean = false,
        val customerId: Long? = null,
        val noteText: String = "",
        val receivedErrorRes: Int? = null,
        val customerErrorRes: Int? = null,
        val noteErrorRes: Int? = null,
        val formErrorRes: Int? = null,
        val isSaving: Boolean = false,
        val saved: Boolean = false
    )

    private val form = MutableStateFlow(
        FormInput(selectedDate = today())
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val listsFlow: Flow<Lists> =
        appSettingsRepository.observeActiveBusiness()
            .flatMapLatest<Business?, Lists> { business ->
                if (business == null) {
                    flowOf(
                        Lists(
                            null,
                            emptyList(),
                            emptyList(),
                            emptyList()
                        )
                    )
                } else {
                    combine(
                        productRepository.observeProducts(business.id),
                        categoryRepository.observeIncomeCategories(business.id),
                        customerRepository.observeCustomers(business.id)
                    ) { products, categories, customers ->
                        Lists(business, products, categories, customers)
                    }
                }
            }

    val uiState: StateFlow<SaleFormUiState> =
        combine(listsFlow, form) { lists, input ->

            val saleLines = input.lines.map { line ->
                val product = line.productId
                    ?.let { id ->
                        lists.products.firstOrNull { it.id == id }
                    }

                val quantity = Quantity.parse(line.quantityText)
                    ?.takeIf { product == null || product.unit.accepts(it) }

                val price = Validators.amountText(
                    line.unitPriceText
                ).getOrNull()

                val lineTotal =
                    if (quantity != null && price != null) {
                        Quantity.lineTotalPoisha(price, quantity)
                    } else {
                        null
                    }

                SaleLineUiState(
                    productId = product?.id,
                    productName = product?.name.orEmpty(),
                    unit = product?.unit,
                    quantityText = line.quantityText,
                    unitPriceText = line.unitPriceText,
                    lineTotalPoisha = lineTotal,
                    productErrorRes =
                        if (line.productId != null && product == null) {
                            R.string.error_select_product
                        } else null,
                    quantityErrorRes =
                        if (line.quantityText.isNotBlank() && quantity == null) {
                            R.string.error_quantity_invalid
                        } else null,
                    priceErrorRes =
                        if (line.unitPriceText.isNotBlank() && price == null) {
                            R.string.error_price_invalid
                        } else null
                )
            }

            // Completely blank extra rows are ignored, so adding a row
            // and leaving it empty does not block the sale.
            val filledLines = saleLines.filter { !it.isBlank }

            var total = 0L
            var totalValid = filledLines.isNotEmpty()

            for (line in filledLines) {
                val amount = line.lineTotalPoisha
                if (amount == null || amount <= 0L ||
                    amount > Validators.MAX_AMOUNT_POISHA - total
                ) {
                    totalValid = false
                    break
                }
                total += amount
            }

            val totalPoisha = if (totalValid) total else null
            val credit = computeCredit(totalPoisha, input.receivedNowText)

            val firstLine = saleLines.firstOrNull()
            val firstProduct = firstLine?.productId
                ?.let { id -> lists.products.firstOrNull { it.id == id } }

            val categoryId =
                if (input.categoryTouched) {
                    input.categoryId?.takeIf { id ->
                        lists.categories.any { it.id == id }
                    }
                } else {
                    lists.categories.firstOrNull()?.id
                }

            val customerId = input.customerId?.takeIf { id ->
                lists.customers.any { it.id == id }
            }

            SaleFormUiState(
                isLoading = false,
                businessId = lists.business?.id,
                products = lists.products,
                categories = lists.categories,
                customers = lists.customers,
                saleLines = saleLines,

                selectedProductId = firstProduct?.id,
                selectedUnit = firstProduct?.unit,
                quantityText = firstLine?.quantityText.orEmpty(),
                unitPriceText = firstLine?.unitPriceText.orEmpty(),

                totalPoisha = totalPoisha,
                receivedNowText = input.receivedNowText,
                creditPoisha = credit,

                creditDueDate = input.creditDueDate,
                selectedDate = input.selectedDate,
                paymentMethod = input.paymentMethod,
                selectedCategoryId = categoryId,
                selectedCustomerId = customerId,
                noteText = input.noteText,

                receivedErrorRes = input.receivedErrorRes,
                customerErrorRes = input.customerErrorRes,
                noteErrorRes = input.noteErrorRes,
                formErrorRes = input.formErrorRes,

                isSaving = input.isSaving,
                saved = input.saved
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SaleFormUiState()
        )

    // ---------------------------------------------------------
    // Multiple product row events
    // ---------------------------------------------------------

    /** Adds a blank product row. */
    fun addProductLine() {
        form.update { current ->
            if (current.lines.size >= MAX_SALE_ITEMS) {
                current.copy(formErrorRes = R.string.error_out_of_range)
            } else {
                current.copy(
                    lines = current.lines + LineDraft(),
                    formErrorRes = null
                )
            }
        }
    }

    /** Selects a product for a specific row. */
    fun onLineProductSelected(index: Int, productId: Long) {
        val product = uiState.value.products
            .firstOrNull { it.id == productId } ?: return

        form.update { current ->
            val lines = current.lines.toMutableList()
            if (index !in lines.indices) return@update current

            val old = lines[index]
            val usualPrice = product.defaultUnitPricePoisha

            lines[index] = old.copy(
                productId = productId,
                unitPriceText = usualPrice?.let {
                    Money.toBigDecimal(it)
                        .stripTrailingZeros()
                        .toPlainString()
                } ?: old.unitPriceText
            )

            current.copy(lines = lines, formErrorRes = null)
        }
    }

    fun onLineQuantityChanged(index: Int, text: String) {
        updateLine(index) {
            it.copy(quantityText = text.take(MAX_INPUT_LENGTH))
        }
    }

    fun onLineUnitPriceChanged(index: Int, text: String) {
        updateLine(index) {
            it.copy(unitPriceText = text.take(MAX_INPUT_LENGTH))
        }
    }

    /** Removes a product row. */
    fun removeProductLine(index: Int) {
        form.update { current ->
            if (index !in current.lines.indices) {
                current
            } else {
                current.copy(
                    lines = current.lines.filterIndexed { i, _ -> i != index },
                    formErrorRes = null
                )
            }
        }
    }

    private fun updateLine(
        index: Int,
        transform: (LineDraft) -> LineDraft
    ) {
        form.update { current ->
            if (index !in current.lines.indices) {
                current
            } else {
                val lines = current.lines.toMutableList()
                lines[index] = transform(lines[index])
                current.copy(lines = lines, formErrorRes = null)
            }
        }
    }

    // ---------------------------------------------------------
    // Backward-compatible single-product screen events
    // ---------------------------------------------------------

    fun onProductSelected(productId: Long) {
        val product = uiState.value.products
            .firstOrNull { it.id == productId } ?: return

        form.update { current ->
            val lines = current.lines.toMutableList()
            val usualPrice = product.defaultUnitPricePoisha
                ?.let {
                    Money.toBigDecimal(it)
                        .stripTrailingZeros()
                        .toPlainString()
                }

            val newLine = LineDraft(
                productId = productId,
                quantityText = lines.firstOrNull()?.quantityText.orEmpty(),
                unitPriceText = usualPrice
                    ?: lines.firstOrNull()?.unitPriceText.orEmpty()
            )

            if (lines.isEmpty()) {
                lines.add(newLine)
            } else {
                lines[0] = newLine
            }

            current.copy(lines = lines, formErrorRes = null)
        }
    }

    fun onQuantityChanged(text: String) {
        if (form.value.lines.isEmpty()) addProductLine()
        onLineQuantityChanged(0, text)
    }

    fun onUnitPriceChanged(text: String) {
        if (form.value.lines.isEmpty()) addProductLine()
        onLineUnitPriceChanged(0, text)
    }

    // ---------------------------------------------------------
    // Other form events
    // ---------------------------------------------------------

    fun onReceivedNowChanged(text: String) {
        form.update {
            it.copy(
                receivedNowText = text.take(MAX_INPUT_LENGTH),
                receivedErrorRes = null,
                customerErrorRes = null,
                formErrorRes = null
            )
        }
    }

    fun onDateSelected(utcMillis: Long?) {
        if (utcMillis == null) return
        val date = Instant.ofEpochMilli(utcMillis)
            .atZone(ZoneOffset.UTC)
            .toLocalDate()

        form.update { it.copy(selectedDate = date, formErrorRes = null) }
    }

    fun onCreditDueDateSelected(utcMillis: Long?) {
        val date = utcMillis?.let {
            Instant.ofEpochMilli(it)
                .atZone(ZoneOffset.UTC)
                .toLocalDate()
        }
        form.update { it.copy(creditDueDate = date, formErrorRes = null) }
    }

    fun onPaymentMethodSelected(method: PaymentMethod) {
        form.update { it.copy(paymentMethod = method) }
    }

    fun onCategorySelected(categoryId: Long?) {
        form.update {
            it.copy(categoryId = categoryId, categoryTouched = true)
        }
    }

    fun onCustomerSelected(customerId: Long?) {
        form.update {
            it.copy(customerId = customerId, customerErrorRes = null)
        }
    }
fun addCustomer(
    name: String,
    phone: String,
    address: String,
    onComplete: (Boolean) -> Unit
) {
    val businessId = uiState.value.businessId

    if (businessId == null) {
        onComplete(false)
        return
    }

    viewModelScope.launch {
        when (
            val result = customerRepository.addCustomer(
                businessId = businessId,
                name = name,
                phone = phone,
                address = address
            )
        ) {
            is RepoResult.Success -> {
                onCustomerSelected(result.value)
                onComplete(true)
            }

            is RepoResult.Failure -> {
                onComplete(false)
            }
        }
    }
}
    fun onNoteChanged(text: String) {
        form.update {
            it.copy(noteText = text.take(Validators.MAX_NOTES_LENGTH))
        }
    }

    // ---------------------------------------------------------
    // Save
    // ---------------------------------------------------------

    fun save() {
        val current = form.value
        if (current.isSaving || current.saved) return

        val state = uiState.value
        val businessId = state.businessId ?: return

        // Ignore completely blank extra rows; they must not reach the
        // database or block saving the filled rows.
        val filledLines = current.lines.filter { line ->
            !(line.productId == null &&
                line.quantityText.isBlank() &&
                line.unitPriceText.isBlank())
        }

        val errors = mutableListOf<Boolean>()
        val validLines = mutableListOf<SaleLineInput>()
        var totalPoisha = 0L

        for (line in filledLines) {
            val product = state.products.firstOrNull {
                it.id == line.productId
            }

            val quantity = Quantity.parse(line.quantityText)
                ?.takeIf { product != null && product.unit.accepts(it) }

            val price = Validators.amountText(
                line.unitPriceText
            ).getOrNull()

            val lineTotal =
                if (quantity != null && price != null) {
                    Quantity.lineTotalPoisha(price, quantity)
                } else null

            val valid = product != null &&
                quantity != null &&
                price != null &&
                lineTotal != null &&
                lineTotal > 0L &&
                lineTotal <= Validators.MAX_AMOUNT_POISHA - totalPoisha

            errors.add(!valid)

            if (valid) {
                totalPoisha += lineTotal!!

                validLines.add(
                    SaleLineInput(
                        productId = product!!.id,
                        quantityMilli = quantity!!,
                        unitPricePoisha = price!!
                    )
                )
            }
        }

        if (filledLines.isEmpty() || errors.any { it } ||
            validLines.size != filledLines.size
        ) {
            form.update {
                it.copy(formErrorRes = R.string.error_out_of_range)
            }
            return
        }

        val receivedText = current.receivedNowText.trim()
        val receivedNow =
            if (receivedText.isEmpty()) null else Money.parse(receivedText)

        val receivedErrorRes = when {
            receivedText.isNotEmpty() && receivedNow == null ->
                R.string.error_received_invalid

            receivedNow != null &&
                (receivedNow < 0L || receivedNow > totalPoisha) ->
                R.string.error_received_exceeds_total

            else -> null
        }

        val received = receivedNow ?: totalPoisha
        val credit = Money.subtract(totalPoisha, received)

        val customerId = state.selectedCustomerId
        val customerErrorRes =
            if (credit > 0L && customerId == null) {
                R.string.error_customer_required
            } else null

        if (receivedErrorRes != null || customerErrorRes != null) {
            form.update {
                it.copy(
                    receivedErrorRes = receivedErrorRes,
                    customerErrorRes = customerErrorRes
                )
            }
            return
        }

        form.update {
            it.copy(
                isSaving = true,
                receivedErrorRes = null,
                customerErrorRes = null,
                formErrorRes = null
            )
        }

        val now = clock.nowMillis()
        val zone = ZoneId.systemDefault()
        val timeOfDay = Instant.ofEpochMilli(now)
            .atZone(zone)
            .toLocalTime()

        val transactionDate = current.selectedDate
            .atTime(timeOfDay)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

        val creditDueMillis =
            if (credit > 0L) {
                current.creditDueDate
                    ?.atStartOfDay(zone)
                    ?.toInstant()
                    ?.toEpochMilli()
            } else null

        val input = MultiSaleInput(
            items = validLines,
            transactionDate = transactionDate,
            requestId = requestId,
            receivedNowPoisha = receivedNow,
            creditDueDate = creditDueMillis,
            categoryId = state.selectedCategoryId,
            customerId = customerId,
            paymentMethod = current.paymentMethod,
            note = current.noteText
        )

        viewModelScope.launch {
            when (val result = saleRepository.addSale(businessId, input)) {
                is RepoResult.Success -> {
                    form.update {
                        it.copy(isSaving = false, saved = true)
                    }
                }

                is RepoResult.Failure -> showFailure(result.error)
            }
        }
    }

    // ---------------------------------------------------------
    // Error handling
    // ---------------------------------------------------------

    private fun showFailure(error: RepoError) {
        if (
            error is RepoError.Blocked &&
            error.reason == BlockReason.TRANSACTION_ALREADY_SAVED
        ) {
            form.update {
                it.copy(isSaving = false, saved = true)
            }
            return
        }

        val messageRes = error.toMessageRes()
        val field = (error as? RepoError.Validation)?.field

        form.update {
            it.copy(
                isSaving = false,
                customerErrorRes =
                    if (field == ValidationField.CUSTOMER) {
                        messageRes
                    } else {
                        it.customerErrorRes
                    },
                noteErrorRes =
                    if (field == ValidationField.NOTES) {
                        messageRes
                    } else {
                        it.noteErrorRes
                    },
                formErrorRes =
                    if (
                        field == ValidationField.CUSTOMER ||
                        field == ValidationField.NOTES
                    ) {
                        it.formErrorRes
                    } else {
                        messageRes
                    }
            )
        }
    }

    // ---------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------

    private fun today(): LocalDate =
        Instant.ofEpochMilli(clock.nowMillis())
            .atZone(ZoneId.systemDefault())
            .toLocalDate()

    private fun computeCredit(
        total: Long?,
        receivedText: String
    ): Long? {
        if (total == null) return null

        val text = receivedText.trim()
        val received =
            if (text.isEmpty()) total else Money.parse(text) ?: return null

        if (received < 0L || received > total) return null

        return Money.subtract(total, received)
    }

    private companion object {
        const val MAX_INPUT_LENGTH = 20
        const val MAX_SALE_ITEMS = 100
    }
}
