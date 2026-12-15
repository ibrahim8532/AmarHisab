
package com.amarhisab.app

import com.amarhisab.app.screens.ModernDashboardScreen

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
package com.amarhisab.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.amarhisab.app.data.database.SaleHistoryRow
import com.amarhisab.app.data.models.PaymentMethod
import androidx.lifecycle.viewModelScope
import com.amarhisab.app.data.database.DueTotals
import com.amarhisab.app.data.database.TransactionTotals
import com.amarhisab.app.data.models.Business
import com.amarhisab.app.data.models.DueDirection
import com.amarhisab.app.data.repositories.AppSettingsRepository
import com.amarhisab.app.data.repositories.BusinessRepository
import com.amarhisab.app.data.repositories.CategoryRepository
import com.amarhisab.app.data.repositories.DefaultProduct
import com.amarhisab.app.screens.CashbookScreen
import com.amarhisab.app.screens.CustomerDueScreen
import com.amarhisab.app.screens.ProductScreen
import com.amarhisab.app.screens.ReportScreen
import com.amarhisab.app.screens.SupplierDueScreen
import com.amarhisab.app.viewmodels.CashbookViewModel
import com.amarhisab.app.viewmodels.CustomerDueViewModel
import com.amarhisab.app.viewmodels.DashboardViewModel
import com.amarhisab.app.viewmodels.DefaultNames
import com.amarhisab.app.viewmodels.ProductViewModel
import com.amarhisab.app.viewmodels.ReportViewModel
import com.amarhisab.app.viewmodels.SaleFormViewModel
import com.amarhisab.app.viewmodels.SaleHistoryViewModel
import com.amarhisab.app.viewmodels.SupplierDueViewModel
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val AmarHisabColorScheme = lightColorScheme(
    primary = Color(0xFF1B8A4B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9F2E3),
    onPrimaryContainer = Color(0xFF063D20),

    secondary = Color(0xFF0F5C32),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2F3E8),
    onSecondaryContainer = Color(0xFF123D25),

    background = Color(0xFFF7FBF8),
    onBackground = Color(0xFF17231B),

    surface = Color.White,
    onSurface = Color(0xFF17231B),

    surfaceVariant = Color(0xFFEAF3EC),
    onSurfaceVariant = Color(0xFF425348),

    outline = Color(0xFF718477),
    error = Color(0xFFBA1A1A),
    onError = Color.White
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

class MainActivity : AppCompatActivity() {

    private lateinit var dashboardViewModel: DashboardViewModel
    private lateinit var saleFormViewModel: SaleFormViewModel
    private lateinit var saleHistoryViewModel: SaleHistoryViewModel
    private lateinit var customerDueViewModel: CustomerDueViewModel
    private lateinit var supplierDueViewModel: SupplierDueViewModel
    private lateinit var reportViewModel: ReportViewModel
    private lateinit var cashbookViewModel: CashbookViewModel
    private lateinit var productViewModel: ProductViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val container = (application as AmarHisabApp).container

