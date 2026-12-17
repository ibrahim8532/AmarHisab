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
import com.amarhisab.app.data.repositories.ProductRepository
import com.amarhisab.app.data.repositories.RepoError
import com.amarhisab.app.data.repositories.RepoResult
import com.amarhisab.app.data.repositories.SaleInput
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
 * Everything the sale (add income) form shows. All money is Long poisha.
 * Fields ending in ErrorRes hold a string resource id, or null when there is no error.
 */
data class SaleFormUiState(
    val isLoading: Boolean = true,
    val businessId: Long? = null,
    val products: List<Product> = emptyList(),
    val categories: List<IncomeCategory> = emptyList(),
    val customers: List<Customer> = emptyList(),
    val selectedProductId: Long? = null,
    /** Unit of the selected product (to show next to the quantity and price). */
    val selectedUnit: ProductUnit? = null,
    val quantityText: String = "",
    val unitPriceText: String = "",
    /** Quantity x price, or null while either of them is empty or not valid. */
    val totalPoisha: Long? = null,
    /** What the user typed for "received now". Empty means the full amount was received. */
    val receivedNowText: String = "",
    /**
     * The part of the total that is on credit (total minus received now), or null while
     * the total or the received amount is not known or not valid. 0 means no credit.
     */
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
    /** Any other problem (date, amount too large, product gone...). */
    val formErrorRes: Int? = null,
    val isSaving: Boolean = false,
    /** True after the sale was saved. The screen shows a message and goes back. */
    val saved: Boolean = false
) {
    val canSave: Boolean
        get() = !isLoading && businessId != null && !isSaving && !saved

    /** The date picker works in UTC midnight milliseconds. */
    val datePickerMillis: Long
        get() = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    /** Same for the credit due date, or null when none is chosen. */
    val creditDueDatePickerMillis: Long?
        get() = creditDueDate?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
}

/**
 * ViewModel of the sale form. It holds no Context. Database work happens inside the
 * repositories (on the IO dispatcher), never on the main thread.
 *
 * Lists (products, income categories, customers) always belong to the active
 * business and switch automatically if the active business changes.
 *
 * Save-once protection: [requestId] is created when this ViewModel is created and is
 * used for every save attempt, so a double tap or a retry can never create a second
 * sale. Scope this ViewModel to the form's own navigation entry, so that each time the
 * form is opened for a new sale it gets a new ViewModel and therefore a new requestId.
 */
