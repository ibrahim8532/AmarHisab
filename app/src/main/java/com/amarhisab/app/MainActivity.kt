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
import com.amarhisab.app.data.sale.DraftPaymentMode
import com.amarhisab.app.viewmodels.BatchEntryUiState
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
import com.amarhisab.app.data.backup.BackupRestorer
import android.content.Intent
import android.os.Process
import com.amarhisab.app.data.models.AppSettings
import com.amarhisab.app.screens.BackupScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import com.amarhisab.app.ui.categoryDisplayName
import com.amarhisab.app.ui.paymentMethodLabel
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
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import java.text.NumberFormat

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
        val backupRestorer = BackupRestorer(applicationContext, container.database)
        val onInspectBackup: suspend (Uri) -> BackupRestorer.InspectedBackup = { uri ->
            backupRestorer.inspect(uri)
        }
        val onRestoreBackup: suspend (BackupRestorer.InspectedBackup) -> Boolean = { backup ->
            try {
                backupRestorer.restore(backup)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
        }
        val onRestartApp: () -> Unit = {
            val restartIntent = Intent.makeRestartActivityTask(componentName)
            startActivity(restartIntent)
            finishAffinity()
            Process.killProcess(Process.myPid())
        }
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
                    onInspectBackup = onInspectBackup,
                    onRestoreBackup = onRestoreBackup,
                    onRestartApp = onRestartApp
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
    onInspectBackup: suspend (Uri) -> BackupRestorer.InspectedBackup,
    onRestoreBackup: suspend (BackupRestorer.InspectedBackup) -> Boolean,
    onRestartApp: () -> Unit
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
                onNewSale = { saleSession += 1 }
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
            onInspectBackup = onInspectBackup,
            onRestoreBackup = onRestoreBackup,
            onRestartApp = onRestartApp,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SaleEntryScreen(
    viewModel: SaleFormViewModel,
    onBack: () -> Unit,
    onNewSale: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()

    var productMenuIndex by remember { mutableStateOf<Int?>(null) }
    var customerMenu by remember { mutableStateOf(false) }
    var paymentMenu by remember { mutableStateOf(false) }
    var categoryMenu by remember { mutableStateOf(false) }
    var showSaleDatePicker by remember { mutableStateOf(false) }
    var showDueDatePicker by remember { mutableStateOf(false) }

    var showAddCustomer by remember { mutableStateOf(false) }
    var newCustomerName by remember { mutableStateOf("") }
    var newCustomerPhone by remember { mutableStateOf("") }
    var newCustomerError by remember { mutableStateOf<String?>(null) }
    var deleteDraftId by remember { mutableStateOf<Long?>(null) }
    val scrollState = rememberScrollState()

    val selectedCustomer = state.customers.firstOrNull { it.id == state.selectedCustomerId }
    val credit = state.creditPoisha
    val creditNeedsCustomer = (credit ?: 0L) > 0L &&
        state.selectedCustomerId == null && state.newCustomerName.isBlank()
    val canShowForm = !state.isLoading && state.businessId != null && !state.saved

    val doneEntryCount = state.batchEntries.size +
        if (state.formHasEntry && state.editingDraftId == null) 1 else 0
    val totalQuantityPieces = state.saleLines.sumOf { line ->
        (Quantity.parse(line.quantityText) ?: 0L) / 1000L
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
                .verticalScroll(scrollState)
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
                        entryCount = state.savedEntryCount,
                        totalPoisha = state.savedTotalPoisha,
                        receivedPoisha = state.savedReceivedPoisha,
                        creditPoisha = state.savedCreditPoisha,
                        onNewSale = onNewSale,
                        onBack = onBack
                    )
                }

                else -> {
                    if (state.batchEntries.isNotEmpty()) {
                        SectionCard {
                            Text(
                                stringResource(
                                    R.string.batch_list_title,
                                    formatNumberLocale(
                                        state.batchEntries.size.toLong()
                                    )
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                stringResource(R.string.batch_draft_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (state.editingDraftId != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                stringResource(R.string.batch_editing),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            TextButton(onClick = viewModel::cancelEdit) {
                                Text(stringResource(R.string.batch_cancel_edit))
                            }
                        }
                    }

                    if (state.formInvalid) {
                        ErrorText(stringResource(R.string.batch_entry_invalid))
                    }

                    FieldLabel(stringResource(R.string.batch_form_title))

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
                                        when {
                                            state.newCustomerName.isNotBlank() ->
                                                state.newCustomerName
                                            selectedCustomer != null ->
                                                selectedCustomer.name
                                            else -> stringResource(
                                                R.string.new_sale_customer_select
                                            )
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (state.newCustomerName.isNotBlank()) {
                                    Text(
                                        stringResource(R.string.batch_new_customer),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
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

                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                newCustomerError = null
                                showAddCustomer = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.5.dp,
                                MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.new_sale_customer_add),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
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

                                val removeProductDescription =
                                    stringResource(R.string.cd_remove_product)
                                IconButton(
                                    onClick = { viewModel.removeProductLine(index) },
                                    modifier = Modifier.semantics {
                                        contentDescription = removeProductDescription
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
                                selected = state.paymentMode == DraftPaymentMode.CASH,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    viewModel.onPaymentModeSelected(
                                        DraftPaymentMode.CASH
                                    )
                                }
                            )
                            PaymentModeButton(
                                label = stringResource(R.string.new_sale_pay_credit),
                                icon = Icons.Default.Handshake,
                                selected = state.paymentMode == DraftPaymentMode.CREDIT,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    viewModel.onPaymentModeSelected(
                                        DraftPaymentMode.CREDIT
                                    )
                                }
                            )
                            PaymentModeButton(
                                label = stringResource(R.string.new_sale_pay_partial),
                                icon = Icons.Default.DonutLarge,
                                selected = state.paymentMode == DraftPaymentMode.PARTIAL,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    viewModel.onPaymentModeSelected(
                                        DraftPaymentMode.PARTIAL
                                    )
                                }
                            )
                        }

                        if (state.paymentMode == DraftPaymentMode.PARTIAL) {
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

                        if (state.paymentMode != DraftPaymentMode.CASH || (credit ?: 0L) > 0L) {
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
                                        paymentMethodLabel(state.paymentMethod)
                                )
                            }

                            DropdownMenu(
                                expanded = paymentMenu,
                                onDismissRequest = { paymentMenu = false }
                            ) {
                                PaymentMethod.values().forEach { method ->
                                    DropdownMenuItem(
                                        text = { Text(paymentMethodLabel(method)) },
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
                                        (selectedCategory?.name?.let { categoryDisplayName(it) }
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
                                        text = { Text(categoryDisplayName(category.name)) },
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

                    state.formErrorRes?.let { errorRes ->
                        ErrorText(stringResource(errorRes))
                    }

                    // ---------- Add this customer to the batch list ----------
                    Button(
                        onClick = {
                            viewModel.addToList()
                            scope.launch { scrollState.animateScrollTo(0) }
                        },
                        enabled = state.canAddToList,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(
                                if (state.editingDraftId != null) {
                                    R.string.batch_update_entry
                                } else {
                                    R.string.batch_add_to_list
                                }
                            ),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // ---------- Batch list ----------
                    FieldLabel(
                        stringResource(
                            R.string.batch_list_title,
                            formatNumberLocale(state.batchEntries.size.toLong())
                        )
                    )

                    if (state.batchEntries.isEmpty()) {
                        Text(
                            stringResource(R.string.batch_list_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        state.batchEntries.forEach { batchEntry ->
                            BatchEntryCard(
                                batchEntry = batchEntry,
                                isInvalid =
                                    state.invalidDraftId == batchEntry.draftId ||
                                        !batchEntry.isValid,
                                isEditing =
                                    state.editingDraftId == batchEntry.draftId,
                                enabled = !state.isSaving,
                                onEdit = {
                                    viewModel.editDraft(batchEntry.draftId)
                                    scope.launch {
                                        scrollState.animateScrollTo(0)
                                    }
                                },
                                onDelete = {
                                    deleteDraftId = batchEntry.draftId
                                }
                            )
                        }

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor =
                                    MaterialTheme.colorScheme.primaryContainer
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BatchTotalRow(
                                    label = stringResource(
                                        R.string.batch_total_sales
                                    ),
                                    amountPoisha = state.batchTotalPoisha,
                                    bold = true
                                )
                                BatchTotalRow(
                                    label = stringResource(
                                        R.string.batch_total_received
                                    ),
                                    amountPoisha = state.batchReceivedPoisha,
                                    bold = false
                                )
                                BatchTotalRow(
                                    label = stringResource(
                                        R.string.batch_total_due
                                    ),
                                    amountPoisha = state.batchCreditPoisha,
                                    bold = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // ---------- Sticky bottom Done button ----------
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
                    if (!state.canDone && !state.isSaving) {
                        Text(
                            stringResource(R.string.batch_empty),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        )
                    }

                    Button(
                        onClick = viewModel::done,
                        enabled = state.canDone,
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
                                    R.string.batch_done,
                                    formatNumberLocale(doneEntryCount.toLong())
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
    // The customer is attached to this entry only; the customer row is
    // created inside the Done transaction, never before.
    if (showAddCustomer) {
        AlertDialog(
            onDismissRequest = { showAddCustomer = false },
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
                    enabled = newCustomerName.isNotBlank(),
                    onClick = {
                        if (viewModel.onNewCustomerAdded(
                                newCustomerName, newCustomerPhone
                            )
                        ) {
                            newCustomerName = ""
                            newCustomerPhone = ""
                            newCustomerError = null
                            showAddCustomer = false
                        } else {
                            newCustomerError = "add_customer_error"
                        }
                    }
                ) {
                    Text(stringResource(R.string.new_sale_add))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddCustomer = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // ---------- Delete batch entry confirmation ----------
    if (deleteDraftId != null) {
        AlertDialog(
            onDismissRequest = { deleteDraftId = null },
            title = { Text(stringResource(R.string.batch_delete_title)) },
            text = { Text(stringResource(R.string.batch_delete_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteDraftId?.let { viewModel.deleteDraft(it) }
                        deleteDraftId = null
                    }
                ) {
                    Text(
                        stringResource(R.string.batch_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteDraftId = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}


@Composable
private fun BatchTotalRow(label: String, amountPoisha: Long, bold: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = if (bold) {
                MaterialTheme.typography.titleMedium
            } else {
                MaterialTheme.typography.bodyLarge
            },
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
        Text(
            formatMoneyLocale(amountPoisha),
            style = if (bold) {
                MaterialTheme.typography.titleLarge
            } else {
                MaterialTheme.typography.bodyLarge
            },
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

@Composable
private fun BatchEntryCard(
    batchEntry: BatchEntryUiState,
    isInvalid: Boolean,
    isEditing: Boolean,
    enabled: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isInvalid) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(
            if (isInvalid || isEditing) 2.dp else 1.dp,
            when {
                isInvalid -> MaterialTheme.colorScheme.error
                isEditing -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        batchEntry.customerName
                            ?: stringResource(R.string.batch_no_customer),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (batchEntry.isNewCustomer) {
                        Text(
                            stringResource(R.string.batch_new_customer),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (isEditing) {
                        Text(
                            stringResource(R.string.batch_editing),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    batchEntry.totalPoisha?.let { formatMoneyLocale(it) } ?: "—",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (batchEntry.productSummary.isNotBlank()) {
                Text(
                    batchEntry.productSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                when (batchEntry.entry.paymentMode) {
                    DraftPaymentMode.CASH ->
                        stringResource(R.string.batch_entry_cash)
                    DraftPaymentMode.CREDIT -> stringResource(
                        R.string.batch_entry_due,
                        batchEntry.creditPoisha?.let {
                            formatMoneyLocale(it)
                        } ?: "—"
                    )
                    DraftPaymentMode.PARTIAL -> stringResource(
                        R.string.batch_entry_partial,
                        batchEntry.receivedPoisha?.let {
                            formatMoneyLocale(it)
                        } ?: "—",
                        batchEntry.creditPoisha?.let {
                            formatMoneyLocale(it)
                        } ?: "—"
                    )
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = if ((batchEntry.creditPoisha ?: 0L) > 0L) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )

            if (isInvalid) {
                ErrorText(stringResource(R.string.batch_entry_invalid))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onEdit, enabled = enabled) {
                    Text(stringResource(R.string.batch_edit))
                }
                TextButton(onClick = onDelete, enabled = enabled) {
                    Text(
                        stringResource(R.string.batch_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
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
            val backDescription = stringResource(R.string.cd_back)
            IconButton(
                onClick = onBack,
                modifier = Modifier.semantics {
                    contentDescription = backDescription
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
    entryCount: Int,
    totalPoisha: Long,
    receivedPoisha: Long,
    creditPoisha: Long,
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
                    stringResource(R.string.batch_saved_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Text(
                stringResource(
                    R.string.batch_saved_count,
                    formatNumberLocale(entryCount.toLong())
                )
            )
            Text(
                stringResource(
                    R.string.batch_saved_total,
                    formatMoneyLocale(totalPoisha)
                )
            )
            Text(
                stringResource(
                    R.string.batch_saved_received,
                    formatMoneyLocale(receivedPoisha)
                )
            )
            if (creditPoisha > 0L) {
                Text(
                    stringResource(
                        R.string.batch_saved_due,
                        formatMoneyLocale(creditPoisha)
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
    val locale = Locale.getDefault()

    val selectedDateText = remember(state.selectedDateMillis, locale) {
        SimpleDateFormat(
            "dd MMMM yyyy",
            locale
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
            .background(MaterialTheme.colorScheme.background)
    ) {
        GreenScreenHeader(
            title = stringResource(R.string.history_title),
            subtitle = stringResource(R.string.history_subtitle),
            icon = Icons.Default.History,
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        stringResource(R.string.history_selected_date),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(6.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            selectedDateText,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    Button(
                        onClick = { showDatePicker = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            stringResource(R.string.history_pick_date),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = viewModel::showPreviousDay,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                        ) {
                            Text(
                                stringResource(R.string.history_prev_day),
                                fontSize = 13.sp,
                                softWrap = false,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = viewModel::showToday,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                        ) {
                            Text(
                                stringResource(R.string.history_today),
                                fontSize = 13.sp,
                                softWrap = false,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = viewModel::showNextDay,
                            enabled = state.selectedDateMillis < todayStart,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                        ) {
                            Text(
                                stringResource(R.string.history_next_day),
                                fontSize = 13.sp,
                                softWrap = false,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            when {
                state.isLoading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            stringResource(R.string.history_loading),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                state.businessId == null -> {
                    Text(
                        stringResource(R.string.history_no_business),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                !state.hasSales -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.ShoppingCart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                stringResource(R.string.history_empty),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                else -> {
                    Text(
                        stringResource(
                            R.string.history_total_entries,
                            NumberFormat.getIntegerInstance(locale)
                                .format(state.sales.size)
                        ),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Spacer(Modifier.height(10.dp))

                    state.sales.forEach { sale ->
                        SaleHistoryCard(sale)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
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
                    Text(stringResource(R.string.common_select))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                title = {
                    Text(
                        stringResource(R.string.history_pick_title),
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp)
                    )
                },
                headline = {
                    Text(
                        stringResource(R.string.history_pick_headline),
                        modifier = Modifier.padding(start = 24.dp)
                    )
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
    val locale = Locale.getDefault()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.ShoppingCart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    sale.productName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(
                        R.string.history_quantity,
                        formatQuantity(sale.quantityMilli)
                    ),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    stringResource(
                        R.string.history_unit_price,
                        Money.formatWithSymbol(sale.unitPricePoisha, locale)
                    ),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    stringResource(
                        R.string.history_payment,
                        paymentMethodLabel(sale.paymentMethod)
                    ),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (sale.note.isNotBlank()) {
                    Text(
                        stringResource(R.string.history_note, sale.note),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    stringResource(
                        R.string.history_time,
                        formatDate(sale.transactionDate)
                    ),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                Money.formatWithSymbol(sale.amountPoisha, locale),
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
        }
    }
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
        Locale.getDefault()
    ).format(Date(millis))
}
@Composable
private fun GreenScreenHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.horizontalGradient(
                    listOf(AmarHisabColors.Green900, AmarHisabColors.Green700)
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    maxLines = 2
                )
            }
            Icon(
                icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier
                    .padding(end = 10.dp)
                    .size(28.dp)
            )
        }
    }
}

private data class MenuItemUi(
    val titleRes: Int,
    val subtitleRes: Int,
    val icon: ImageVector,
    val action: () -> Unit
)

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
    var showAbout by remember { mutableStateOf(false) }

    val items = listOf(
        MenuItemUi(
            R.string.menu_history, R.string.menu_history_sub,
            Icons.Default.History, onHistory
        ),
        MenuItemUi(
            R.string.menu_customer_dues, R.string.menu_customer_dues_sub,
            Icons.Default.People, onCustomerDues
        ),
        MenuItemUi(
            R.string.menu_supplier_dues, R.string.menu_supplier_dues_sub,
            Icons.Default.Handshake, onSupplierDues
        ),
        MenuItemUi(
            R.string.menu_reports, R.string.menu_reports_sub,
            Icons.Default.BarChart, onReports
        ),
        MenuItemUi(
            R.string.menu_cashbook, R.string.menu_cashbook_sub,
            Icons.Default.MenuBook, onCashbook
        ),
        MenuItemUi(
            R.string.menu_products, R.string.menu_products_sub,
            Icons.Default.Inventory2, onProducts
        ),
        MenuItemUi(
            R.string.backup_menu_title, R.string.menu_backup_sub,
            Icons.Default.CloudUpload, onBackup
        ),
        MenuItemUi(
            R.string.menu_about, R.string.menu_about_sub,
            Icons.Default.Info
        ) { showAbout = true }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GreenScreenHeader(
            title = stringResource(R.string.menu_title),
            subtitle = stringResource(R.string.menu_subtitle),
            icon = Icons.Default.Storefront,
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items.forEach { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = item.action,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                item.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                stringResource(item.titleRes),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2
                            )
                            Text(
                                stringResource(item.subtitleRes),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            icon = {
                Icon(
                    Icons.Default.Storefront,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text(stringResource(R.string.app_about_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.menu_about_sub))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.menu_version, "1.0"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) {
                    Text(stringResource(R.string.menu_close))
                }
            }
        )
    }
}
}