        val factory = object : ViewModelProvider.Factory {

            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return when {

                    modelClass.isAssignableFrom(DashboardViewModel::class.java) ->
                        DashboardViewModel(
                            container.appSettingsRepository,
                            container.businessRepository,
                            container.categoryRepository,
                            container.productRepository,
                            container.transactionRepository,
                            container.dueRepository
                        ) as T

                    modelClass.isAssignableFrom(SaleFormViewModel::class.java) ->
                        SaleFormViewModel(
                            container.appSettingsRepository,
                            container.productRepository,
                            container.categoryRepository,
                            container.customerRepository,
                            container.saleRepository
                        ) as T

                    modelClass.isAssignableFrom(SaleHistoryViewModel::class.java) ->
                        SaleHistoryViewModel(
                            container.appSettingsRepository,
                            container.saleRepository
                        ) as T

                    modelClass.isAssignableFrom(CustomerDueViewModel::class.java) ->
                        CustomerDueViewModel(
                            container.appSettingsRepository,
                            container.customerRepository,
                            container.dueRepository,
                            container.paymentRepository
                        ) as T

                    modelClass.isAssignableFrom(SupplierDueViewModel::class.java) ->
                        SupplierDueViewModel(
                            container.appSettingsRepository,
                            container.dueRepository,
                            container.paymentRepository
                        ) as T

                    modelClass.isAssignableFrom(ReportViewModel::class.java) ->
                        ReportViewModel(
                            container.appSettingsRepository,
                            container.transactionRepository
                        ) as T

                    modelClass.isAssignableFrom(CashbookViewModel::class.java) ->
                        CashbookViewModel(
                            container.appSettingsRepository,
                            container.cashbookRepository,
                            container.cashbookAdjustmentRepository
                        ) as T

                    modelClass.isAssignableFrom(ProductViewModel::class.java) ->
                        ProductViewModel(
                            container.appSettingsRepository,
                            container.productRepository
                        ) as T

                    else -> throw IllegalArgumentException("Unknown ViewModel")
                }
            }
        }

        dashboardViewModel =
            ViewModelProvider(this, factory)[DashboardViewModel::class.java]

        saleFormViewModel =
            ViewModelProvider(this, factory)[SaleFormViewModel::class.java]

        saleHistoryViewModel =
            ViewModelProvider(this, factory)[SaleHistoryViewModel::class.java]

        customerDueViewModel =
            ViewModelProvider(this, factory)[CustomerDueViewModel::class.java]

        supplierDueViewModel =
            ViewModelProvider(this, factory)[SupplierDueViewModel::class.java]

        reportViewModel =
            ViewModelProvider(this, factory)[ReportViewModel::class.java]

        cashbookViewModel =
            ViewModelProvider(this, factory)[CashbookViewModel::class.java]

        productViewModel =
            ViewModelProvider(this, factory)[ProductViewModel::class.java]

        setContent {
            MaterialTheme(
                colorScheme = AmarHisabColorScheme
            ) {
                AmarHisabRoot(
                    dashboardViewModel = dashboardViewModel,
                    saleFormViewModel = saleFormViewModel,
                    saleHistoryViewModel = saleHistoryViewModel,
                    customerDueViewModel = customerDueViewModel,
                    supplierDueViewModel = supplierDueViewModel,
                    reportViewModel = reportViewModel,
                    cashbookViewModel = cashbookViewModel,
                    productViewModel = productViewModel
                )
            }
        }
    }
}