class SaleFormViewModel(
    appSettingsRepository: AppSettingsRepository,
    productRepository: ProductRepository,
    categoryRepository: CategoryRepository,
    customerRepository: CustomerRepository,
    private val saleRepository: SaleRepository,
    private val clock: AppClock = AppClock.System
) : ViewModel() {

    private val requestId: String = UUID.randomUUID().toString()

    private class Lists(
        val business: Business?,
        val products: List<Product>,
        val categories: List<IncomeCategory>,
        val customers: List<Customer>
    )

    /** What the user typed or chose. Lists and totals are added in [uiState]. */
    private data class FormInput(
        val selectedProductId: Long? = null,
        val quantityText: String = "",
        val unitPriceText: String = "",
        val receivedNowText: String = "",
        val creditDueDate: LocalDate? = null,
        val selectedDate: LocalDate,
        val paymentMethod: PaymentMethod = PaymentMethod.CASH,
        val categoryId: Long? = null,
        /** False until the user picks a category, so the first one is pre-selected. */
        val categoryTouched: Boolean = false,
        val customerId: Long? = null,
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
    )

    private val form = MutableStateFlow(FormInput(selectedDate = today()))

    @OptIn(ExperimentalCoroutinesApi::class)
    private val listsFlow: Flow<Lists> =
        appSettingsRepository.observeActiveBusiness()
            .flatMapLatest<Business?, Lists> { business ->
                if (business == null) {
                    flowOf(Lists(null, emptyList(), emptyList(), emptyList()))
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
            // A chosen id only counts while it is still in the list (for example a
            // product deleted while the form is open is dropped).
            val product = input.selectedProductId
                ?.let { id -> lists.products.firstOrNull { it.id == id } }
            val categoryId = if (input.categoryTouched) {
                input.categoryId?.takeIf { id -> lists.categories.any { it.id == id } }
            } else {
                lists.categories.firstOrNull()?.id
            }
            val customerId = input.customerId
                ?.takeIf { id -> lists.customers.any { it.id == id } }

            val total = computeTotal(input.quantityText, input.unitPriceText, product?.unit)
            val credit = computeCredit(total, input.receivedNowText)

            SaleFormUiState(
                isLoading = false,
                businessId = lists.business?.id,
                products = lists.products,
                categories = lists.categories,
                customers = lists.customers,
                selectedProductId = product?.id,
                selectedUnit = product?.unit,
                quantityText = input.quantityText,
                unitPriceText = input.unitPriceText,
                totalPoisha = total,
                receivedNowText = input.receivedNowText,
                creditPoisha = credit,
                creditDueDate = input.creditDueDate,
                selectedDate = input.selectedDate,
                paymentMethod = input.paymentMethod,
                selectedCategoryId = categoryId,
                selectedCustomerId = customerId,
                noteText = input.noteText,
                productErrorRes = input.productErrorRes,
                quantityErrorRes = input.quantityErrorRes,
                priceErrorRes = input.priceErrorRes,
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

    // ---------- Form events ----------

    /** Picks a product. If it has a usual price, the price field is filled with it. */
    fun onProductSelected(productId: Long) {
        val product = uiState.value.products.firstOrNull { it.id == productId } ?: return
        val usualPrice = product.defaultUnitPricePoisha
        form.update { f ->
            f.copy(
                selectedProductId = productId,
                productErrorRes = null,
                quantityErrorRes = null,
                formErrorRes = null,
                unitPriceText = if (usualPrice != null) {
                    Money.toBigDecimal(usualPrice).stripTrailingZeros().toPlainString()
                } else {
                    f.unitPriceText
                },
                priceErrorRes = if (usualPrice != null) null else f.priceErrorRes
            )
        }
    }

    fun onQuantityChanged(text: String) {
        form.update {
            it.copy(
                quantityText = text.take(MAX_INPUT_LENGTH),
                quantityErrorRes = null,
                formErrorRes = null
            )
        }
    }

    fun onUnitPriceChanged(text: String) {
        form.update {
            it.copy(
                unitPriceText = text.take(MAX_INPUT_LENGTH),
                priceErrorRes = null,
                formErrorRes = null
            )
        }
    }

    /** What was received now. Empty text means the full amount was received. */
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

    /** [utcMillis] comes from the Material 3 date picker (UTC midnight of the chosen day). */
    fun onDateSelected(utcMillis: Long?) {
        if (utcMillis == null) return
        val date = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
        form.update { it.copy(selectedDate = date, formErrorRes = null) }
    }

    /** Pass null to remove the credit due date. */
    fun onCreditDueDateSelected(utcMillis: Long?) {
        val date = utcMillis?.let {
            Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
        }
        form.update { it.copy(creditDueDate = date, formErrorRes = null) }
    }

    fun onPaymentMethodSelected(method: PaymentMethod) {
        form.update { it.copy(paymentMethod = method) }
    }

    /** Pass null for "no category". */
    fun onCategorySelected(categoryId: Long?) {
        form.update { it.copy(categoryId = categoryId, categoryTouched = true) }
    }

    /** Pass null for "no customer". A customer is required when part of the sale is on credit. */
    fun onCustomerSelected(customerId: Long?) {
        form.update { it.copy(customerId = customerId, customerErrorRes = null) }
    }

    fun onNoteChanged(text: String) {
        form.update {
            it.copy(
                noteText = text.take(Validators.MAX_NOTES_LENGTH),
                noteErrorRes = null
            )
        }
    }

    // ---------- Save ----------

    /**
     * Checks the form and saves the sale. A second tap while saving is ignored, and the
     * same requestId is used every time, so the sale can only be saved once.
     * Field problems show under their field; other problems show in formErrorRes.
     */
    fun save() {
        val current = form.value
        if (current.isSaving || current.saved) return

        val state = uiState.value
        val businessId = state.businessId ?: return

        val productId = state.selectedProductId
        val unit = state.selectedUnit
        val customerId = state.selectedCustomerId

        val parsedQuantity = Quantity.parse(current.quantityText)
        // A quantity is only usable if it suits the product's unit (pieces: whole numbers).
        val quantity = parsedQuantity?.takeIf { unit == null || unit.accepts(it) }
        val price = Validators.amountText(current.unitPriceText).getOrNull()
        val total = if (quantity != null && price != null) {
            Quantity.lineTotalPoisha(price, quantity)
        } else {
            null
        }

        val receivedText = current.receivedNowText.trim()
        // Money.parse accepts 0 (a full credit sale); Validators.amountText would not.
        val receivedNow: Long? = if (receivedText.isEmpty()) null else Money.parse(receivedText)

        val productErrorRes = if (productId == null) R.string.error_select_product else null
        val quantityErrorRes = when {
            parsedQuantity == null -> R.string.error_quantity_invalid
            quantity == null -> R.string.error_quantity_whole
            else -> null
        }
        val priceErrorRes = if (price == null) R.string.error_price_invalid else null
        val receivedErrorRes = when {
            receivedText.isNotEmpty() && receivedNow == null -> R.string.error_received_invalid
            receivedNow != null && total != null && receivedNow > total ->
                R.string.error_received_exceeds_total
            else -> null
        }
        // Quantity and price are fine but their product does not fit a Long.
        val formErrorRes =
            if (quantity != null && price != null && total == null) R.string.error_out_of_range else null

        val credit: Long? =
            if (total != null && receivedErrorRes == null) {
                Money.subtract(total, receivedNow ?: total)
            } else {
                null
            }
        val customerErrorRes =
            if (credit != null && credit > 0L && customerId == null) {
                R.string.error_customer_required
            } else {
                null
            }

        if (productId == null || quantity == null || price == null || total == null ||
            receivedErrorRes != null || customerErrorRes != null
        ) {
            form.update {
                it.copy(
                    productErrorRes = productErrorRes,
                    quantityErrorRes = quantityErrorRes,
                    priceErrorRes = priceErrorRes,
                    receivedErrorRes = receivedErrorRes,
                    customerErrorRes = customerErrorRes,
                    formErrorRes = formErrorRes
                )
            }
            return
        }

        form.update {
            it.copy(
                isSaving = true,
                productErrorRes = null,
                quantityErrorRes = null,
                priceErrorRes = null,
                receivedErrorRes = null,
                customerErrorRes = null,
                noteErrorRes = null,
                formErrorRes = null
            )
        }

        // The chosen day plus the current time of day, in the phone's time zone.
        val now = clock.nowMillis()
        val zone = ZoneId.systemDefault()
        val timeOfDay = Instant.ofEpochMilli(now).atZone(zone).toLocalTime()
        val transactionDate = current.selectedDate
            .atTime(timeOfDay)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

        // The credit due date only matters when part of the sale is on credit.
        val creditPart = Money.subtract(total, receivedNow ?: total)
        val creditDueMillis: Long? = if (creditPart > 0L) {
            current.creditDueDate?.atStartOfDay(zone)?.toInstant()?.toEpochMilli()
        } else {
            null
        }

        val input = SaleInput(
            productId = productId,
            quantityMilli = quantity,
            unitPricePoisha = price,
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
                is RepoResult.Success -> form.update { it.copy(isSaving = false, saved = true) }
                is RepoResult.Failure -> showFailure(result.error)
            }
        }
    }

    // ---------- Helpers ----------

    private fun showFailure(error: RepoError) {
        // The same save was already done earlier (for example the answer was lost and
        // the user tapped again). That earlier save worked, so this counts as saved.
        if (error is RepoError.Blocked && error.reason == BlockReason.TRANSACTION_ALREADY_SAVED) {
            form.update { it.copy(isSaving = false, saved = true) }
            return
        }

        val messageRes = error.toMessageRes()
        val field = (error as? RepoError.Validation)?.field
        form.update {
            it.copy(
                isSaving = false,
                noteErrorRes = if (field == ValidationField.NOTES) messageRes else it.noteErrorRes,
                customerErrorRes =
                    if (field == ValidationField.CUSTOMER) messageRes else it.customerErrorRes,
                formErrorRes =
                    if (field == ValidationField.NOTES || field == ValidationField.CUSTOMER) {
                        it.formErrorRes
                    } else {
                        messageRes
                    }
            )
        }
    }

    private fun today(): LocalDate =
        Instant.ofEpochMilli(clock.nowMillis()).atZone(ZoneId.systemDefault()).toLocalDate()

    /**
     * Quantity x price in poisha, or null if either text is empty or not valid, or the
     * quantity does not suit the product's unit.
     */
    private fun computeTotal(quantityText: String, priceText: String, unit: ProductUnit?): Long? {
        val quantity = Quantity.parse(quantityText) ?: return null
        if (unit != null && !unit.accepts(quantity)) return null
        val price = Validators.amountText(priceText).getOrNull() ?: return null
        return Quantity.lineTotalPoisha(price, quantity)
    }

    /**
     * The credit part (total minus received now) for showing on screen, or null while
     * it can not be known: no total yet, the received text is not a valid amount, or it
     * is more than the total. Empty received text means everything was received (0).
     */
    private fun computeCredit(total: Long?, receivedText: String): Long? {
        if (total == null) return null
        val text = receivedText.trim()
        val received = if (text.isEmpty()) total else Money.parse(text) ?: return null
        if (received < 0L || received > total) return null
        return Money.subtract(total, received)
    }

    private companion object {
        const val MAX_INPUT_LENGTH = 20
    }
}