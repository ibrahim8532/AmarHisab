package com.amarhisab.app

import android.os.Bundle
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.amarhisab.app.data.database.SaleHistoryRow
import com.amarhisab.app.data.models.PaymentMethod
import com.amarhisab.app.data.repositories.DefaultProduct
import com.amarhisab.app.screens.CashbookScreen
import com.amarhisab.app.screens.CustomerDueScreen
import com.amarhisab.app.screens.ProductScreen
import com.amarhisab.app.screens.ReportScreen
import com.amarhisab.app.screens.SupplierDueScreen
import com.amarhisab.app.screens.ModernDashboardScreen
import com.amarhisab.app.utils.Quantity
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
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.launch

import com.amarhisab.app.data.models.TransactionType
import com.amarhisab.app.screens.TransactionEntryScreen
import com.amarhisab.app.viewmodels.TransactionEntryViewModel
import android.net.Uri
import androidx.compose.ui.res.stringResource
import com.amarhisab.app.data.backup.BackupExporter
import com.amarhisab.app.data.models.AppSettings
import com.amarhisab.app.screens.BackupScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import com.amarhisab.app.ui.theme.AmarHisabTheme

class MainActivity : AppCompatActivity() {

    private lateinit var viewModelFactory: ViewModelProvider.Factory

    private lateinit var dashboardViewModel: DashboardViewModel
    private lateinit var saleHistoryViewModel: SaleHistoryViewModel
    private lateinit var customerDueViewModel: CustomerDueViewModel
    private lateinit var supplierDueViewModel: SupplierDueViewModel
    private lateinit var reportViewModel: ReportViewModel
    private lateinit var cashbookViewModel: CashbookViewModel
    private lateinit var productViewModel: ProductViewModel
private lateinit var transactionEntryViewModel: TransactionEntryViewModel
    /**
     * Every time the sale page is opened it gets its own SaleFormViewModel (own key),
     * so each new sale has a fresh form and a fresh requestId.
     */
    private fun createSaleFormViewModel(session: Int): SaleFormViewModel =
        ViewModelProvider(this, viewModelFactory)
            .get("sale_form_$session", SaleFormViewModel::class.java)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val container = (application as AmarHisabApp).container