@Composable
private fun AmarHisabRoot(
    dashboardViewModel: DashboardViewModel,
    saleFormViewModel: SaleFormViewModel,
    saleHistoryViewModel: SaleHistoryViewModel,
    customerDueViewModel: CustomerDueViewModel,
    supplierDueViewModel: SupplierDueViewModel,
    reportViewModel: ReportViewModel,
    cashbookViewModel: CashbookViewModel,
    productViewModel: ProductViewModel
data class DashboardUiState(
    val isLoading: Boolean = true,
    val businessId: Long? = null,
    val businessName: String? = null,
    val totalIncomePoisha: Long = 0L,
    val totalExpensePoisha: Long = 0L,
    val balancePoisha: Long = 0L,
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
    var page by rememberSaveable {
        mutableStateOf("dashboard")
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        when (page) {

            "sale" -> SaleEntryScreen(
                viewModel = saleFormViewModel,
                onBack = { page = "dashboard" }
            )

            "history" -> SaleHistoryScreen(
                viewModel = saleHistoryViewModel,
                onBack = { page = "dashboard" }
            )

            "customerDues" -> CustomerDueScreen(
                viewModel = customerDueViewModel,
                onBack = { page = "dashboard" }
            )

            "supplierDues" -> SupplierDueScreen(
                viewModel = supplierDueViewModel,
                onBack = { page = "dashboard" }
            )

            "reports" -> ReportScreen(
                viewModel = reportViewModel,
                onBack = { page = "dashboard" }
            )

            "cashbook" -> CashbookScreen(
                viewModel = cashbookViewModel,
                onBack = { page = "dashboard" }
            )

            "products" -> ProductScreen(
                viewModel = productViewModel,
                onBack = { page = "dashboard" }
            )

            else -> ModernDashboardScreen(
    viewModel = dashboardViewModel,
    onAddSale = { page = "sale" },
    onShowHistory = { page = "history" },
    onShowCustomerDues = { page = "customerDues" },
    onShowSupplierDues = { page = "supplierDues" },
    onShowReports = { page = "reports" },
    onShowCashbook = { page = "cashbook" },
    onShowProducts = { page = "products" }
)
        }
    }
    val hasBusiness: Boolean
        get() = businessId != null
}

@Composable
private fun DashboardScreen(
    viewModel: DashboardViewModel,
    onAddSale: () -> Unit,
    onShowHistory: () -> Unit,
    onShowCustomerDues: () -> Unit,
    onShowSupplierDues: () -> Unit,
    onShowReports: () -> Unit,
    onShowCashbook: () -> Unit,
    onShowProducts: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    var businessName by rememberSaveable {
        mutableStateOf("মোলা সিঙ্গারা")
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
        val todayTotals: TransactionTotals,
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text(
            "আমার হিসাব",
            style = MaterialTheme.typography.headlineLarge
        )

        Text("আপনার ব্যবসার হিসাব এক জায়গায়")

        Spacer(Modifier.height(22.dp))

        if (state.isLoading) {
            Text("হিসাব লোড হচ্ছে...")
        } else if (!state.hasBusiness) {

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text(
                        "আপনার ব্যবসা তৈরি করুন",
                        style = MaterialTheme.typography.titleLarge
                    )

                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = businessName,
                        onValueChange = {
                            businessName = it
                            viewModel.clearSetupError()
                        },
                        label = { Text("ব্যবসার নাম") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    if (state.setupErrorRes != null) {
                        Text(
                            "ব্যবসার নাম সঠিক নয়। আবার চেষ্টা করুন।",
                            color = MaterialTheme.colorScheme.error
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
                    }

                    Spacer(Modifier.height(12.dp))

                    Button(
                        onClick = {
                            viewModel.createBusiness(
                                businessName,
                                DefaultNames(
                                    incomeCategories = listOf("বিক্রি"),
                                    expenseCategories = listOf(
                                        "কাঁচামাল",
                                        "যাতায়াত",
                                        "অন্যান্য"
                                    ),
                                    products = listOf(
                                        DefaultProduct("পুরি"),
                                        DefaultProduct("মোলা সিঙ্গারা"),
                                        DefaultProduct("পেঁয়াজ")
                                    )
                                )
                            )
                        },
                        enabled = !state.isCreatingBusiness &&
                            businessName.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (state.isCreatingBusiness)
                                "তৈরি হচ্ছে..."
                            else
                                "ব্যবসা তৈরি করুন"
                    ) { totals, todayTotals, receivables, payables ->
                        DashboardData(
                            business = business,
                            totals = totals,
                            todayTotals = todayTotals,
                            receivables = receivables,
                            payables = payables
)
}
}
}
        } else {
            Text(
                state.businessName.orEmpty(),
                style = MaterialTheme.typography.titleLarge
            )

            Spacer(Modifier.height(16.dp))

            Text(
                "হিসাবের সারাংশ",
                style = MaterialTheme.typography.headlineSmall
            )

            Spacer(Modifier.height(10.dp))

            SummaryCard("মোট আয়", formatTaka(state.totalIncomePoisha))
            SummaryCard("মোট খরচ", formatTaka(state.totalExpensePoisha))
            SummaryCard("বর্তমান ব্যালেন্স", formatTaka(state.balancePoisha))

            SummaryCard(
                "মোট বাকি ও ধার",
                formatTaka(
                    state.receivablesPoisha + state.payablesPoisha
                )
            )

            Spacer(Modifier.height(22.dp))

            Text(
                "দ্রুত হিসাব",
                style = MaterialTheme.typography.headlineSmall
            )

            Spacer(Modifier.height(10.dp))

            Button(
                onClick = onAddSale,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("বিক্রি যোগ করুন")
            }

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = onShowProducts,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("পণ্য ব্যবস্থাপনা")
            }

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = onShowCashbook,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("নগদ ক্যাশবুক")
            }

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = onShowHistory,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("আজকের বিক্রির তালিকা দেখুন")
            }

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = onShowCustomerDues,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("কাস্টমারের বাকি হিসাব")
            }

            Spacer(Modifier.height(10.dp))
    val uiState: StateFlow<DashboardUiState> =
        combine(dataFlow, creation) { data, create ->
            DashboardUiState(
                isLoading = false,
                businessId = data?.business?.id,
                businessName = data?.business?.name,

            OutlinedButton(
                onClick = onShowSupplierDues,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("সাপ্লাইয়ারের দেনা ও পরিশোধ")
            }
                totalIncomePoisha =
                    data?.totals?.totalIncomePoisha ?: 0L,

            Spacer(Modifier.height(10.dp))
                totalExpensePoisha =
                    data?.totals?.totalExpensePoisha ?: 0L,

            OutlinedButton(
                onClick = onShowReports,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("দৈনিক ও মাসিক রিপোর্ট")
            }
        }
                balancePoisha =
                    data?.totals?.netPoisha ?: 0L,

        Spacer(Modifier.height(24.dp))
                receivablesPoisha =
                    data?.receivables?.outstandingPoisha ?: 0L,

        Text(
            "Amar Hisab • বাংলাদেশি টাকা (৳)",
            modifier = Modifier.align(Alignment.CenterHorizontally),
            style = MaterialTheme.typography.bodySmall
        )
    }
}
                payablesPoisha =
                    data?.payables?.outstandingPoisha ?: 0L,

