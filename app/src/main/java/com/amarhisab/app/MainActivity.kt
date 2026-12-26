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
import com.amarhisab.app.ui.theme.AmarHisabColors
import com.amarhisab.app.utils.Money
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingBag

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
            supplierViewModel = supplierDueViewModel,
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

private enum class SalePaymentMode { CASH, CREDIT, PARTIAL }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SaleEntryScreen(
    viewModel: SaleFormViewModel,
    onBack: () -> Unit,
    onNewSale: () -> Unit,
    onAddCustomer: suspend (Long, String, String) -> Long?
) {
    val state by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()

    var productMenuIndex by remember { mutableStateOf<Int?>(null) }
    var customerMenu by remember { mutableStateOf(false) }
    var paymentMenu by remember { mutableStateOf(false) }
    var categoryMenu by remember { mutableStateOf(false) }
    var paymentMode by remember { mutableStateOf(SalePaymentMode.CASH) }
    var showSaleDatePicker by remember { mutableStateOf(false) }
    var showDueDatePicker by remember { mutableStateOf(false) }

    var showAddCustomer by remember { mutableStateOf(false) }
    var newCustomerName by remember { mutableStateOf("") }
    var newCustomerPhone by remember { mutableStateOf("") }
    var newCustomerError by remember { mutableStateOf<String?>(null) }
    var addingCustomer by remember { mutableStateOf(false) }

    val selectedCustomer = state.customers.firstOrNull { it.id == state.selectedCustomerId }
    val credit = state.creditPoisha
    val creditNeedsCustomer = (credit ?: 0L) > 0L && state.selectedCustomerId == null
    val canShowForm = !state.isLoading && state.businessId != null && !state.saved

    // Why saving is blocked, shown above the save button so a grey
    // button never leaves the user guessing. Completely blank extra
    // rows are ignored (the ViewModel skips them too).
    val filledLines = state.saleLines.filter { !it.isBlank }
    val saveBlockedReasonRes: Int? = when {
        filledLines.isEmpty() -> R.string.new_sale_save_blocked_no_product
        filledLines.any { it.productId == null } ->
            R.string.new_sale_save_blocked_select_product
        filledLines.any {
            it.lineTotalPoisha == null || it.lineTotalPoisha <= 0L
        } -> R.string.new_sale_save_blocked_quantity_price
        creditNeedsCustomer -> R.string.new_sale_customer_required
        else -> null
    }
    val totalQuantityPieces = state.saleLines.sumOf { line ->
        (Quantity.parse(line.quantityText) ?: 0L) / 1000L
    }

    // Start with one blank product row, like the design.
    LaunchedEffect(state.businessId, state.isLoading) {
        if (!state.isLoading && state.businessId != null &&
            state.saleLines.isEmpty() && !state.saved
        ) {
            viewModel.addProductLine()
        }
    }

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
                    Text(stringResource(R.string.new_sale_loading))
                }

                state.businessId == null -> {
                    Text(stringResource(R.string.new_sale_create_business_first))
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
                    // ---------- 1. Customer (optional) ----------
                    SectionCard {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { customerMenu = true }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        stringResource(R.string.new_sale_customer_optional),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        selectedCustomer?.name
                                            ?: stringResource(R.string.new_sale_customer_select),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            DropdownMenu(
                                expanded = customerMenu,
                                onDismissRequest = { customerMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.new_sale_customer_none)) },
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
                                            stringResource(R.string.new_sale_customer_add),
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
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
                            ErrorText(stringResource(R.string.new_sale_customer_required))
                        }
                    }

                    // ---------- 2. Product rows ----------
                    FieldLabel(stringResource(R.string.new_sale_products))

                    if (state.products.isEmpty()) {
                        ErrorText(stringResource(R.string.new_sale_no_products))
                    }

                    state.saleLines.forEachIndexed { index, line ->
                        val quantity = Quantity.parse(line.quantityText)?.div(1000L) ?: 0L
                        SectionCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ShoppingBag,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }

                                Box(modifier = Modifier.weight(1f)) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(enabled = state.products.isNotEmpty()) {
                                                productMenuIndex = index
                                            }
                                            .padding(vertical = 2.dp)
                                    ) {
                                        Text(
                                            line.productName.ifBlank {
                                                stringResource(R.string.new_sale_product_select)
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val unitPrice = Money.parse(line.unitPriceText)
                                        if (line.productId != null && unitPrice != null) {
                                            Text(
                                                stringResource(
                                                    R.string.new_sale_per_piece,
                                                    formatMoneyLocale(unitPrice)
                                                ),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = productMenuIndex == index,
                                        onDismissRequest = { productMenuIndex = null }
                                    ) {
                                        state.products.forEach { product ->
                                            DropdownMenuItem(
                                                text = { Text(product.name) },
                                                onClick = {
                                                    viewModel.onLineProductSelected(index, product.id)
                                                    if (line.quantityText.isBlank()) {
                                                        viewModel.onLineQuantityChanged(index, "1")
                                                    }
                                                    productMenuIndex = null
                                                }
                                            )
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = { viewModel.removeProductLine(index) },
                                    modifier = Modifier.semantics {
                                        contentDescription = "remove product"
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = stringResource(
                                            R.string.new_sale_remove_product
                                        ),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }

                            if (line.productErrorRes != null) {
                                ErrorText(stringResource(R.string.error_select_product))
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                RoundStepButton(
                                    icon = Icons.Default.Remove,
                                    description = stringResource(
                                        R.string.new_sale_quantity_decrease
                                    ),
                                    enabled = quantity > 1L,
                                    onClick = {
                                        viewModel.onLineQuantityChanged(
                                            index,
                                            (quantity - 1L).toString()
                                        )
                                    }
                                )

                                OutlinedTextField(
                                    value = line.quantityText,
                                    onValueChange = { viewModel.onLineQuantityChanged(index, it) },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    label = {
                                        Text(stringResource(R.string.new_sale_quantity_pieces))
                                    },
                                    textStyle = TextStyle(
                                        textAlign = TextAlign.Center,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number
                                    ),
                                    isError = line.quantityErrorRes != null,
                                    shape = RoundedCornerShape(14.dp)
                                )

                                RoundStepButton(
                                    icon = Icons.Default.Add,
                                    description = stringResource(
                                        R.string.new_sale_quantity_increase
                                    ),
                                    enabled = quantity < 9_999_999L,
                                    onClick = {
                                        viewModel.onLineQuantityChanged(
                                            index,
                                            (quantity + 1L).toString()
                                        )
                                    }
                                )

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        stringResource(R.string.new_sale_line_total),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        line.lineTotalPoisha?.let { formatMoneyLocale(it) } ?: "—",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            if (line.quantityErrorRes != null) {
                                ErrorText(stringResource(R.string.error_quantity_invalid))
                            }

                            OutlinedTextField(
                                value = line.unitPriceText,
                                onValueChange = { viewModel.onLineUnitPriceChanged(index, it) },
                                label = { Text(stringResource(R.string.new_sale_unit_price)) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal
                                ),
                                isError = line.priceErrorRes != null,
                                shape = RoundedCornerShape(14.dp)
                            )

                            if (line.priceErrorRes != null) {
                                ErrorText(stringResource(R.string.error_price_invalid))
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { viewModel.addProductLine() },
                        enabled = state.products.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.new_sale_add_product),
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // ---------- 3. Totals ----------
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
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    stringResource(R.string.new_sale_total_quantity),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    stringResource(
                                        R.string.new_sale_total_quantity_value,
                                        formatNumberLocale(totalQuantityPieces)
                                    ),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    stringResource(R.string.new_sale_total_amount),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    state.totalPoisha?.let { formatMoneyLocale(it) } ?: "—",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    // ---------- 4. Payment type: cash / due / partial ----------
                    SectionCard {
                        FieldLabel(stringResource(R.string.new_sale_payment_type))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PaymentModeButton(
                                label = stringResource(R.string.new_sale_pay_cash),
                                icon = Icons.Default.Payments,
                                selected = paymentMode == SalePaymentMode.CASH,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    paymentMode = SalePaymentMode.CASH
                                    viewModel.onReceivedNowChanged("")
                                }
                            )
                            PaymentModeButton(
                                label = stringResource(R.string.new_sale_pay_credit),
                                icon = Icons.Default.Handshake,
                                selected = paymentMode == SalePaymentMode.CREDIT,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    paymentMode = SalePaymentMode.CREDIT
                                    viewModel.onReceivedNowChanged("0")
                                }
                            )
                            PaymentModeButton(
                                label = stringResource(R.string.new_sale_pay_partial),
                                icon = Icons.Default.DonutLarge,
                                selected = paymentMode == SalePaymentMode.PARTIAL,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    paymentMode = SalePaymentMode.PARTIAL
                                    if (state.receivedNowText.isBlank() ||
                                        state.receivedNowText.trim() == "0"
                                    ) {
                                        viewModel.onReceivedNowChanged("")
                                    }
                                }
                            )
                        }

                        if (paymentMode == SalePaymentMode.PARTIAL) {
                            OutlinedTextField(
                                value = state.receivedNowText,
                                onValueChange = viewModel::onReceivedNowChanged,
                                label = { Text(stringResource(R.string.new_sale_received_now)) },
                                supportingText = {
                                    Text(stringResource(R.string.new_sale_received_hint))
                                },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal
                                ),
                                isError = state.receivedErrorRes != null,
                                shape = RoundedCornerShape(14.dp)
                            )
                        }

                        if (state.receivedErrorRes != null) {
                            ErrorText(stringResource(R.string.error_received_exceeds_total))
                        }

                        if (paymentMode != SalePaymentMode.CASH || (credit ?: 0L) > 0L) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    stringResource(R.string.new_sale_due_amount),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    credit?.let { formatMoneyLocale(it) } ?: "—",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if ((credit ?: 0L) > 0L) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                            }

                            // Due payment date (optional, existing ViewModel feature)
                            OutlinedButton(
                                onClick = { showDueDatePicker = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.CalendarMonth, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    stringResource(R.string.new_sale_due_date) + ": " +
                                        (state.creditDueDate?.let { formatLocalDate(it) }
                                            ?: stringResource(R.string.new_sale_due_date_none))
                                )
                            }
                        }
                    }

                    // ---------- 5. More details ----------
                    SectionCard {
                        FieldLabel(stringResource(R.string.new_sale_more_details))

                        Text(
                            stringResource(R.string.new_sale_payment_method_hint),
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
                                Text(
                                    stringResource(R.string.new_sale_payment_method) + ": " +
                                        paymentLabel(state.paymentMethod)
                                )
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

                        Box(modifier = Modifier.fillMaxWidth()) {
                            val selectedCategory = state.categories
                                .firstOrNull { it.id == state.selectedCategoryId }
                            OutlinedButton(
                                onClick = { categoryMenu = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    stringResource(R.string.new_sale_category) + ": " +
                                        (selectedCategory?.name
                                            ?: stringResource(R.string.new_sale_category_none))
                                )
                            }

                            DropdownMenu(
                                expanded = categoryMenu,
                                onDismissRequest = { categoryMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.new_sale_category_none)) },
                                    onClick = {
                                        viewModel.onCategorySelected(null)
                                        categoryMenu = false
                                    }
                                )
                                state.categories.forEach { category ->
                                    DropdownMenuItem(
                                        text = { Text(category.name) },
                                        onClick = {
                                            viewModel.onCategorySelected(category.id)
                                            categoryMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { showSaleDatePicker = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.new_sale_date) + ": " +
                                    formatLocalDate(state.selectedDate)
                            )
                        }

                        OutlinedTextField(
                            value = state.noteText,
                            onValueChange = viewModel::onNoteChanged,
                            label = { Text(stringResource(R.string.new_sale_note)) },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            maxLines = 4,
                            isError = state.noteErrorRes != null,
                            shape = RoundedCornerShape(14.dp)
                        )

                        if (state.noteErrorRes != null) {
                            ErrorText(stringResource(R.string.error_invalid))
                        }
                    }

                    if (state.formErrorRes != null) {
                        ErrorText(stringResource(R.string.new_sale_form_error))
                    }
                }
            }
        }

        // ---------- Sticky bottom save button ----------
        if (canShowForm) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    if (saveBlockedReasonRes != null && !state.isSaving) {
                        Text(
                            stringResource(saveBlockedReasonRes),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        )
                    }

                    Button(
                        onClick = viewModel::save,
                        enabled = state.canSave && saveBlockedReasonRes == null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (state.isSaving) {
                            stringResource(R.string.new_sale_saving)
                        } else {
                            stringResource(
                                R.string.new_sale_save,
                                state.totalPoisha?.let { formatMoneyLocale(it) } ?: "—"
                            )
                        },
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    }
                }
            }
        }
    }

    // ---------- Date pickers ----------
    if (showSaleDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.datePickerMillis
        )
        DatePickerDialog(
            onDismissRequest = { showSaleDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.onDateSelected(datePickerState.selectedDateMillis)
                        showSaleDatePicker = false
                    }
                ) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showSaleDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showDueDatePicker) {
        val dueDatePickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.creditDueDatePickerMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDueDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.onCreditDueDateSelected(
                            dueDatePickerState.selectedDateMillis
                        )
                        showDueDatePicker = false
                    }
                ) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDueDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = dueDatePickerState)
        }
    }

    // ---------- New customer dialog ----------
    if (showAddCustomer) {
        AlertDialog(
            onDismissRequest = {
                if (!addingCustomer) showAddCustomer = false
            },
            title = { Text(stringResource(R.string.new_sale_new_customer)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newCustomerName,
                        onValueChange = { newCustomerName = it.take(100) },
                        label = { Text(stringResource(R.string.new_sale_customer_name)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newCustomerPhone,
                        onValueChange = { newCustomerPhone = it.take(20) },
                        label = { Text(stringResource(R.string.new_sale_customer_phone)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                    )
                    if (newCustomerError != null) {
                        ErrorText(stringResource(R.string.new_sale_customer_add_error))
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
                                    newCustomerError = "add_customer_error"
                                }
                            }
                        }
                    }
                ) {
                    Text(
                        if (addingCustomer) {
                            stringResource(R.string.new_sale_adding)
                        } else {
                            stringResource(R.string.new_sale_add)
                        }
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !addingCustomer,
                    onClick = { showAddCustomer = false }
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun PaymentModeButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val container = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surface
    }
    val content = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = container,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                label,
                color = content,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SaleTopBar(onBack: () -> Unit) {
    Surface(shadowElevation = 4.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                        listOf(AmarHisabColors.Green900, AmarHisabColors.Green700)
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.semantics {
                    contentDescription = "back"
                }
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = Color.White
                )
            }

            Text(
                stringResource(R.string.new_sale_title),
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
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val background = if (enabled) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val foreground = if (enabled) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.outline
    }

    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(background)
            .semantics { contentDescription = description }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = foreground)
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    stringResource(R.string.new_sale_saved_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            if (totalPoisha != null) {
                Text(
                    stringResource(
                        R.string.new_sale_saved_total,
                        formatMoneyLocale(totalPoisha)
                    )
                )
            }

            if ((creditPoisha ?: 0L) > 0L) {
                Text(
                    stringResource(
                        R.string.new_sale_saved_due,
                        formatMoneyLocale(creditPoisha ?: 0L)
                    ),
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
                Text(stringResource(R.string.new_sale_another), fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onBack,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(stringResource(R.string.new_sale_back_dashboard))
            }
        }
    }
}

private fun formatMoneyLocale(poisha: Long): String =
    com.amarhisab.app.utils.Money.formatWithSymbol(poisha, Locale.getDefault())

private fun formatNumberLocale(value: Long): String =
    java.text.NumberFormat.getNumberInstance(Locale.getDefault()).format(value)

private fun formatLocalDate(date: java.time.LocalDate): String {
    val millis = date.atStartOfDay(java.time.ZoneId.systemDefault())
        .toInstant().toEpochMilli()
    return SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date(millis))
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