        val backupExporter = BackupExporter(applicationContext, container.database)
        val settingsFlow = container.appSettingsRepository.observeSettings()
        val onExportBackup: suspend (Uri) -> Boolean = { uri ->
            try {
                val stream = contentResolver.openOutputStream(uri)
                if (stream == null) {
                    false
                } else {
                    stream.use { backupExporter.exportTo(it) }
                    container.appSettingsRepository.recordBackupCompleted()
                    true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
        }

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
                            container.dueRepository,
                            container.cashbookRepository
                        ) as T

                    modelClass.isAssignableFrom(TransactionEntryViewModel::class.java) ->
    TransactionEntryViewModel(
        container.appSettingsRepository,
        container.categoryRepository,
        container.transactionRepository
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

        viewModelFactory = factory

        dashboardViewModel =
            ViewModelProvider(this, factory)[DashboardViewModel::class.java]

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
        
transactionEntryViewModel =
    ViewModelProvider(this, factory)[TransactionEntryViewModel::class.java]
        

setContent {
    AmarHisabTheme {
        var showSplash by rememberSaveable {
            mutableStateOf(true)
        }

        var startupPage by rememberSaveable {
            mutableStateOf<String?>(null)
        }

        LaunchedEffect(Unit) {
            val businesses = container.businessRepository
                .getBusinesses()
                .getOrNull()
                .orEmpty()

            startupPage = if (businesses.isEmpty()) {
                "setup"
            } else {
                "dashboard"
            }

            delay(1800)
            showSplash = false
        }

        when {
            showSplash -> {
                AmarHisabSplashScreen()
            }

            startupPage == null -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            startupPage == "setup" -> {
                BusinessSetupScreen(
                    onCreateBusiness = { name, businessType ->
    val result = container.businessRepository
        .addBusiness(name, businessType = businessType)

                        val success = result.isSuccess
                        if (success) {
                            startupPage = "dashboard"
                        }
                        success
                    }
                )
            }

            else -> {
                AmarHisabRoot(
                    dashboardViewModel = dashboardViewModel,
                    createSaleFormViewModel = { session ->
                        createSaleFormViewModel(session)
                    },
                    saleHistoryViewModel = saleHistoryViewModel,
                    customerDueViewModel = customerDueViewModel,
                    supplierDueViewModel = supplierDueViewModel,
                    reportViewModel = reportViewModel,
                    cashbookViewModel = cashbookViewModel,
                    productViewModel = productViewModel,
                    transactionEntryViewModel = transactionEntryViewModel,
                    settingsFlow = settingsFlow,
                    onExportBackup = onExportBackup,
                    onAddCustomer = { businessId, name, phone ->
                        container.customerRepository
                            .addCustomer(businessId, name, phone)
                            .getOrNull()
                    }
                )
            }
        }
    }
}
    }

        

@Composable
private fun AmarHisabRoot(
    dashboardViewModel: DashboardViewModel,
    createSaleFormViewModel: (Int) -> SaleFormViewModel,
    saleHistoryViewModel: SaleHistoryViewModel,
    customerDueViewModel: CustomerDueViewModel,
    supplierDueViewModel: SupplierDueViewModel,
    reportViewModel: ReportViewModel,
    cashbookViewModel: CashbookViewModel,
    productViewModel: ProductViewModel,
    transactionEntryViewModel: TransactionEntryViewModel,
    settingsFlow: Flow<AppSettings>,
    onExportBackup: suspend (Uri) -> Boolean,
    onAddCustomer: suspend (Long, String, String) -> Long?
) {
    var page by rememberSaveable {
        mutableStateOf("dashboard")
    }

    // Changes every time a new sale starts, so the sale form begins empty.
    var saleSession by rememberSaveable {
        mutableStateOf(0)
    }

    
Surface(modifier = Modifier.fillMaxSize()) {
    when (page) {
        "sale" -> key(saleSession) {
            val saleViewModel = remember {
                createSaleFormViewModel(saleSession)
            }
            SaleEntryScreen(
                viewModel = saleViewModel,
                onBack = { page = "dashboard" },
                onNewSale = { saleSession += 1 },
                onAddCustomer = onAddCustomer
            )
        }

        "income" -> TransactionEntryScreen(
            viewModel = transactionEntryViewModel,
            initialType = TransactionType.INCOME,
            onBack = { page = "dashboard" }
        )

        "expense" -> TransactionEntryScreen(
            viewModel = transactionEntryViewModel,
            initialType = TransactionType.EXPENSE,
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

        "backup" -> BackupScreen(
            settingsFlow = settingsFlow,
            onExportBackup = onExportBackup,
            onBack = { page = "menu" }
        )

        "menu" -> MenuHubScreen(
            onBack = { page = "dashboard" },
            onHistory = { page = "history" },
            onCustomerDues = { page = "customerDues" },
            onSupplierDues = { page = "supplierDues" },
            onReports = { page = "reports" },
            onCashbook = { page = "cashbook" },
            onProducts = { page = "products" },
            onBackup = { page = "backup" }
        )

        else -> ModernDashboardScreen(
    viewModel = dashboardViewModel,
    onAddSale = {
        saleSession += 1
        page = "sale"
    },
    onAddIncome = { page = "income" },
    onAddExpense = { page = "expense" },
    onShowHistory = { page = "history" },
    onShowCustomerDues = { page = "customerDues" },
    onShowSupplierDues = { page = "supplierDues" },
    onShowReports = { page = "reports" },
    onShowCashbook = { page = "cashbook" },
    onShowProducts = { page = "products" },
    onShowMenu = { page = "menu" }
) }
        
    }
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
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text("আমার হিসাব", style = MaterialTheme.typography.headlineLarge)
        Text("আপনার ব্যবসার হিসাব এক জায়গায়")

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
                            "ব্যবসার নাম সঠিক নয়। আবার চেষ্টা করুন।",
                            color = MaterialTheme.colorScheme.error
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
                                        "যাতায়াত",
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
            Text("হিসাবের সারাংশ", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(10.dp))

            SummaryCard("মোট আয়", formatTaka(state.totalIncomePoisha))
            SummaryCard("মোট খরচ", formatTaka(state.totalExpensePoisha))
            SummaryCard("বর্তমান ব্যালেন্স", formatTaka(state.balancePoisha))

            SummaryCard(
                "মোট বাকি ও ধার",
                formatTaka(state.receivablesPoisha + state.payablesPoisha)
            )

            Spacer(Modifier.height(22.dp))
            Text("দ্রুত হিসাব", style = MaterialTheme.typography.headlineSmall)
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

            OutlinedButton(
                onClick = onShowSupplierDues,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("সাপ্লাইয়ারের দেনা ও পরিশোধ")
            }

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = onShowReports,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("দৈনিক ও মাসিক রিপোর্ট")
            }
        }

        Spacer(Modifier.height(24.dp))

        Text(
            "Amar Hisab • বাংলাদেশি টাকা (৳)",
            modifier = Modifier.align(Alignment.CenterHorizontally),
            style = MaterialTheme.typography.bodySmall
        )
    }
}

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