@Composable
private fun SummaryCard(
    title: String,
    amount: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(amount, style = MaterialTheme.typography.titleLarge)
        }
    }
}
                todayIncomePoisha =
                    data?.todayTotals?.totalIncomePoisha ?: 0L,

@Composable
private fun SaleEntryScreen(
    viewModel: SaleFormViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    var productMenu by remember { mutableStateOf(false) }
    var paymentMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        OutlinedButton(onClick = onBack) {
            Text("← ফিরে যান")
        }
                todayExpensePoisha =
                    data?.todayTotals?.totalExpensePoisha ?: 0L,

        Spacer(Modifier.height(12.dp))
                todayProfitPoisha =
                    data?.todayTotals?.netPoisha ?: 0L,

        Text(
            "বিক্রি যোগ করুন",
            style = MaterialTheme.typography.headlineMedium
                isCreatingBusiness = create.isCreating,
                setupErrorRes = create.setupErrorRes,
                messageRes = create.messageRes
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DashboardUiState()
)

        if (state.isLoading) {
            Text("পণ্য লোড হচ্ছে...")
        } else if (state.businessId == null) {
            Text("আগে ব্যবসা তৈরি করুন।")
        } else {
            Spacer(Modifier.height(14.dp))

            Text("পণ্য নির্বাচন করুন")

            OutlinedButton(
                onClick = { productMenu = true },
                modifier = Modifier.fillMaxWidth(),
                enabled = state.products.isNotEmpty()
            ) {
                Text(state.selectedProduct?.name ?: "পণ্য নির্বাচন করুন")
            }
    fun createBusiness(name: String, defaults: DefaultNames) {
        if (creation.value.isCreating) return
        creation.value = CreationState(isCreating = true)

            DropdownMenu(
                expanded = productMenu,
                onDismissRequest = { productMenu = false }
            ) {
                state.products.forEach { product ->
                    DropdownMenuItem(
                        text = { Text(product.name) },
                        onClick = {
                            viewModel.onProductSelected(product.id)
                            productMenu = false
                        }
        viewModelScope.launch {
            when (val result = businessRepository.addBusiness(name = name)) {
                is RepoResult.Failure -> {
                    creation.value = CreationState(
                        setupErrorRes = result.error.toMessageRes()
)
}
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = state.quantityText,
                onValueChange = viewModel::onQuantityChanged,
                label = { Text("পরিমাণ (পিস)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal
                )
            )

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = state.unitPriceText,
                onValueChange = viewModel::onUnitPriceChanged,
                label = { Text("প্রতি পিসের দাম (৳)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal
                )
            )

            Spacer(Modifier.height(14.dp))

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("মোট বিক্রির টাকা")
                    Text(
                        formatTaka(state.totalPoisha),
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
            }
                is RepoResult.Success -> {
                    val businessId = result.value

            Spacer(Modifier.height(12.dp))
                    val categories =
                        categoryRepository.seedDefaultCategories(
                            businessId,
                            defaults.incomeCategories,
                            defaults.expenseCategories
                        )

            Text("পেমেন্ট পদ্ধতি")
                    val products =
                        productRepository.seedDefaultProductsWithUnit(
                            businessId,
                            defaults.products
                        )

            OutlinedButton(
                onClick = { paymentMenu = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(paymentLabel(state.paymentMethod))
            }
                    val seedError: RepoError? =
                        (categories as? RepoResult.Failure)?.error
                            ?: (products as? RepoResult.Failure)?.error

            DropdownMenu(
                expanded = paymentMenu,
                onDismissRequest = { paymentMenu = false }
            ) {
                PaymentMethod.values().forEach { method ->
                    DropdownMenuItem(
                        text = { Text(paymentLabel(method)) },
                        onClick = {
                            viewModel.onPaymentMethodSelected(method)
                            paymentMenu = false
                        }
                    creation.value = CreationState(
                        messageRes = seedError?.toMessageRes()
)
}
}

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = state.note,
                onValueChange = viewModel::onNoteChanged,
                label = { Text("নোট (ঐচ্ছিক)") },
                modifier = Modifier.fillMaxWidth()
            )

            if (state.errorRes != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "তথ্য সঠিক নয়। পরিমাণ ও দাম যাচাই করুন।",
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (state.saved) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "বিক্রির হিসাব সংরক্ষণ হয়েছে।",
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = viewModel::save,
                enabled = state.canSave,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (state.isSaving)
                        "সংরক্ষণ হচ্ছে..."
                    else
                        "বিক্রি সংরক্ষণ করুন"
                )
            }
}
}
}

@Composable
private fun SaleHistoryScreen(
    viewModel: SaleHistoryViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        OutlinedButton(onClick = onBack) {
            Text("← ফিরে যান")
        }

        Spacer(Modifier.height(16.dp))

        Text(
            "আজকের বিক্রির তালিকা",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(Modifier.height(12.dp))

        when {
            state.isLoading -> {
                CircularProgressIndicator()
                Text("বিক্রির হিসাব লোড হচ্ছে...")
            }

            state.businessId == null -> {
                Text("আগে একটি ব্যবসা তৈরি করুন।")
            }

            !state.hasSales -> {
                Text("আজ এখনো কোনো বিক্রির হিসাব নেই।")
            }

            else -> {
                Text("মোট বিক্রির এন্ট্রি: ${state.sales.size}")

                Spacer(Modifier.height(10.dp))

                state.sales.forEach { sale ->
                    SaleHistoryCard(sale)
                }
            }
        }
    fun clearSetupError() {
        creation.update { it.copy(setupErrorRes = null) }
}
}

@Composable
private fun SaleHistoryCard(
    sale: SaleHistoryRow
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                sale.productName,
                style = MaterialTheme.typography.titleLarge
            )

            Spacer(Modifier.height(6.dp))

            Text("পরিমাণ: ${formatQuantity(sale.quantityMilli)} পিস")
            Text("প্রতি পিস: ${formatTaka(sale.unitPricePoisha)}")
            Text("বিক্রির মোট: ${formatTaka(sale.amountPoisha)}")
            Text("পেমেন্ট: ${sale.paymentMethod}")

            if (sale.note.isNotBlank()) {
                Text("নোট: ${sale.note}")
            }

            Text(
                "সময়: ${formatDate(sale.transactionDate)}",
                style = MaterialTheme.typography.bodySmall
            )
        }
    fun messageShown() {
        creation.update { it.copy(messageRes = null) }
}
}

private fun paymentLabel(method: PaymentMethod): String =
    when (method) {
        PaymentMethod.CASH -> "নগদ"
        PaymentMethod.BKASH -> "বিকাশ"
        PaymentMethod.NAGAD -> "নগদ"
        PaymentMethod.ROCKET -> "রকেট"
        PaymentMethod.BANK -> "ব্যাংক"
        PaymentMethod.CARD -> "কার্ড"
        PaymentMethod.OTHER -> "অন্যান্য"
    }

private fun formatTaka(poisha: Long): String {
    val taka = BigDecimal.valueOf(poisha).movePointLeft(2)

    return "৳ " + taka
        .setScale(2, RoundingMode.HALF_UP)
        .toPlainString()
}

private fun formatQuantity(quantityMilli: Long): String {
    return BigDecimal.valueOf(quantityMilli)
        .movePointLeft(3)
        .stripTrailingZeros()
        .toPlainString()
}

private fun formatDate(millis: Long): String {
    return SimpleDateFormat(
        "dd-MM-yyyy, hh:mm a",
        Locale("bn", "BD")
    ).format(Date(millis))
}