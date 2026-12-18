
package com.amarhisab.app

import androidx.compose.foundation.background

import android.os.Bundle
import android.content.Intent
import androidx.appcompat.app.AlertDialog
import java.io.File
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
import androidx.compose.ui.unit.dp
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

        val crashFile = File(filesDir, "amarhisab-crash.txt")

if (crashFile.exists()) {
    val crashText = runCatching {
        crashFile.readText()
    }.getOrDefault("Crash report could not be read.")

    AlertDialog.Builder(this)
        .setTitle("Amar Hisab Crash Report")
        .setMessage(crashText.take(12000))
        .setPositiveButton("Share Report") { _, _ ->
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, crashText)
            }
            startActivity(
                Intent.createChooser(intent, "Share crash report")
            )
        }
        .setNegativeButton("Close", null)
        .show()

    return
}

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
            MaterialTheme(colorScheme = AmarHisabColorScheme) {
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

            SummaryCard("মোট আয়", formatTaka(state.totalIncomePoisha))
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
                Text("সাপ্লাইয়ারের দেনা ও পরিশোধ")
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




@Composable
private fun SaleEntryScreen(
    viewModel: SaleFormViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    var paymentMenu by remember { mutableStateOf(false) }
    var customerMenu by remember { mutableStateOf(false) }
    var expandedProductIndex by remember { mutableStateOf<Int?>(null) }

    var showAddCustomer by remember { mutableStateOf(false) }
var newCustomerName by remember { mutableStateOf("") }
var newCustomerPhone by remember { mutableStateOf("") }
var newCustomerAddress by remember { mutableStateOf("") }
var customerSaveError by remember { mutableStateOf(false) }
var customerSaving by remember { mutableStateOf(false) }

    val green = Color(0xFF087A45)
    val paleGreen = Color(0xFFEAF8E9)
    val borderColor = Color(0xFFDCE5DF)
    val red = Color(0xFFD92323)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // Header
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF00613D)
            ),
            shape = MaterialTheme.shapes.large
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "←",
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium
                )

                Spacer(Modifier.width(14.dp))

                Column {
                    Text(
                        "Amar Hisab",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        "আমার হিসাব",
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }

                Spacer(Modifier.weight(1f))

                Text(
                    "নতুন বিক্রি",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("← ফিরে যান", color = green)
            }

            Text(
                "🛒 নতুন বিক্রি",
                style = MaterialTheme.typography.headlineSmall
            )
        }

        if (state.isLoading) {
            CircularProgressIndicator()
            Text("তথ্য লোড হচ্ছে...")
        } else if (state.businessId == null) {
            Text("আগে ব্যবসা তৈরি করুন।")
        } else {
            // Date and sale information
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp, borderColor
                    ),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White
                    )
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("📅 বিক্রির তারিখ")
                        Text(
                            state.selectedDate.toString(),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp, borderColor
                    ),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White
                    )
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("বিক্রির ধরন")
                        Text(
                            "নতুন বিক্রি",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Customer selector
            Card(
                modifier = Modifier.fillMaxWidth(),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp, borderColor
                ),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                )
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        "👤 কাস্টমার নির্বাচন করুন",
                        style = MaterialTheme.typography.titleMedium
                    )

                    Spacer(Modifier.height(6.dp))

                    OutlinedButton(
                        onClick = { customerMenu = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            state.customers.firstOrNull {
                                it.id == state.selectedCustomerId
                            }?.name ?: "নগদ / কাস্টমার নির্বাচন"
                        )
                    }

                    DropdownMenu(
                        expanded = customerMenu,
                        onDismissRequest = { customerMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("কোনো কাস্টমার নয়") },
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
                    }

                    Spacer(Modifier.height(8.dp))

