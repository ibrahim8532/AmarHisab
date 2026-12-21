
package com.amarhisab.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amarhisab.app.data.models.Business
import com.amarhisab.app.data.models.ExpenseCategory
import com.amarhisab.app.data.models.IncomeCategory
import com.amarhisab.app.data.models.PaymentMethod
import com.amarhisab.app.data.models.TransactionType
import com.amarhisab.app.data.repositories.AppSettingsRepository
import com.amarhisab.app.data.repositories.CategoryRepository
import com.amarhisab.app.data.repositories.RepoResult
import com.amarhisab.app.data.repositories.TransactionInput
import com.amarhisab.app.data.repositories.TransactionRepository
import com.amarhisab.app.utils.Money
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TransactionEntryUiState(
    val isLoading: Boolean = true,
    val businessId: Long? = null,
    val type: TransactionType = TransactionType.INCOME,
    val amountText: String = "",
    val selectedDateMillis: Long = System.currentTimeMillis(),
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val incomeCategories: List<IncomeCategory> = emptyList(),
    val expenseCategories: List<ExpenseCategory> = emptyList(),
    val selectedCategoryId: Long? = null,
    val noteText: String = "",
    val isSaving: Boolean = false,
    val saved: Boolean = false,
    val message: String? = null
)

private data class TransactionEntryLists(
    val business: Business?,
    val incomeCategories: List<IncomeCategory>,
    val expenseCategories: List<ExpenseCategory>
)

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionEntryViewModel(
    private val appSettingsRepository: AppSettingsRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository
) : ViewModel() {

    private val form = MutableStateFlow(TransactionEntryUiState())

    private val listsFlow =
        appSettingsRepository.observeActiveBusiness()
            .flatMapLatest { business ->
                if (business == null) {
                    flowOf(
                        TransactionEntryLists(
                            null,
                            emptyList(),
                            emptyList()
                        )
                    )
                } else {
                    combine(
                        categoryRepository.observeIncomeCategories(business.id),
                        categoryRepository.observeExpenseCategories(business.id)
                    ) { income, expense ->
                        TransactionEntryLists(
                            business,
                            income,
                            expense
                        )
                    }
                }
            }

    val uiState: StateFlow<TransactionEntryUiState> =
        combine(listsFlow, form) { lists, current ->
                        val selectedCategoryId = when (current.type) {
                TransactionType.INCOME ->
                    current.selectedCategoryId?.takeIf { id ->
                        lists.incomeCategories.any { it.id == id }
                    } ?: lists.incomeCategories.firstOrNull()?.id

                TransactionType.EXPENSE ->
                    current.selectedCategoryId?.takeIf { id ->
                        lists.expenseCategories.any { it.id == id }
                    } ?: lists.expenseCategories.firstOrNull()?.id
            }

            current.copy(
                isLoading = false,
                businessId = lists.business?.id,
                incomeCategories = lists.incomeCategories,
                expenseCategories = lists.expenseCategories,
                selectedCategoryId = selectedCategoryId
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            TransactionEntryUiState()
        )

    fun selectType(type: TransactionType) {
        form.update {
            it.copy(
                type = type,
                selectedCategoryId = null,
                saved = false,
                message = null
            )
        }
    }

    fun onAmountChanged(text: String) {
        form.update {
            it.copy(
                amountText = text.take(40),
                message = null,
                saved = false
            )
        }
    }

    fun onDateChanged(dateMillis: Long) {
        form.update {
            it.copy(
                selectedDateMillis = dateMillis,
                message = null
            )
        }
    }

    fun onPaymentMethodChanged(method: PaymentMethod) {
        form.update {
            it.copy(paymentMethod = method)
        }
    }

    fun onCategorySelected(categoryId: Long?) {
        form.update {
            it.copy(
                selectedCategoryId = categoryId,
                message = null
            )
        }
    }
fun addCategory(name: String) {
    val businessId = uiState.value.businessId
    val cleanName = name.trim()

    if (businessId == null || cleanName.isBlank()) {
        form.update {
            it.copy(message = "ক্যাটাগরির নাম লিখুন।")
        }
        return
    }

    viewModelScope.launch {
        val result = when (form.value.type) {
            TransactionType.INCOME ->
                categoryRepository.addIncomeCategory(businessId, cleanName)

            TransactionType.EXPENSE ->
                categoryRepository.addExpenseCategory(businessId, cleanName)
        }

        when (result) {
            is RepoResult.Success -> {
                form.update {
                    it.copy(
                        selectedCategoryId = result.value,
                        message = null
                    )
                }
            }

            is RepoResult.Failure -> {
                form.update {
                    it.copy(message = "ক্যাটাগরি যোগ করা যায়নি। নামটি যাচাই করুন।")
                }
            }
        }
    }
}
    

    fun onNoteChanged(text: String) {
        form.update {
            it.copy(noteText = text.take(1000))
        }
    }

    fun save() {
        val current = form.value
        val state = uiState.value

        if (current.isSaving || current.saved) return

        val businessId = state.businessId
        if (businessId == null) {
            form.update {
                it.copy(message = "আগে একটি ব্যবসা তৈরি করুন।")
            }
            return
        }

        val amount = Money.parse(current.amountText)
        if (amount == null || amount <= 0L) {
            form.update {
                it.copy(message = "সঠিক টাকার পরিমাণ লিখুন।")
            }
            return
        }

        if (current.noteText.length > 1000) {
            form.update {
                it.copy(message = "নোটের পরিমাণ বেশি হয়েছে।")
            }
            return
        }

        form.update {
            it.copy(
                isSaving = true,
                message = null
            )
        }

        viewModelScope.launch {
            val result = transactionRepository.addTransaction(
                businessId = businessId,
                type = current.type,
                input = TransactionInput(
                    amountPoisha = amount,
                    transactionDate = current.selectedDateMillis,
                    categoryId = state.selectedCategoryId,
                    paymentMethod = current.paymentMethod,
                    note = current.noteText
                )
            )

            when (result) {
                is RepoResult.Success -> {
                    form.update {
                        it.copy(
                            isSaving = false,
                            saved = true,
                            message = if (current.type == TransactionType.INCOME) {
                                "আয় সফলভাবে সংরক্ষণ হয়েছে।"
                            } else {
                                "খরচ সফলভাবে সংরক্ষণ হয়েছে।"
                            }
                        )
                    }
                }

                is RepoResult.Failure -> {
                    form.update {
                        it.copy(
                            isSaving = false,
                            message = "হিসাব সংরক্ষণ করা যায়নি। তথ্য যাচাই করে আবার চেষ্টা করুন।"
                        )
                    }
                }
            }
        }
    }

    fun resetForm() {
        form.value = TransactionEntryUiState(
            type = form.value.type,
            incomeCategories = uiState.value.incomeCategories,
            expenseCategories = uiState.value.expenseCategories
        )
    }

    fun clearMessage() {
        form.update {
            it.copy(message = null)
        }
    }
}
