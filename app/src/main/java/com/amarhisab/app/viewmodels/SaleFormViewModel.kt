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
import com.amarhisab.app.data.models.SaleDraft
import com.amarhisab.app.data.repositories.AppClock
import com.amarhisab.app.data.repositories.AppSettingsRepository
import com.amarhisab.app.data.repositories.BatchResult
import com.amarhisab.app.data.repositories.CategoryRepository
import com.amarhisab.app.data.repositories.CustomerRepository
import com.amarhisab.app.data.repositories.ProductRepository
import com.amarhisab.app.data.repositories.RepoResult
import com.amarhisab.app.data.repositories.SaleRepository
import com.amarhisab.app.data.repositories.ValidationField
import com.amarhisab.app.data.repositories.Validators
import com.amarhisab.app.data.sale.DraftError
import com.amarhisab.app.data.sale.DraftLine
import com.amarhisab.app.data.sale.DraftPaymentMode
import com.amarhisab.app.data.sale.SaleDraftEntry
import com.amarhisab.app.data.sale.SaleDraftLogic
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** One editable product row in the sale form. */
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
    val isBlank: Boolean
        get() = productId == null &&
            quantityText.isBlank() &&
            unitPriceText.isBlank()
}

/** One entry in the batch list shown under the form. */
data class BatchEntryUiState(
    val draftId: Long,
    val entry: SaleDraftEntry,
    /** Existing or pending-new customer name; null means no customer. */
    val customerName: String?,
    val isNewCustomer: Boolean,
    val productSummary: String,
    val totalPoisha: Long?,
    val receivedPoisha: Long?,
    val creditPoisha: Long?,
    val error: DraftError?
) {
    val isValid: Boolean get() = error == null && totalPoisha != null
}

/**
 * Everything displayed by the sale page: the form for the next customer
 * plus the batch list collected so far. All money values are Long poisha.
 * Nothing here is in the accounts until Done succeeds.
 */