Button(
    onClick = {
        newCustomerName = ""
        newCustomerPhone = ""
        newCustomerAddress = ""
        customerSaveError = false
        showAddCustomer = true
    },
    modifier = Modifier.fillMaxWidth(),
    colors = ButtonDefaults.buttonColors(
        containerColor = green
    )
) {
    Text("+ নতুন কাস্টমার যোগ করুন")
}

                    Text(
                        "নগদ বিক্রিতে কাস্টমার নির্বাচন বাধ্যতামূলক নয়।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Product table
            Card(
                modifier = Modifier.fillMaxWidth(),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp, borderColor
                ),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                )
            ) {
                Column(Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "▣ পণ্যসমূহ",
                            style = MaterialTheme.typography.titleLarge,
                            color = green
                        )

                        Spacer(Modifier.weight(1f))

                        Text(
                            "মোট ${state.saleLines.size}টি",
                            color = green
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .background(
                                paleGreen,
                                MaterialTheme.shapes.small
                            )
                            .padding(7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("পণ্য", modifier = Modifier.weight(1.1f))
                        Text("পরিমাণ", modifier = Modifier.weight(1.1f))
                        Text("দাম", modifier = Modifier.weight(0.8f))
                        Text("মোট", modifier = Modifier.weight(0.8f))
                    }

                    state.saleLines.forEachIndexed { index, line ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1.1f)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        expandedProductIndex = index
                                    },
                                    contentPadding = PaddingValues(
                                        horizontal = 5.dp,
                                        vertical = 3.dp
                                    )
                                ) {
                                    Text(
                                        line.productName.ifBlank {
                                            "নির্বাচন"
                                        },
                                        maxLines = 1
                                    )
                                }

                                DropdownMenu(
                                    expanded = expandedProductIndex == index,
                                    onDismissRequest = {
                                        expandedProductIndex = null
                                    }
                                ) {
                                    state.products.forEach { product ->
                                        DropdownMenuItem(
                                            text = { Text(product.name) },
                                            onClick = {
                                                viewModel.onLineProductSelected(
                                                    index,
                                                    product.id
                                                )
                                                expandedProductIndex = null
                                            }
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.weight(1.1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                TextButton(
                                    onClick = {
                                        val current =
                                            line.quantityText.toBigDecimalOrNull()
                                                ?: java.math.BigDecimal.ONE

                                        val next = current.subtract(
                                            java.math.BigDecimal.ONE
                                        ).max(java.math.BigDecimal.ONE)

                                        viewModel.onLineQuantityChanged(
                                            index,
                                            next.stripTrailingZeros().toPlainString()
                                        )
                                    },
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text("−", color = green)
                                }

                                Text(
                                    line.quantityText.ifBlank { "0" },
                                    maxLines = 1
                                )

                                TextButton(
                                    onClick = {
                                        val current =
                                            line.quantityText.toBigDecimalOrNull()
                                                ?: java.math.BigDecimal.ZERO

                                        val next = current.add(
                                            java.math.BigDecimal.ONE
                                        )

                                        viewModel.onLineQuantityChanged(
                                            index,
                                            next.stripTrailingZeros().toPlainString()
                                        )
                                    },
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text("+", color = green)
                                }
                            }

                            OutlinedTextField(
                                value = line.unitPriceText,
                                onValueChange = {
                                    viewModel.onLineUnitPriceChanged(index, it)
                                },
                                modifier = Modifier.weight(0.8f),
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall,
                                placeholder = { Text("৳") }
                            )

                            Text(
                                line.lineTotalPoisha?.let {
                                    formatTaka(it)
                                } ?: "—",
                                modifier = Modifier.weight(0.8f),
                                color = green,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = {
                                    viewModel.removeProductLine(index)
                                }
                            ) {
                                Text("🗑 বাদ দিন", color = red)
                            }
                        }

                        HorizontalDivider(color = borderColor)
                    }

                    Spacer(Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = viewModel::addProductLine,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = state.saleLines.size < 100
                    ) {
                        Text(
                            "⊕ পণ্য যোগ করুন",
                            color = green
                        )
                    }

                    if (state.products.isEmpty()) {
                        Text("আগে পণ্য যোগ করুন।")
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Total sale
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = paleGreen
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "🛒 মোট বিক্রি",
                        style = MaterialTheme.typography.titleLarge
                    )

                    Spacer(Modifier.weight(1f))

                    Text(
                        state.totalPoisha?.let {
                            formatTaka(it)
                        } ?: "—",
                        color = green,
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Received and due
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp, borderColor
                    ),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White
                    )
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Text("💵 আদায়কৃত টাকা (৳)")

                        OutlinedTextField(
                            value = state.receivedNowText,
                            onValueChange = viewModel::onReceivedNowChanged,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            placeholder = { Text("৳") }
                        )
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFFFEAF0)
                    )
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("🤲 বাকি টাকা")

                        Text(
                            state.creditPoisha?.let {
                                formatTaka(it)
                            } ?: "—",
                            color = red,
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                }
            }

            if (state.receivedErrorRes != null) {
                Text(
                    "আদায়কৃত টাকার পরিমাণ সঠিক নয়।",
                    color = red
                )
            }

            if (state.creditPoisha != null &&
                state.creditPoisha!! > 0L &&
                state.customerErrorRes != null
            ) {
                Text(
                    "বাকির বিক্রির জন্য কাস্টমার নির্বাচন করুন।",
                    color = red
                )
            }

            Spacer(Modifier.height(12.dp))

            // Payment method
            Text("পেমেন্ট পদ্ধতি")

            OutlinedButton(
                onClick = { paymentMenu = true },
                modifier = Modifier.fillMaxWidth()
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

            Spacer(Modifier.height(12.dp))

            // Note
            OutlinedTextField(
                value = state.noteText,
                onValueChange = viewModel::onNoteChanged,
                label = { Text("▤ নোট (ঐচ্ছিক)") },
                placeholder = {
                    Text("যেমন: নিয়মিত ক্রেতা, পরে টাকা দেবে...")
                },
                modifier = Modifier.fillMaxWidth()
            )

            if (state.formErrorRes != null) {
                Text(
                    "তথ্য যাচাই করুন। পণ্যের পরিমাণ ও দাম সঠিকভাবে দিন।",
                    color = red
                )
            }

            if (state.saved) {
                Text(
                    "বিক্রির হিসাব সংরক্ষণ হয়েছে।",
                    color = green
                )
            }
if (showAddCustomer) {
    AlertDialog(
        onDismissRequest = {
            if (!customerSaving) showAddCustomer = false
        },
        title = {
            Text("নতুন কাস্টমার যোগ করুন")
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newCustomerName,
                    onValueChange = { newCustomerName = it },
                    label = { Text("কাস্টমারের নাম *") },
                    singleLine = true
                )

                OutlinedTextField(
                    value = newCustomerPhone,
                    onValueChange = { newCustomerPhone = it },
                    label = { Text("মোবাইল নম্বর") },
                    singleLine = true
                )

                OutlinedTextField(
                    value = newCustomerAddress,
                    onValueChange = { newCustomerAddress = it },
                    label = { Text("ঠিকানা") },
                    singleLine = true
                )

                if (customerSaveError) {
                    Text(
                        "কাস্টমার সংরক্ষণ করা যায়নি। নাম যাচাই করুন।",
                        color = Color.Red
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !customerSaving &&
                    newCustomerName.isNotBlank(),
                onClick = {
                    customerSaving = true
                    customerSaveError = false

                    viewModel.addCustomer(
                        name = newCustomerName,
                        phone = newCustomerPhone,
                        address = newCustomerAddress
                    ) { success ->
                        customerSaving = false
                        if (success) {
                            showAddCustomer = false
                        } else {
                            customerSaveError = true
                        }
                    }
                }
            ) {
                Text(
                    if (customerSaving) "সংরক্ষণ হচ্ছে..."
                    else "সংরক্ষণ করুন"
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = { showAddCustomer = false },
                enabled = !customerSaving
            ) {
                Text("বাতিল")
            }
        }
    )
}
            

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = viewModel::save,
                enabled = state.canSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF008747)
                )
            ) {
                Text(
                    if (state.isSaving) {
                        "সংরক্ষণ হচ্ছে..."
                    } else {
                        "✓  বিক্রি সংরক্ষণ করুন"
                    },
                    style = MaterialTheme.typography.titleLarge
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}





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
                "সময়: ${formatDate(sale.transactionDate)}",
                style = MaterialTheme.typography.bodySmall
            )
        }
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
