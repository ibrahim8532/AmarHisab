
package com.amarhisab.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amarhisab.app.data.models.Product
import com.amarhisab.app.data.models.ProductUnit
import com.amarhisab.app.data.repositories.AppSettingsRepository
import com.amarhisab.app.data.repositories.ProductRepository
import com.amarhisab.app.data.repositories.RepoResult
import com.amarhisab.app.data.repositories.Validators
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProductUiState(
    val isLoading: Boolean = true,
    val businessId: Long? = null,
    val products: List<Product> = emptyList(),
    val isSaving: Boolean = false,
    val message: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class ProductViewModel(
    appSettingsRepository: AppSettingsRepository,
    private val productRepository: ProductRepository
) : ViewModel() {

    private val operationState =
        MutableStateFlow(false to null as String?)

    val uiState: StateFlow<ProductUiState> =
        appSettingsRepository.observeActiveBusiness()
            .flatMapLatest { business ->

                if (business == null) {
                    combine(
                        flowOf(emptyList<Product>()),
                        operationState
                    ) { products, operation ->

                        ProductUiState(
                            isLoading = false,
                            businessId = null,
                            products = products,
                            isSaving = operation.first,
                            message = operation.second
                        )
                    }
                } else {
                    combine(
                        productRepository.observeProducts(business.id),
                        operationState
                    ) { products, operation ->

                        ProductUiState(
                            isLoading = false,
                            businessId = business.id,
                            products = products,
                            isSaving = operation.first,
                            message = operation.second
                        )
                    }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = ProductUiState()
            )

    fun addProduct(
        name: String,
        priceText: String
    ) {
        val businessId = uiState.value.businessId

        if (businessId == null) {
            showMessage("আগে একটি ব্যবসা তৈরি করুন।")
            return
        }

        if (operationState.value.first) return

        viewModelScope.launch {
            operationState.value = true to null

            val cleanPrice = if (priceText.isBlank()) {
                null
            } else {
                Validators.amountText(priceText).getOrNull()
            }

            if (priceText.isNotBlank() && cleanPrice == null) {
                operationState.value =
                    false to "সঠিক টাকার পরিমাণ লিখুন।"
                return@launch
            }

            when (
                productRepository.addProduct(
                    businessId = businessId,
                    name = name,
                    defaultUnitPricePoisha = cleanPrice,
                    unit = ProductUnit.PIECE
                )
            ) {
                is RepoResult.Success -> {
                    operationState.value =
                        false to "পণ্য সফলভাবে যোগ হয়েছে।"
                }

                is RepoResult.Failure -> {
                    operationState.value =
                        false to "পণ্য যোগ করা যায়নি। নাম ও দাম যাচাই করুন।"
                }
            }
        }
    }

    fun updateProduct(
        productId: Long,
        name: String,
        priceText: String
    ) {
        val businessId = uiState.value.businessId

        if (businessId == null || productId <= 0L) {
            showMessage("পণ্যের তথ্য সঠিক নয়।")
            return
        }

        if (operationState.value.first) return

        viewModelScope.launch {
            operationState.value = true to null

            val cleanPrice = if (priceText.isBlank()) {
                null
            } else {
                Validators.amountText(priceText).getOrNull()
            }

            if (priceText.isNotBlank() && cleanPrice == null) {
                operationState.value =
                    false to "সঠিক টাকার পরিমাণ লিখুন।"
                return@launch
            }

            when (
                productRepository.updateProduct(
                    businessId = businessId,
                    productId = productId,
                    name = name,
                    defaultUnitPricePoisha = cleanPrice
                )
            ) {
                is RepoResult.Success -> {
                    operationState.value =
                        false to "পণ্যের তথ্য সংশোধন হয়েছে।"
                }

                is RepoResult.Failure -> {
                    operationState.value =
                        false to "পণ্যের তথ্য সংশোধন করা যায়নি।"
                }
            }
        }
    }

    fun deleteProduct(productId: Long) {
        val businessId = uiState.value.businessId

        if (businessId == null || productId <= 0L) {
            showMessage("পণ্যের তথ্য সঠিক নয়।")
            return
        }

        if (operationState.value.first) return

        viewModelScope.launch {
            operationState.value = true to null

            when (
                productRepository.deleteProduct(
                    businessId = businessId,
                    productId = productId
                )
            ) {
                is RepoResult.Success -> {
                    operationState.value =
                        false to "পণ্য তালিকা থেকে সরানো হয়েছে।"
                }

                is RepoResult.Failure -> {
                    operationState.value =
                        false to "পণ্য মুছে ফেলা যায়নি।"
                }
            }
        }
    }

    fun clearMessage() {
        operationState.value = false to null
    }

    private fun showMessage(message: String) {
        operationState.value = false to message
    }
}