data class SaleFormUiState(
    val isLoading: Boolean = true,
    val businessId: Long? = null,
    val products: List<Product> = emptyList(),
    val categories: List<IncomeCategory> = emptyList(),
    val customers: List<Customer> = emptyList(),

    val saleLines: List<SaleLineUiState> = emptyList(),

    // Backward-compatible fields for the existing single-product screen
    val selectedProductId: Long? = null,
    val selectedUnit: ProductUnit? = null,
    val quantityText: String = "",
    val unitPriceText: String = "",

    val totalPoisha: Long? = null,
    val receivedNowText: String = "",
    val creditPoisha: Long? = null,
    val paymentMode: DraftPaymentMode = DraftPaymentMode.CASH,

    val creditDueDate: LocalDate? = null,
    val selectedDate: LocalDate = LocalDate.now(),
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val selectedCategoryId: Long? = null,
    val selectedCustomerId: Long? = null,
    /** Pending brand-new customer (created only inside the Done transaction). */
    val newCustomerName: String = "",
    val newCustomerPhone: String = "",
    val noteText: String = "",

    // Batch list
    val batchEntries: List<BatchEntryUiState> = emptyList(),
    val batchTotalPoisha: Long = 0L,
    val batchReceivedPoisha: Long = 0L,
    val batchCreditPoisha: Long = 0L,
    /** Draft id of the list entry being edited in the form, if any. */
    val editingDraftId: Long? = null,
    /** List entry marked wrong after a failed Done / validation. */
    val invalidDraftId: Long? = null,
    /** True when the form entry itself was the wrong one at Done. */
    val formInvalid: Boolean = false,
    val formHasEntry: Boolean = false,

    val receivedErrorRes: Int? = null,
    val customerErrorRes: Int? = null,
    val noteErrorRes: Int? = null,
    val formErrorRes: Int? = null,

    val isSaving: Boolean = false,
    val saved: Boolean = false,
    val savedEntryCount: Int = 0,
    val savedTotalPoisha: Long = 0L,
    val savedReceivedPoisha: Long = 0L,
    val savedCreditPoisha: Long = 0L
) {
    val canSave: Boolean
        get() = !isLoading && businessId != null && !isSaving && !saved

    /** Done is available when the list or the form holds an entry. */
    val canDone: Boolean
        get() = canSave && (batchEntries.isNotEmpty() || formHasEntry)

    val canAddToList: Boolean
        get() = canSave && formHasEntry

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
 * Batch sale entry: fill the form for one customer, add it to the list,
 * repeat all day, then Done saves every entry at once. The list and the
 * in-progress form are durable drafts (Room), so closing the app loses
 * nothing and nothing enters the accounts before Done.
 */
class SaleFormViewModel(
    appSettingsRepository: AppSettingsRepository,
    productRepository: ProductRepository,
    categoryRepository: CategoryRepository,
    private val customerRepository: CustomerRepository,
    private val saleRepository: SaleRepository,
    private val clock: AppClock = AppClock.System
) : ViewModel() {

    private class Lists(
        val business: Business?,
        val products: List<Product>,
        val categories: List<IncomeCategory>,
        val customers: List<Customer>,
        val drafts: List<SaleDraft>,
        val inProgress: SaleDraft?
    )

    private data class LineDraft(
        val productId: Long? = null,
        val quantityText: String = "",
        val unitPriceText: String = ""
    )

    private data class FormInput(
        val requestId: String = UUID.randomUUID().toString(),
        val lines: List<LineDraft> = listOf(LineDraft()),
        val receivedNowText: String = "",
        val paymentMode: DraftPaymentMode = DraftPaymentMode.CASH,
        val creditDueDate: LocalDate? = null,
        val selectedDate: LocalDate,
        val paymentMethod: PaymentMethod = PaymentMethod.CASH,
        val categoryId: Long? = null,
        val categoryTouched: Boolean = false,
        val customerId: Long? = null,
        val newCustomerName: String = "",
        val newCustomerPhone: String = "",
        val noteText: String = "",
        val editingDraftId: Long? = null,
        val invalidDraftId: Long? = null,
        val formInvalid: Boolean = false,
        val receivedErrorRes: Int? = null,
        val customerErrorRes: Int? = null,
        val noteErrorRes: Int? = null,
        val formErrorRes: Int? = null,
        val isSaving: Boolean = false,
        val saved: Boolean = false,
        val savedEntryCount: Int = 0,
        val savedTotalPoisha: Long = 0L,
        val savedReceivedPoisha: Long = 0L,
        val savedCreditPoisha: Long = 0L
    )

    private val form = MutableStateFlow(FormInput(selectedDate = today()))

    /** Serializes draft writes so autosave can never race add/Done/delete. */
    private val draftMutex = Mutex()
    private var autosaveGeneration = 0
    private var userEdited = false
    private var restoreChecked = false

    @Volatile
    private var currentBusinessId: Long? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    private val listsFlow: Flow<Lists> =
        appSettingsRepository.observeActiveBusiness()
            .flatMapLatest<Business?, Lists> { business ->
                if (business == null) {
                    flowOf(
                        Lists(
                            null, emptyList(), emptyList(),
                            emptyList(), emptyList(), null
                        )
                    )
                } else {
                    combine(
                        productRepository.observeProducts(business.id),
                        categoryRepository.observeIncomeCategories(business.id),
                        customerRepository.observeCustomers(business.id),
                        saleRepository.observeDraftList(business.id),
                        saleRepository.observeInProgressDraft(business.id)
                    ) { products, categories, customers, drafts, inProgress ->
                        Lists(
                            business, products, categories,
                            customers, drafts, inProgress
                        )
                    }
                }
            }

    init {
        // Restore the autosaved in-progress form once, before any edit.
        viewModelScope.launch {
            listsFlow.collect { lists ->
                currentBusinessId = lists.business?.id
                if (!restoreChecked && lists.business != null) {
                    restoreChecked = true
                    val draft = lists.inProgress
                    if (draft != null && !userEdited && !form.value.saved) {
                        SaleDraftLogic.decode(draft.payload)?.let { entry ->
                            form.value = entry.toFormInput(
                                requestId = draft.requestId
                            )
                        }
                    }
                }
            }
        }
    }

    val uiState: StateFlow<SaleFormUiState> =
        combine(listsFlow, form) { lists, input ->
            val saleLines = input.lines.map { line ->
                val product = line.productId
                    ?.let { id -> lists.products.firstOrNull { it.id == id } }
                val quantity = Quantity.parse(line.quantityText)
                    ?.takeIf { product == null || product.unit.accepts(it) }
                val price = Validators.amountText(line.unitPriceText).getOrNull()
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

            val validProductIds = lists.products.map { it.id }.toSet()
            val batchEntries = lists.drafts.map { draft ->
                val decoded = SaleDraftLogic.decode(draft.payload)
                val entry = decoded?.copy(requestId = draft.requestId)
                    ?: SaleDraftEntry(
                        requestId = draft.requestId,
                        saleDateEpochDay = today().toEpochDay()
                    )
                val validation = if (decoded == null) {
                    null
                } else {
                    SaleDraftLogic.validate(entry, validProductIds)
                }
                val customerName = when {
                    entry.newCustomerName.isNotBlank() -> entry.newCustomerName
                    entry.customerId != null -> lists.customers
                        .firstOrNull { it.id == entry.customerId }?.name
                    else -> null
                }
                val customerMissing = entry.customerId != null &&
                    lists.customers.none { it.id == entry.customerId }
                BatchEntryUiState(
                    draftId = draft.id,
                    entry = entry,
                    customerName = customerName,
                    isNewCustomer = entry.newCustomerName.isNotBlank(),
                    productSummary = entry.filledLines.joinToString(", ") { line ->
                        val name = lists.products
                            .firstOrNull { it.id == line.productId }?.name ?: "?"
                        "$name × ${line.quantityText}"
                    },
                    totalPoisha = validation?.amounts?.totalPoisha,
                    receivedPoisha = validation?.amounts?.receivedPoisha,
                    creditPoisha = validation?.amounts?.creditPoisha,
                    error = when {
                        decoded == null -> DraftError.INVALID_LINE
                        customerMissing -> DraftError.CUSTOMER_REQUIRED
                        else -> validation?.error
                    }
                )
            }
            val validBatch = batchEntries.filter { it.isValid }
            val batchTotal = validBatch.sumOf { it.totalPoisha ?: 0L }
            val batchReceived = validBatch.sumOf { it.receivedPoisha ?: 0L }
            val batchCredit = validBatch.sumOf { it.creditPoisha ?: 0L }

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
            val credit = computeCredit(totalPoisha, input)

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
            val formEntry = input.toEntry(categoryId)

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
                paymentMode = input.paymentMode,
                creditDueDate = input.creditDueDate,
                selectedDate = input.selectedDate,
                paymentMethod = input.paymentMethod,
                selectedCategoryId = categoryId,
                selectedCustomerId = customerId,
                newCustomerName = input.newCustomerName,
                newCustomerPhone = input.newCustomerPhone,
                noteText = input.noteText,
                batchEntries = batchEntries,
                batchTotalPoisha = batchTotal,
                batchReceivedPoisha = batchReceived,
                batchCreditPoisha = batchCredit,
                editingDraftId = input.editingDraftId,
                invalidDraftId = input.invalidDraftId,
                formInvalid = input.formInvalid,
                formHasEntry = formEntry.hasMeaningfulInput,
                receivedErrorRes = input.receivedErrorRes,
                customerErrorRes = input.customerErrorRes,
                noteErrorRes = input.noteErrorRes,
                formErrorRes = input.formErrorRes,
                isSaving = input.isSaving,
                saved = input.saved,
                savedEntryCount = input.savedEntryCount,
                savedTotalPoisha = input.savedTotalPoisha,
                savedReceivedPoisha = input.savedReceivedPoisha,
                savedCreditPoisha = input.savedCreditPoisha
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SaleFormUiState()
        )

    // ---------------------------------------------------------
    // Form mutation + autosave
    // ---------------------------------------------------------

    /** Every user edit goes through here so the draft autosaves. */
    private fun updateForm(transform: (FormInput) -> FormInput) {
        if (form.value.isSaving || form.value.saved) return
        userEdited = true
        form.update {
            transform(it).copy(formInvalid = false)
        }
        scheduleAutosave()
    }

    private fun scheduleAutosave() {
        val generation = ++autosaveGeneration
        viewModelScope.launch {
            draftMutex.withLock {
                if (generation != autosaveGeneration) return@withLock
                val businessId = currentBusinessId ?: uiState.value.businessId
                    ?: return@withLock
                val input = form.value
                if (input.saved || input.isSaving) return@withLock
                val entry = input.toEntry(resolvedCategoryId(input))
                saleRepository.saveInProgressDraft(businessId, entry)
            }
        }
    }

    private fun resolvedCategoryId(input: FormInput): Long? =
        if (input.categoryTouched) input.categoryId
        else uiState.value.selectedCategoryId

    private fun FormInput.toEntry(resolvedCategoryId: Long?): SaleDraftEntry =
        SaleDraftEntry(
            requestId = requestId,
            lines = lines.map {
                DraftLine(it.productId, it.quantityText, it.unitPriceText)
            },
            customerId = customerId,
            newCustomerName = newCustomerName,
            newCustomerPhone = newCustomerPhone,
            paymentMode = paymentMode,
            receivedNowText = receivedNowText,
            saleDateEpochDay = selectedDate.toEpochDay(),
            creditDueDateEpochDay = creditDueDate?.toEpochDay(),
            paymentMethodName = paymentMethod.name,
            categoryId = resolvedCategoryId,
            categoryTouched = true,
            note = noteText,
            editingDraftId = editingDraftId
        )

    private fun SaleDraftEntry.toFormInput(requestId: String): FormInput =
        FormInput(
            requestId = requestId,
            lines = lines.map {
                LineDraft(it.productId, it.quantityText, it.unitPriceText)
            }.ifEmpty { listOf(LineDraft()) },
            receivedNowText = receivedNowText,
            paymentMode = paymentMode,
            creditDueDate = creditDueDateEpochDay?.let { LocalDate.ofEpochDay(it) },
            selectedDate = LocalDate.ofEpochDay(saleDateEpochDay),
            paymentMethod = PaymentMethod.entries
                .firstOrNull { it.name == paymentMethodName }
                ?: PaymentMethod.CASH,
            categoryId = categoryId,
            categoryTouched = categoryTouched,
            customerId = customerId,
            newCustomerName = newCustomerName,
            newCustomerPhone = newCustomerPhone,
            noteText = note,
            editingDraftId = editingDraftId
        )

    /** Blank form for the next customer; date/category/method carry over. */
    private fun blankForm(keep: FormInput): FormInput = FormInput(
        selectedDate = keep.selectedDate,
        paymentMethod = keep.paymentMethod,
        categoryId = keep.categoryId,
        categoryTouched = keep.categoryTouched
    )

    // ---------------------------------------------------------
    // Product rows
    // ---------------------------------------------------------

    fun addProductLine() {
        updateForm { current ->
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

    fun onLineProductSelected(index: Int, productId: Long) {
        val product = uiState.value.products
            .firstOrNull { it.id == productId } ?: return
        updateForm { current ->
            val lines = current.lines.toMutableList()
            if (index !in lines.indices) return@updateForm current
            val old = lines[index]
            lines[index] = old.copy(
                productId = productId,
                unitPriceText = product.defaultUnitPricePoisha?.let {
                    Money.toBigDecimal(it).stripTrailingZeros().toPlainString()
                } ?: old.unitPriceText
            )
            current.copy(lines = lines, formErrorRes = null)
        }
    }

    fun onLineQuantityChanged(index: Int, text: String) {
        updateLine(index) { it.copy(quantityText = text.take(MAX_INPUT_LENGTH)) }
    }

    fun onLineUnitPriceChanged(index: Int, text: String) {
        updateLine(index) { it.copy(unitPriceText = text.take(MAX_INPUT_LENGTH)) }
    }

    fun removeProductLine(index: Int) {
        updateForm { current ->
            if (index !in current.lines.indices) {
                current
            } else {
                val remaining =
                    current.lines.filterIndexed { i, _ -> i != index }
                current.copy(
                    lines = remaining.ifEmpty { listOf(LineDraft()) },
                    formErrorRes = null
                )
            }
        }
    }

    private fun updateLine(index: Int, transform: (LineDraft) -> LineDraft) {
        updateForm { current ->
            if (index !in current.lines.indices) {
                current
            } else {
                val lines = current.lines.toMutableList()
                lines[index] = transform(lines[index])
                current.copy(lines = lines, formErrorRes = null)
            }
        }
    }

    fun onProductSelected(productId: Long) {
        val product = uiState.value.products
            .firstOrNull { it.id == productId } ?: return
        updateForm { current ->
            val lines = current.lines.toMutableList()
            val usualPrice = product.defaultUnitPricePoisha?.let {
                Money.toBigDecimal(it).stripTrailingZeros().toPlainString()
            }
            val newLine = LineDraft(
                productId = productId,
                quantityText = lines.firstOrNull()?.quantityText.orEmpty(),
                unitPriceText = usualPrice
                    ?: lines.firstOrNull()?.unitPriceText.orEmpty()
            )
            if (lines.isEmpty()) lines.add(newLine) else lines[0] = newLine
            current.copy(lines = lines, formErrorRes = null)
        }
    }

    fun onQuantityChanged(text: String) = onLineQuantityChanged(0, text)

    fun onUnitPriceChanged(text: String) = onLineUnitPriceChanged(0, text)

    // ---------------------------------------------------------
    // Other form events
    // ---------------------------------------------------------

    fun onPaymentModeSelected(mode: DraftPaymentMode) {
        updateForm { current ->
            val received = when (mode) {
                DraftPaymentMode.CASH -> ""
                DraftPaymentMode.CREDIT -> "0"
                DraftPaymentMode.PARTIAL ->
                    if (current.receivedNowText.isBlank() ||
                        current.receivedNowText.trim() == "0"
                    ) {
                        ""
                    } else {
                        current.receivedNowText
                    }
            }
            current.copy(
                paymentMode = mode,
                receivedNowText = received,
                receivedErrorRes = null,
                customerErrorRes = null,
                formErrorRes = null
            )
        }
    }

    fun onReceivedNowChanged(text: String) {
        updateForm {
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
            .atZone(ZoneOffset.UTC).toLocalDate()
        updateForm { it.copy(selectedDate = date, formErrorRes = null) }
    }

    fun onCreditDueDateSelected(utcMillis: Long?) {
        val date = utcMillis?.let {
            Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
        }
        updateForm { it.copy(creditDueDate = date, formErrorRes = null) }
    }

    fun onPaymentMethodSelected(method: PaymentMethod) {
        updateForm { it.copy(paymentMethod = method) }
    }

    fun onCategorySelected(categoryId: Long?) {
        updateForm { it.copy(categoryId = categoryId, categoryTouched = true) }
    }

    fun onCustomerSelected(customerId: Long?) {
        updateForm {
            it.copy(
                customerId = customerId,
                newCustomerName = "",
                newCustomerPhone = "",
                customerErrorRes = null
            )
        }
    }

    /**
     * Adds a brand-new customer to THIS entry only. No customer row is
     * created yet; that happens inside the Done transaction.
     * Returns false when the name/phone are not usable.
     */
    fun onNewCustomerAdded(name: String, phone: String): Boolean {
        val cleanName = Validators.requiredText(ValidationField.NAME, name)
            .getOrNull() ?: return false
        val cleanPhone = Validators.phone(phone).getOrNull() ?: return false
        updateForm {
            it.copy(
                customerId = null,
                newCustomerName = cleanName,
                newCustomerPhone = cleanPhone,
                customerErrorRes = null
            )
        }
        return true
    }

    fun onNoteChanged(text: String) {
        updateForm {
            it.copy(noteText = text.take(Validators.MAX_NOTES_LENGTH))
        }
    }

    // ---------------------------------------------------------
    // Batch list actions
    // ---------------------------------------------------------

    /** Validates the form and moves it into the durable batch list. */
    fun addToList() {
        val state = uiState.value
        val businessId = state.businessId ?: return
        if (form.value.isSaving || form.value.saved) return

        val entry = form.value.toEntry(resolvedCategoryId(form.value))
            .copy(lines = entryFilledLines())
        val error = validateEntry(entry, state)
        if (error != null) {
            showEntryError(error, isForm = true)
            return
        }

        form.update { it.copy(isSaving = true, formErrorRes = null) }
        autosaveGeneration++
        viewModelScope.launch {
            draftMutex.withLock {
                when (saleRepository.addDraftToList(businessId, entry)) {
                    is RepoResult.Success -> {
                        form.value = blankForm(form.value)
                    }
                    is RepoResult.Failure -> {
                        form.update {
                            it.copy(
                                isSaving = false,
                                formErrorRes = R.string.batch_save_failed
                            )
                        }
                        scheduleAutosave()
                    }
                }
            }
        }
    }

    /** Loads a list entry back into the form for editing. */
    fun editDraft(draftId: Long) {
        val state = uiState.value
        if (form.value.editingDraftId == draftId) return
        val target = state.batchEntries.firstOrNull { it.draftId == draftId }
            ?: return
        val currentEntry = form.value.toEntry(resolvedCategoryId(form.value))
        if (currentEntry.hasMeaningfulInput &&
            form.value.editingDraftId != draftId
        ) {
            form.update {
                it.copy(formErrorRes = R.string.batch_edit_blocked)
            }
            return
        }
        userEdited = true
        form.value = target.entry.toFormInput(requestId = target.entry.requestId)
            .copy(editingDraftId = draftId, invalidDraftId = null)
        scheduleAutosave()
    }

    /** Stops editing; the list entry stays exactly as it was. */
    fun cancelEdit() {
        if (form.value.editingDraftId == null) return
        form.value = blankForm(form.value)
        scheduleAutosave()
    }

    /** Removes one list entry. The accounts are not touched. */
    fun deleteDraft(draftId: Long) {
        val businessId = uiState.value.businessId ?: return
        if (form.value.isSaving || form.value.saved) return
        autosaveGeneration++
        viewModelScope.launch {
            draftMutex.withLock {
                saleRepository.deleteDraft(businessId, draftId)
                if (form.value.editingDraftId == draftId) {
                    form.value = blankForm(form.value)
                    saleRepository.clearInProgressDraft(businessId)
                }
                if (form.value.invalidDraftId == draftId) {
                    form.update { it.copy(invalidDraftId = null) }
                }
                scheduleAutosave()
            }
        }
    }

    /**
     * Done: every list entry (plus the form entry when filled) becomes a
     * separate sale in one transaction. On any invalid entry nothing is
     * saved and that entry is marked.
     */
    fun done() {
        val state = uiState.value
        val businessId = state.businessId ?: return
        if (form.value.isSaving || form.value.saved) return

        val formEntry = form.value.toEntry(resolvedCategoryId(form.value))
            .copy(lines = entryFilledLines())
            .takeIf { it.hasMeaningfulInput }

        // Local pre-check so the wrong entry is marked immediately;
        // the repository re-validates inside the transaction.
        val assembled = mutableListOf<Pair<Long?, SaleDraftEntry>>()
        state.batchEntries.forEach { assembled.add(it.draftId to it.entry) }
        if (formEntry != null) {
            val replaceAt = assembled.indexOfFirst {
                it.first == formEntry.editingDraftId
            }
            if (formEntry.editingDraftId != null && replaceAt >= 0) {
                assembled[replaceAt] = assembled[replaceAt].first to formEntry
            } else {
                assembled.add(null to formEntry)
            }
        }
        if (assembled.isEmpty()) {
            form.update { it.copy(formErrorRes = R.string.batch_empty) }
            return
        }
        for ((draftId, entry) in assembled) {
            val error = validateEntry(entry, state)
            if (error != null) {
                if (draftId == null) {
                    showEntryError(error, isForm = true)
                } else {
                    form.update {
                        it.copy(
                            invalidDraftId = draftId,
                            formErrorRes = R.string.batch_entry_invalid
                        )
                    }
                }
                return
            }
        }

        form.update {
            it.copy(
                isSaving = true,
                formErrorRes = null,
                invalidDraftId = null,
                formInvalid = false
            )
        }
        autosaveGeneration++
        viewModelScope.launch {
            draftMutex.withLock {
                when (val result =
                    saleRepository.completeBatch(businessId, formEntry)) {
                    is BatchResult.Success -> {
                        form.value = blankForm(form.value).copy(
                            saved = true,
                            savedEntryCount = result.value.entryCount,
                            savedTotalPoisha = result.value.totalPoisha,
                            savedReceivedPoisha = result.value.receivedPoisha,
                            savedCreditPoisha = result.value.creditPoisha
                        )
                    }
                    is BatchResult.Failure -> {
                        form.update {
                            it.copy(
                                isSaving = false,
                                invalidDraftId = result.invalidDraftId,
                                formInvalid = result.invalidDraftId == null &&
                                    result.invalidIndex >= 0,
                                formErrorRes = R.string.batch_done_failed
                            )
                        }
                        scheduleAutosave()
                    }
                }
            }
        }
    }

    /** Backward-compatible name: saving now means Done for the batch. */
    fun save() = done()

    // ---------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------

    private fun entryFilledLines(): List<DraftLine> =
        form.value.lines
            .map { DraftLine(it.productId, it.quantityText, it.unitPriceText) }
            .filter { !it.isBlank }

    /** Full local validation including customer/category existence. */
    private fun validateEntry(
        entry: SaleDraftEntry,
        state: SaleFormUiState
    ): DraftError? {
        val result = SaleDraftLogic.validate(
            entry, state.products.map { it.id }.toSet()
        )
        if (result.error != null) return result.error
        if (entry.customerId != null &&
            state.customers.none { it.id == entry.customerId }
        ) {
            return DraftError.CUSTOMER_REQUIRED
        }
        if (entry.categoryId != null &&
            state.categories.none { it.id == entry.categoryId }
        ) {
            return DraftError.INVALID_LINE
        }
        return null
    }

    private fun showEntryError(error: DraftError, isForm: Boolean) {
        form.update {
            it.copy(
                formInvalid = isForm,
                receivedErrorRes = when (error) {
                    DraftError.RECEIVED_INVALID,
                    DraftError.RECEIVED_OUT_OF_RANGE ->
                        R.string.error_received_exceeds_total
                    else -> it.receivedErrorRes
                },
                customerErrorRes = when (error) {
                    DraftError.CUSTOMER_REQUIRED,
                    DraftError.NEW_CUSTOMER_INVALID ->
                        R.string.new_sale_customer_required
                    else -> it.customerErrorRes
                },
                formErrorRes = when (error) {
                    DraftError.NO_PRODUCT ->
                        R.string.new_sale_save_blocked_no_product
                    DraftError.INVALID_LINE ->
                        R.string.new_sale_save_blocked_quantity_price
                    DraftError.NOTE_TOO_LONG -> R.string.error_invalid
                    else -> R.string.batch_entry_invalid
                }
            )
        }
    }

    private fun today(): LocalDate =
        Instant.ofEpochMilli(clock.nowMillis())
            .atZone(ZoneId.systemDefault()).toLocalDate()

    private fun computeCredit(total: Long?, input: FormInput): Long? {
        if (total == null) return null
        val received = when (input.paymentMode) {
            DraftPaymentMode.CASH -> total
            DraftPaymentMode.CREDIT -> 0L
            DraftPaymentMode.PARTIAL ->
                Money.parse(input.receivedNowText.trim()) ?: return null
        }
        if (received < 0L || received > total) return null
        return Money.subtract(total, received)
    }

    private companion object {
        const val MAX_INPUT_LENGTH = 20
        const val MAX_SALE_ITEMS = 100
    }
}