// =====================================================================
// New sale page
// =====================================================================

@Composable
private fun SaleEntryScreen(
    viewModel: SaleFormViewModel,
    onBack: () -> Unit,
    onNewSale: () -> Unit,
    onAddCustomer: suspend (Long, String, String) -> Long?
) {
    val state by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()

    var productMenu by remember { mutableStateOf(false) }
    var customerMenu by remember { mutableStateOf(false) }
    var paymentMenu by remember { mutableStateOf(false) }
    var productRowRemoved by remember { mutableStateOf(false) }

    var showAddCustomer by remember { mutableStateOf(false) }
    var newCustomerName by remember { mutableStateOf("") }
    var newCustomerPhone by remember { mutableStateOf("") }
    var newCustomerError by remember { mutableStateOf<String?>(null) }
    var addingCustomer by remember { mutableStateOf(false) }

    val selectedProduct = state.products.firstOrNull { it.id == state.selectedProductId }
    val showProductRow = selectedProduct != null && !productRowRemoved
    val selectedCustomer = state.customers.firstOrNull { it.id == state.selectedCustomerId }
    val quantity = Quantity.parse(state.quantityText)?.div(1000L) ?: 0L
    val credit = state.creditPoisha
    val creditNeedsCustomer = (credit ?: 0L) > 0L && state.selectedCustomerId == null
    val canShowForm = !state.isLoading && state.businessId != null && !state.saved

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SaleTopBar(onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when {
                state.isLoading -> {
                    Text("পণ্য লোড হচ্ছে...")
                }

                state.businessId == null -> {
                    Text("আগে ব্যবসা তৈরি করুন।")
                }

                state.saved -> {
                    SaleSavedCard(
                        totalPoisha = state.totalPoisha,
                        creditPoisha = state.creditPoisha,
                        onNewSale = onNewSale,
                        onBack = onBack
                    )
                }

                else -> {
                    // ---------- 1. Product ----------
                    SectionCard {
                        FieldLabel("পণ্য")

                        if (showProductRow && selectedProduct != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    selectedProduct.name,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                TextButton(
                                    onClick = {
                                        viewModel.onQuantityChanged("")
                                        viewModel.onUnitPriceChanged("")
                                        productRowRemoved = true
                                    }
                                ) {
                                    Text("✕ মুছুন", color = MaterialTheme.colorScheme.error)
                                }
                            }

                            Text(
                                "পরিমাণ (পিস)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                RoundStepButton(
                                    symbol = "−",
                                    description = "পরিমাণ কমান",
                                    enabled = quantity > 1L,
                                    onClick = {
                                        viewModel.onQuantityChanged((quantity - 1L).toString())
                                    }
                                )

                                OutlinedTextField(
                                    value = state.quantityText,
                                    onValueChange = viewModel::onQuantityChanged,
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        textAlign = TextAlign.Center,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number
                                    ),
                                    isError = state.quantityErrorRes != null,
                                    shape = RoundedCornerShape(14.dp)
                                )

                                RoundStepButton(
                                    symbol = "+",
                                    description = "পরিমাণ বাড়ান",
                                    enabled = quantity < 9_999_999L,
                                    onClick = {
                                        viewModel.onQuantityChanged((quantity + 1L).toString())
                                    }
                                )
                            }

                            if (state.quantityErrorRes != null) {
                                ErrorText("সঠিক পরিমাণ লিখুন (পূর্ণসংখ্যা, যেমন ৫)")
                            }

                            OutlinedTextField(
                                value = state.unitPriceText,
                                onValueChange = viewModel::onUnitPriceChanged,
                                label = { Text("প্রতি পিসের দাম (৳)") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal
                                ),
                                isError = state.priceErrorRes != null,
                                shape = RoundedCornerShape(14.dp)
                            )

                            if (state.priceErrorRes != null) {
                                ErrorText("সঠিক দাম লিখুন (যেমন ১০ বা ১২.৫০)")
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "এই পণ্যের মোট",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    state.totalPoisha?.let { formatTaka(it) } ?: "—",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { productMenu = true },
                                    enabled = state.products.isNotEmpty(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(
                                        if (state.products.isEmpty())
                                            "কোনো পণ্য নেই। আগে পণ্যের তালিকায় যোগ করুন"
                                        else
                                            "＋ পণ্য নির্বাচন করুন",
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                DropdownMenu(
                                    expanded = productMenu,
                                    onDismissRequest = { productMenu = false }
                                ) {
                                    state.products.forEach { product ->
                                        DropdownMenuItem(
                                            text = { Text(product.name) },
                                            onClick = {
                                                viewModel.onProductSelected(product.id)
                                                if (state.quantityText.isBlank()) {
                                                    viewModel.onQuantityChanged("1")
                                                }
                                                productRowRemoved = false
                                                productMenu = false
                                            }
                                        )
                                    }
                                }
                            }

                            if (state.productErrorRes != null || state.quantityErrorRes != null) {
                                ErrorText("একটি পণ্য বেছে নিন")
                            }
                        }
                    }

                    // ---------- 2. Total ----------
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "মোট বিক্রির টাকা",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                state.totalPoisha?.let { formatTaka(it) } ?: "—",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    // ---------- 3. Received and due ----------
                    SectionCard {
                        FieldLabel("আদায়কৃত টাকা ও বাকি")

                        OutlinedTextField(
                            value = state.receivedNowText,
                            onValueChange = viewModel::onReceivedNowChanged,
                            label = { Text("এখন যত টাকা পেয়েছেন (৳)") },
                            supportingText = {
                                Text("খালি রাখলে পুরো টাকা পাওয়া ধরা হবে")
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal
                            ),
                            isError = state.receivedErrorRes != null,
                            shape = RoundedCornerShape(14.dp)
                        )

                        if (state.receivedErrorRes != null) {
                            ErrorText("সঠিক টাকা লিখুন। মোট টাকার বেশি হবে না।")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.onReceivedNowChanged("") },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("পুরো পেয়েছি", maxLines = 2, textAlign = TextAlign.Center)
                            }
                            OutlinedButton(
                                onClick = { viewModel.onReceivedNowChanged("0") },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("পুরোটা বাকি", maxLines = 2, textAlign = TextAlign.Center)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("বাকি টাকা", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                credit?.let { formatTaka(it) } ?: "—",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if ((credit ?: 0L) > 0L) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                    }

                    // ---------- 4. Customer ----------
                    SectionCard {
                        FieldLabel("কাস্টমার")

                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { customerMenu = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    selectedCustomer?.name ?: "কাস্টমার নির্বাচন করুন (ঐচ্ছিক)",
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            DropdownMenu(
                                expanded = customerMenu,
                                onDismissRequest = { customerMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("কোনো কাস্টমার নয়") },
                                    onClick = {
                                        viewModel.onCustomerSelected(null)
                                        customerMenu = false
                                    }
                                )

                                state.customers.forEach { customer ->
                                    DropdownMenuItem(
                                        text = { Text(customer.name) },
                                        onClick = {
                                            viewModel.onCustomerSelected(customer.id)
                                            customerMenu = false
                                        }
                                    )
                                }

                                HorizontalDivider()

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "＋ নতুন কাস্টমার যোগ করুন",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    onClick = {
                                        customerMenu = false
                                        newCustomerError = null
                                        showAddCustomer = true
                                    }
                                )
                            }
                        }

                        if (creditNeedsCustomer || state.customerErrorRes != null) {
                            ErrorText("বাকি থাকলে একজন কাস্টমার বেছে নিতে হবে")
                        }
                    }

                    // ---------- 5. Payment method ----------
                    SectionCard {
                        FieldLabel("পেমেন্ট পদ্ধতি")

                        Text(
                            "এখন যে টাকা পেয়েছেন, তা কোন পদ্ধতিতে",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { paymentMenu = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(paymentLabel(state.paymentMethod))
                            }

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
                                    )
                                }
                            }
                        }
                    }

                    // ---------- 6. Note ----------
                    SectionCard {
                        FieldLabel("নোট")

                        OutlinedTextField(
                            value = state.noteText,
                            onValueChange = viewModel::onNoteChanged,
                            label = { Text("নোট (ঐচ্ছিক)") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            maxLines = 4,
                            isError = state.noteErrorRes != null,
                            shape = RoundedCornerShape(14.dp)
                        )

                        if (state.noteErrorRes != null) {
                            ErrorText("নোটটি সঠিক নয় বা খুব বড়")
                        }
                    }

                    if (state.formErrorRes != null) {
                        ErrorText("তথ্য সঠিক নয়। পরিমাণ, দাম ও তারিখ যাচাই করুন।")
                    }
                }
            }
        }

        // ---------- Sticky bottom bar: total + save ----------
        if (canShowForm) {
            Surface(
                color = Color.White,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column {
                        Text(
                            "মোট",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            state.totalPoisha?.let { formatTaka(it) } ?: "—",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Button(
                        onClick = viewModel::save,
                        enabled = state.canSave && showProductRow,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            if (state.isSaving) "সংরক্ষণ হচ্ছে..." else "বিক্রি সংরক্ষণ করুন",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    // ---------- New customer dialog ----------
    if (showAddCustomer) {
        AlertDialog(
            onDismissRequest = {
                if (!addingCustomer) showAddCustomer = false
            },
            title = { Text("নতুন কাস্টমার") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newCustomerName,
                        onValueChange = { newCustomerName = it.take(100) },
                        label = { Text("কাস্টমারের নাম") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newCustomerPhone,
                        onValueChange = { newCustomerPhone = it.take(20) },
                        label = { Text("ফোন নম্বর (ঐচ্ছিক)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                    )
                    val customerError = newCustomerError
                    if (customerError != null) {
                        ErrorText(customerError)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !addingCustomer && newCustomerName.isNotBlank(),
                    onClick = {
                        val businessId = state.businessId
                        if (businessId != null) {
                            scope.launch {
                                addingCustomer = true
                                val newId = onAddCustomer(
                                    businessId,
                                    newCustomerName,
                                    newCustomerPhone
                                )
                                addingCustomer = false
                                if (newId != null) {
                                    viewModel.onCustomerSelected(newId)
                                    newCustomerName = ""
                                    newCustomerPhone = ""
                                    newCustomerError = null
                                    showAddCustomer = false
                                } else {
                                    newCustomerError =
                                        "কাস্টমার যোগ করা যায়নি। নাম ও ফোন নম্বর যাচাই করুন।"
                                }
                            }
                        }
                    }
                ) {
                    Text(if (addingCustomer) "যোগ হচ্ছে..." else "যোগ করুন")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !addingCustomer,
                    onClick = { showAddCustomer = false }
                ) {
                    Text("বাতিল")
                }
            }
        )
    }
}

@Composable
private fun SaleTopBar(onBack: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.primary,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onBack,
                modifier = Modifier.semantics { contentDescription = "ফিরে যান" }
            ) {
                Text("←", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }

            Text(
                "বিক্রি যোগ করুন",
                modifier = Modifier.weight(1f),
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionCard(
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.secondary
    )
}

@Composable
private fun ErrorText(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall
    )
}

@Composable
private fun RoundStepButton(
    symbol: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val background = if (enabled) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val foreground = if (enabled) Color.White else MaterialTheme.colorScheme.outline

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(background)
            .semantics { contentDescription = description }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            symbol,
            color = foreground,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SaleSavedCard(
    totalPoisha: Long?,
    creditPoisha: Long?,
    onNewSale: () -> Unit,
    onBack: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "✓ বিক্রির হিসাব সংরক্ষণ হয়েছে",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )

            if (totalPoisha != null) {
                Text("মোট বিক্রি: ${formatTaka(totalPoisha)}")
            }

            if ((creditPoisha ?: 0L) > 0L) {
                Text(
                    "বাকি: ${formatTaka(creditPoisha ?: 0L)}",
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )
            }

            Button(
                onClick = onNewSale,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("আরেকটি বিক্রি যোগ করুন", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onBack,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("ড্যাশবোর্ডে ফিরে যান")
            }
        }
    }
}

// =====================================================================
// Sale history (unchanged)
// =====================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SaleHistoryScreen(
    viewModel: SaleHistoryViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    var showDatePicker by remember { mutableStateOf(false) }

    val selectedDateText = remember(state.selectedDateMillis) {
        SimpleDateFormat(
            "dd MMMM yyyy",
            Locale("bn", "BD")
        ).format(Date(state.selectedDateMillis))
    }

    val todayStart = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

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
            "বিক্রির ইতিহাস",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(Modifier.height(14.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "নির্বাচিত তারিখ",
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    selectedDateText,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(Modifier.height(12.dp))

                Button(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("ক্যালেন্ডার থেকে তারিখ বাছাই করুন")
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = viewModel::showPreviousDay
                    ) {
                        Text("← আগের দিন")
                    }

                    OutlinedButton(
                        onClick = viewModel::showToday
                    ) {
                        Text("আজ")
                    }

                    OutlinedButton(
                        onClick = viewModel::showNextDay,
                        enabled = state.selectedDateMillis < todayStart
                    ) {
                        Text("পরের দিন →")
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        when {
            state.isLoading -> {
                CircularProgressIndicator()
                Text("বিক্রির হিসাব লোড হচ্ছে...")
            }

            state.businessId == null -> {
                Text("আগে একটি ব্যবসা তৈরি করুন।")
            }

            !state.hasSales -> {
                Text("এই তারিখে কোনো বিক্রির হিসাব নেই।")
            }

            else -> {
                Text("মোট বিক্রির এন্ট্রি: ${state.sales.size}")

                Spacer(Modifier.height(10.dp))

                state.sales.forEach { sale ->
                    SaleHistoryCard(sale)
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis =
                localDayToUtcDate(state.selectedDateMillis),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return utcTimeMillis <= localDayToUtcDate(todayStart)
                }
            }
        )

        DatePickerDialog(
            onDismissRequest = {
                showDatePicker = false
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selected ->
                            viewModel.selectDate(
                                utcDateToLocalDay(selected)
                            )
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("নির্বাচন করুন")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDatePicker = false
                    }
                ) {
                    Text("বাতিল")
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                title = {
                    Text("তারিখ নির্বাচন করুন")
                },
                headline = {
                    Text("বিক্রির তারিখ")
                }
            )
        }
    }
}

private fun localDayToUtcDate(millis: Long): Long {
    val local = Calendar.getInstance().apply {
        timeInMillis = millis
    }

    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(
            local.get(Calendar.YEAR),
            local.get(Calendar.MONTH),
            local.get(Calendar.DAY_OF_MONTH)
        )
    }.timeInMillis
}

private fun utcDateToLocalDay(millis: Long): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = millis
    }

    return Calendar.getInstance().apply {
        clear()
        set(
            utc.get(Calendar.YEAR),
            utc.get(Calendar.MONTH),
            utc.get(Calendar.DAY_OF_MONTH)
        )
    }.timeInMillis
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
        Column(modifier = Modifier.padding(16.dp)) {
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
                "সময়: ${formatDate(sale.transactionDate)}",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

private fun paymentLabel(method: PaymentMethod): String =
    when (method) {
        PaymentMethod.CASH -> "ক্যাশ"
        PaymentMethod.BKASH -> "বিকাশ"
        PaymentMethod.NAGAD -> "নগদ (Nagad)"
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
@Composable
private fun MenuHubScreen(
    onBack: () -> Unit,
    onHistory: () -> Unit,
    onCustomerDues: () -> Unit,
    onSupplierDues: () -> Unit,
    onReports: () -> Unit,
    onCashbook: () -> Unit,
    onProducts: () -> Unit,
    onBackup: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(onClick = onBack) {
            Text("← হোমে ফিরে যান")
        }

        Text(
            "মেনু",
            style = MaterialTheme.typography.headlineMedium
        )

        val items = listOf(
            "বিক্রির ইতিহাস" to onHistory,
            "কাস্টমার পাওনা" to onCustomerDues,
            "সাপ্লায়ার দেনা" to onSupplierDues,
            "রিপোর্ট" to onReports,
            "ক্যাশবুক" to onCashbook,
            "পণ্য ও স্টক" to onProducts,
            stringResource(R.string.backup_menu_title) to onBackup
        )

        items.forEach { (title, action) ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                onClick = action
            ) {
                Text(
                    title,
                    modifier = Modifier.padding(20.dp),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}
}
