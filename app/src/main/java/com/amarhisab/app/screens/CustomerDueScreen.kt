package com.amarhisab.app.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amarhisab.app.R
import com.amarhisab.app.ui.UiMessage
import com.amarhisab.app.data.database.DueListItem
import com.amarhisab.app.data.models.Customer
import com.amarhisab.app.data.models.CustomerBalance
import com.amarhisab.app.ui.theme.AmarHisabColors
import com.amarhisab.app.utils.Money
import com.amarhisab.app.viewmodels.CustomerDueViewModel
import com.amarhisab.app.viewmodels.SupplierDueViewModel
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale

private enum class DueListTab { ALL, RECEIVABLE, PAYABLE }

@Composable
fun CustomerDueScreen(
    viewModel: CustomerDueViewModel,
    supplierViewModel: SupplierDueViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val supplierState by supplierViewModel.uiState.collectAsState()
    val context = LocalContext.current

    var searchText by remember { mutableStateOf("") }
    var listTab by remember { mutableStateOf(DueListTab.ALL) }
    var selectedCustomerId by remember { mutableStateOf<Long?>(null) }
    var showCustomerDialog by remember { mutableStateOf(false) }
    var showEditCustomerDialog by remember { mutableStateOf(false) }
    var selectedCustomerTab by remember { mutableStateOf(0) }
    var showDueDialog by remember { mutableStateOf(false) }
    var selectedForDue by remember { mutableStateOf<CustomerBalance?>(null) }
    var paymentDueId by remember { mutableStateOf<Long?>(null) }
    var showSupplierDialog by remember { mutableStateOf(false) }
    var supplierPaymentDueId by remember { mutableStateOf<Long?>(null) }
    var editDueItem by remember { mutableStateOf<DueListItem?>(null) }
    var editSupplierDueItem by remember { mutableStateOf<DueListItem?>(null) }
    var showLinkedToSaleMessage by remember { mutableStateOf(false) }

    // A due linked to a sale can not be edited here; explain instead of hiding.
    fun requestEditDue(item: DueListItem) {
        if (item.due.transactionId != null) {
            showLinkedToSaleMessage = true
        } else {
            editDueItem = item
        }
    }

    fun requestEditSupplierDue(item: DueListItem) {
        if (item.due.transactionId != null) {
            showLinkedToSaleMessage = true
        } else {
            editSupplierDueItem = item
        }
    }

    val selectedCustomer = state.customers.firstOrNull {
        it.customerId == selectedCustomerId
    }
    val selectedCustomerInfo = state.customerDetails.firstOrNull {
        it.id == selectedCustomerId
    }

    val query = searchText.trim()
    fun matches(name: String, phone: String = ""): Boolean =
        query.isEmpty() ||
            name.contains(query, ignoreCase = true) ||
            phone.contains(query, ignoreCase = true)

    val receivableCustomers = state.customers.filter { it.outstandingPoisha > 0 }
    val payableDues = supplierState.dues.filter { it.outstandingPoisha > 0 }

    val visibleCustomers = when (listTab) {
        DueListTab.ALL -> state.customers
        DueListTab.RECEIVABLE -> receivableCustomers
        DueListTab.PAYABLE -> emptyList()
    }.filter { matches(it.name, it.phone) }

    val visibleSupplierDues = when (listTab) {
        DueListTab.ALL -> supplierState.dues
        DueListTab.RECEIVABLE -> emptyList()
        DueListTab.PAYABLE -> payableDues
    }.filter { matches(it.due.partyName, it.due.note) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (selectedCustomer == null) {
                DueTopBar(
                    title = stringResource(R.string.custdue_title),
                    subtitle = stringResource(R.string.custdue_subtitle),
                    onBack = onBack
                )

                when {
                    state.isLoading -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    state.businessId == null -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyDueCard(stringResource(R.string.custdue_no_business))
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 14.dp,
                                bottom = 104.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    DueSummaryCard(
                                        title = stringResource(
                                            R.string.custdue_total_receivable
                                        ),
                                        amountPoisha = state.totalOutstandingPoisha,
                                        icon = Icons.Default.People,
                                        containerColor =
                                            MaterialTheme.colorScheme.primaryContainer,
                                        contentColor =
                                            MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    DueSummaryCard(
                                        title = stringResource(
                                            R.string.custdue_total_payable
                                        ),
                                        amountPoisha = supplierState.outstandingPoisha,
                                        icon = Icons.Default.Handshake,
                                        containerColor =
                                            MaterialTheme.colorScheme.errorContainer,
                                        contentColor =
                                            MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            item {
                                DueTabRow(
                                    labels = listOf(
                                        stringResource(
                                            R.string.custdue_tab_all,
                                            formatDueCount(
                                                state.customers.size +
                                                    supplierState.dues.size
                                            )
                                        ),
                                        stringResource(
                                            R.string.custdue_tab_receivable,
                                            formatDueCount(receivableCustomers.size)
                                        ),
                                        stringResource(
                                            R.string.custdue_tab_payable,
                                            formatDueCount(payableDues.size)
                                        )
                                    ),
                                    selectedIndex = listTab.ordinal,
                                    onSelect = { listTab = DueListTab.entries[it] },
                                    fontSize = 12
                                )
                            }

                            item {
                                DueSearchField(
                                    value = searchText,
                                    onValueChange = { searchText = it },
                                    hint = stringResource(R.string.custdue_search_hint)
                                )
                            }

                            if (visibleCustomers.isEmpty() &&
                                visibleSupplierDues.isEmpty()
                            ) {
                                item {
                                    EmptyDueCard(
                                        when {
                                            query.isNotEmpty() ->
                                                stringResource(
                                                    R.string.custdue_empty_search
                                                )
                                            listTab == DueListTab.RECEIVABLE ->
                                                stringResource(
                                                    R.string.custdue_empty_receivable
                                                )
                                            listTab == DueListTab.PAYABLE ->
                                                stringResource(
                                                    R.string.custdue_empty_payable
                                                )
                                            else ->
                                                stringResource(
                                                    R.string.custdue_empty_all
                                                )
                                        }
                                    )
                                }
                            }

                            items(
                                visibleCustomers,
                                key = { "customer-${it.customerId}" }
                            ) { customer ->
                                CustomerDueRow(
                                    customer = customer,
                                    onClick = {
                                        selectedCustomerId = customer.customerId
                                        selectedCustomerTab = 0
                                    },
                                    onCall = {
                                        val phone = customer.phone.filter {
                                            it.isDigit() || it == '+'
                                        }
                                        context.startActivity(
                                            Intent(
                                                Intent.ACTION_DIAL,
                                                Uri.parse("tel:$phone")
                                            )
                                        )
                                    },
                                    onCollect = {
                                        state.dues.firstOrNull {
                                            it.due.customerId == customer.customerId &&
                                                it.outstandingPoisha > 0
                                        }?.let { paymentDueId = it.due.id }
                                    }
                                )
                            }

                            items(
                                visibleSupplierDues,
                                key = { "supplier-${it.due.id}" }
                            ) { item ->
                                SupplierDueRow(
                                    item = item,
                                    onPay = { supplierPaymentDueId = item.due.id },
                                    onEdit = { requestEditSupplierDue(item) }
                                )
                            }

                            state.message?.let { message ->
                                item {
                                    DueMessageCard(
                                        message = message,
                                        onDismiss = viewModel::clearMessage
                                    )
                                }
                            }
                            supplierState.message?.let { message ->
                                item {
                                    DueMessageCard(
                                        message = message,
                                        onDismiss = supplierViewModel::clearMessage
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                CustomerDetailContent(
                    customer = selectedCustomer,
                    customerInfo = selectedCustomerInfo,
                    dues = state.dues.filter {
                        it.due.customerId == selectedCustomer.customerId
                    },
                    selectedTab = selectedCustomerTab,
                    onTabSelect = { selectedCustomerTab = it },
                    onBack = { selectedCustomerId = null },
                    onEdit = { showEditCustomerDialog = true },
                    onNewDue = {
                        selectedForDue = selectedCustomer
                        showDueDialog = true
                    },
                    onCollect = { dueId -> paymentDueId = dueId },
                    onEditDue = { item -> requestEditDue(item) },
                    message = state.message,
                    onDismissMessage = viewModel::clearMessage
                )
            }

            if (state.isSaving || supplierState.isSaving) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        if (selectedCustomer == null && state.businessId != null) {
            FloatingActionButton(
                onClick = {
                    if (listTab == DueListTab.PAYABLE) {
                        showSupplierDialog = true
                    } else {
                        showCustomerDialog = true
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 28.dp)
                    .size(62.dp),
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = stringResource(
                        if (listTab == DueListTab.PAYABLE) {
                            R.string.custdue_add_supplier_due
                        } else {
                            R.string.custdue_add_customer
                        }
                    ),
                    modifier = Modifier.size(30.dp)
                )
            }
        }
    }

    if (showCustomerDialog) {
        AddCustomerDialog(
            onDismiss = { showCustomerDialog = false },
            onSave = { name, phone, address ->
                viewModel.addCustomer(name, phone, address)
                showCustomerDialog = false
            }
        )
    }

    if (showEditCustomerDialog && selectedCustomerInfo != null) {
        EditCustomerDialog(
            customer = selectedCustomerInfo,
            onDismiss = { showEditCustomerDialog = false },
            onSave = { name, phone, address ->
                viewModel.updateCustomer(
                    selectedCustomerInfo.id,
                    name,
                    phone,
                    address
                )
                showEditCustomerDialog = false
            }
        )
    }

    if (showDueDialog) {
        AddCustomerDueDialog(
            customers = state.customers,
            initialCustomer = selectedForDue,
            onDismiss = {
                showDueDialog = false
                selectedForDue = null
            },
            onSave = { customerId, amount, note ->
                viewModel.addCustomerDue(customerId, amount, note)
                showDueDialog = false
                selectedForDue = null
            }
        )
    }

    paymentDueId?.let { dueId ->
        PaymentDialog(
            title = stringResource(R.string.custdue_collect_title),
            amountLabel = stringResource(R.string.custdue_received_amount_label),
            confirmLabel = stringResource(R.string.custdue_save_received),
            onDismiss = { paymentDueId = null },
            onSave = { amount ->
                viewModel.receivePayment(dueId, amount)
                paymentDueId = null
            }
        )
    }

    if (showSupplierDialog) {
        AddSupplierDueDialog(
            onDismiss = { showSupplierDialog = false },
            onSave = { name, amount, note ->
                supplierViewModel.addSupplierDue(name, amount, note)
                showSupplierDialog = false
            }
        )
    }

    supplierPaymentDueId?.let { dueId ->
        PaymentDialog(
            title = stringResource(R.string.supplier_pay_title),
            amountLabel = stringResource(R.string.supplier_pay_amount_label),
            confirmLabel = stringResource(R.string.supplier_save_payment),
            onDismiss = { supplierPaymentDueId = null },
            onSave = { amount ->
                supplierViewModel.paySupplierDue(dueId, amount)
                supplierPaymentDueId = null
            }
        )
    }

    editDueItem?.let { item ->
        EditDueDialog(
            item = item,
            title = stringResource(R.string.custdue_edit_due_title),
            amountLabel = stringResource(R.string.custdue_due_amount_label),
            noteLabel = stringResource(R.string.custdue_note_optional_label),
            paidHint = if (item.due.paidPoisha > 0) {
                stringResource(
                    R.string.custdue_already_received_hint,
                    formatDueMoney(item.due.paidPoisha)
                )
            } else {
                null
            },
            showPartyName = false,
            partyNameLabel = "",
            onDismiss = { editDueItem = null },
            onSave = { _, amount, dueDateMillis, note ->
                viewModel.updateCustomerDue(
                    dueId = item.due.id,
                    amountText = amount,
                    dueDateMillis = dueDateMillis,
                    note = note
                )
                editDueItem = null
            }
        )
    }

    editSupplierDueItem?.let { item ->
        EditDueDialog(
            item = item,
            title = stringResource(R.string.supplier_edit_due_title),
            amountLabel = stringResource(R.string.supplier_amount_label),
            noteLabel = stringResource(R.string.supplier_note_label),
            paidHint = if (item.due.paidPoisha > 0) {
                stringResource(
                    R.string.supplier_already_paid_hint,
                    formatDueMoney(item.due.paidPoisha)
                )
            } else {
                null
            },
            showPartyName = true,
            partyNameLabel = stringResource(R.string.supplier_name_label),
            onDismiss = { editSupplierDueItem = null },
            onSave = { partyName, amount, dueDateMillis, note ->
                supplierViewModel.updateSupplierDue(
                    dueId = item.due.id,
                    supplierName = partyName,
                    amountText = amount,
                    dueDateMillis = dueDateMillis,
                    note = note
                )
                editSupplierDueItem = null
            }
        )
    }

    if (showLinkedToSaleMessage) {
        LinkedToSaleDialog(
            onDismiss = { showLinkedToSaleMessage = false }
        )
    }
}

@Composable
private fun CustomerDueRow(
    customer: CustomerBalance,
    onClick: () -> Unit,
    onCall: () -> Unit,
    onCollect: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DueAvatar(
                name = customer.name,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    customer.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (customer.phone.isNotBlank()) {
                    Text(
                        customer.phone,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    if (customer.outstandingPoisha > 0) {
                        stringResource(
                            R.string.custdue_receivable_label,
                            formatDueMoney(customer.outstandingPoisha)
                        )
                    } else {
                        stringResource(R.string.custdue_settled)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (customer.outstandingPoisha > 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    softWrap = false
                )
            }

            if (customer.phone.isNotBlank()) {
                IconButton(onClick = onCall) {
                    Icon(
                        Icons.Default.Phone,
                        contentDescription = stringResource(
                            R.string.custdue_call,
                            customer.name
                        ),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (customer.outstandingPoisha > 0) {
                Button(
                    onClick = onCollect,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(
                        horizontal = 10.dp,
                        vertical = 8.dp
                    ),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        stringResource(R.string.custdue_collect),
                        fontSize = 13.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
internal fun SupplierDueRow(
    item: DueListItem,
    onPay: () -> Unit,
    onEdit: () -> Unit,
    showTag: Boolean = true
) {
    val outstanding = item.outstandingPoisha.coerceAtLeast(0L)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DueAvatar(
                name = item.due.partyName,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            )

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.due.partyName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    listOfNotNull(
                        if (showTag) {
                            stringResource(R.string.custdue_supplier_tag)
                        } else {
                            null
                        },
                        item.due.note.takeIf { it.isNotBlank() }
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (outstanding > 0) {
                        stringResource(
                            R.string.custdue_payable_label,
                            formatDueMoney(outstanding)
                        )
                    } else {
                        stringResource(R.string.supplier_fully_paid)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (outstanding > 0) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    maxLines = 1,
                    softWrap = false
                )
            }

            IconButton(onClick = onEdit) {
                Icon(
                    Icons.Default.Edit,
                    contentDescription = stringResource(
                        R.string.custdue_edit
                    ),
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            if (outstanding > 0) {
                Button(
                    onClick = onPay,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(
                        horizontal = 10.dp,
                        vertical = 8.dp
                    ),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(
                        stringResource(R.string.custdue_pay),
                        fontSize = 13.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomerDetailContent(
    customer: CustomerBalance,
    customerInfo: Customer?,
    dues: List<DueListItem>,
    selectedTab: Int,
    onTabSelect: (Int) -> Unit,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onNewDue: () -> Unit,
    onCollect: (Long) -> Unit,
    onEditDue: (DueListItem) -> Unit,
    message: UiMessage?,
    onDismissMessage: () -> Unit
) {
    val context = LocalContext.current
    val customerPhone = customerInfo?.phone
        ?.takeIf { it.isNotBlank() }
        ?: customer.phone
    val firstOpenDue = dues.firstOrNull { it.outstandingPoisha > 0 }
    val whatsappMessage = stringResource(
        R.string.custdue_whatsapp_message,
        customer.name,
        formatDueMoney(customer.outstandingPoisha)
    )

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(AmarHisabColors.Green900, AmarHisabColors.Green700)
                    )
                )
                .statusBarsPadding()
        ) {
            Column(
                modifier = Modifier.padding(
                    start = 8.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 18.dp
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(
                                R.string.custdue_back_to_list
                            ),
                            tint = Color.White
                        )
                    }
                    Text(
                        stringResource(R.string.custdue_detail_title),
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onEdit) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.custdue_edit),
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Row(
                    modifier = Modifier.padding(start = 8.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DueAvatar(
                        name = customer.name,
                        containerColor = Color.White.copy(alpha = 0.18f),
                        contentColor = Color.White,
                        size = 58
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            customer.name,
                            color = Color.White,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (customerPhone.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Phone,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    customerPhone,
                                    color = Color.White.copy(alpha = 0.92f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        customerInfo?.address
                            ?.takeIf { it.isNotBlank() }
                            ?.let { address ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        address,
                                        color = Color.White.copy(alpha = 0.92f),
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DueSummaryCard(
                    title = stringResource(R.string.custdue_total_due),
                    amountPoisha = customer.totalDuePoisha,
                    icon = Icons.Default.Payments,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                DueSummaryCard(
                    title = stringResource(R.string.custdue_total_received),
                    amountPoisha = customer.totalReceivedPoisha,
                    icon = Icons.Default.CheckCircle,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.custdue_current_receivable),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        formatDueMoney(customer.outstandingPoisha),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onNewDue,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(
                        horizontal = 8.dp,
                        vertical = 8.dp
                    ),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        stringResource(R.string.custdue_new_due),
                        fontSize = 14.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                OutlinedButton(
                    onClick = { firstOpenDue?.let { onCollect(it.due.id) } },
                    enabled = firstOpenDue != null,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(
                        horizontal = 8.dp,
                        vertical = 8.dp
                    )
                ) {
                    Icon(
                        Icons.Default.Handshake,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        stringResource(R.string.custdue_collect_money),
                        fontSize = 14.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            DueTabRow(
                labels = listOf(
                    stringResource(R.string.custdue_tab_history),
                    stringResource(R.string.custdue_tab_summary),
                    stringResource(R.string.custdue_tab_info)
                ),
                selectedIndex = selectedTab,
                onSelect = onTabSelect,
                fontSize = 13
            )

            when (selectedTab) {
                0 -> {
                    if (dues.isEmpty()) {
                        EmptyDueCard(stringResource(R.string.custdue_no_history))
                    } else {
                        dues.forEach { item ->
                            CustomerDueHistoryCard(
                                item = item,
                                onReceive = { onCollect(item.due.id) },
                                onEdit = { onEditDue(item) }
                            )
                        }
                    }
                }

                1 -> CustomerSummaryTab(customer = customer, dues = dues)

                else -> {
                    Text(
                        stringResource(R.string.custdue_info_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    CustomerInfoItem(
                        icon = Icons.Default.Person,
                        title = stringResource(R.string.custdue_customer_name),
                        value = customerInfo?.name
                            ?.takeIf { it.isNotBlank() }
                            ?: customer.name
                    )
                    CustomerInfoItem(
                        icon = Icons.Default.Phone,
                        title = stringResource(R.string.custdue_phone),
                        value = customerPhone.ifBlank {
                            stringResource(R.string.custdue_no_phone)
                        }
                    )
                    CustomerInfoItem(
                        icon = Icons.Default.LocationOn,
                        title = stringResource(R.string.custdue_address),
                        value = customerInfo?.address
                            ?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.custdue_no_address)
                    )
                    CustomerInfoItem(
                        icon = Icons.Default.Notes,
                        title = stringResource(R.string.custdue_notes),
                        value = customerInfo?.notes
                            ?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.custdue_no_notes)
                    )

                    OutlinedButton(
                        onClick = {
                            val phone = customerPhone.filter { it.isDigit() }
                            val normalizedPhone = when {
                                phone.startsWith("880") -> phone
                                phone.startsWith("0") -> "88$phone"
                                else -> "880$phone"
                            }
                            val url = "https://wa.me/$normalizedPhone" +
                                "?text=${Uri.encode(whatsappMessage)}"
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            )
                        },
                        enabled = customerPhone.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(
                            Icons.Default.Chat,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.custdue_whatsapp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val phone = customerPhone.filter {
                                it.isDigit() || it == '+'
                            }
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_DIAL,
                                    Uri.parse("tel:$phone")
                                )
                            )
                        },
                        enabled = customerPhone.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(
                            Icons.Default.Phone,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.custdue_call_customer),
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Button(
                        onClick = onEdit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.custdue_edit_customer_info),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            message?.let {
                DueMessageCard(message = it, onDismiss = onDismissMessage)
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun CustomerSummaryTab(
    customer: CustomerBalance,
    dues: List<DueListItem>
) {
    val openCount = dues.count { it.outstandingPoisha > 0 }
    val paidCount = dues.count { it.outstandingPoisha <= 0 }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.custdue_summary_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DueSummaryCard(
                title = stringResource(R.string.custdue_total_due),
                amountPoisha = customer.totalDuePoisha,
                icon = Icons.Default.Payments,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            DueSummaryCard(
                title = stringResource(R.string.custdue_total_received),
                amountPoisha = customer.totalReceivedPoisha,
                icon = Icons.Default.CheckCircle,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f)
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer
            )
        ) {
            Column(Modifier.padding(18.dp)) {
                Text(
                    stringResource(R.string.custdue_current_receivable),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    formatDueMoney(customer.outstandingPoisha),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DueCountCard(
                title = stringResource(R.string.custdue_open_dues),
                count = openCount,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f)
            )
            DueCountCard(
                title = stringResource(R.string.custdue_paid_dues),
                count = paidCount,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
                    .copy(alpha = 0.65f)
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
                    stringResource(R.string.custdue_total_due_transactions),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    stringResource(
                        R.string.custdue_count_items,
                        formatDueCount(dues.size)
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun DueCountCard(
    title: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(
                    R.string.custdue_count_items,
                    formatDueCount(count)
                ),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun CustomerInfoItem(
    icon: ImageVector,
    title: String,
    value: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
                .copy(alpha = 0.55f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .padding(11.dp)
                        .size(22.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun CustomerDueHistoryCard(
    item: DueListItem,
    onReceive: () -> Unit,
    onEdit: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.width(96.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier.padding(
                            horizontal = 5.dp,
                            vertical = 12.dp
                        ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            formatDueDate(item.due.issueDate),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            formatDueTime(item.due.issueDate),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    DueAmountRow(
                        label = stringResource(R.string.custdue_due_amount),
                        amountPoisha = item.due.principalPoisha,
                        bold = true
                    )
                    Spacer(Modifier.height(8.dp))
                    DueAmountRow(
                        label = stringResource(R.string.custdue_paid_amount),
                        amountPoisha = item.due.paidPoisha,
                        bold = false
                    )
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(30.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = 10.dp,
                                vertical = 8.dp
                            ),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(R.string.custdue_remaining),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                formatDueMoney(item.outstandingPoisha),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            item.due.dueDate?.let { dueDate ->
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(
                            R.string.custdue_due_date_label,
                            formatDueDate(dueDate)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (item.due.note.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    stringResource(R.string.custdue_note_label, item.due.note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.outstandingPoisha > 0) {
                    OutlinedButton(
                        onClick = onReceive,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(30.dp),
                        contentPadding = PaddingValues(
                            horizontal = 8.dp,
                            vertical = 8.dp
                        )
                    ) {
                        Icon(
                            Icons.Default.Payments,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.custdue_collect_this),
                            fontSize = 14.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.custdue_fully_collected),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2
                        )
                    }
                }

                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(30.dp),
                    contentPadding = PaddingValues(
                        horizontal = 12.dp,
                        vertical = 8.dp
                    )
                ) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        stringResource(R.string.custdue_edit),
                        fontSize = 14.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun DueAmountRow(
    label: String,
    amountPoisha: Long,
    bold: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            formatDueMoney(amountPoisha),
            style = if (bold) {
                MaterialTheme.typography.titleMedium
            } else {
                MaterialTheme.typography.bodyMedium
            },
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            softWrap = false
        )
    }
}

// ---------- Shared due-screen components (also used by SupplierDueScreen) ----------

@Composable
internal fun DueTopBar(
    title: String,
    subtitle: String,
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
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 16.dp, top = 10.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun DueSummaryCard(
    title: String,
    amountPoisha: Long,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    title,
                    fontSize = 13.sp,
                    color = contentColor,
                    maxLines = 2
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                formatDueMoney(amountPoisha),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
internal fun DueTabRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    fontSize: Int = 14
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable(role = Role.Tab) { onSelect(index) },
                shape = RoundedCornerShape(50),
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = if (selected) {
                    null
                } else {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        fontSize = fontSize.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
internal fun DueSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = {
            Text(hint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        leadingIcon = {
            Icon(
                Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(
                            R.string.custdue_search_clear
                        )
                    )
                }
            }
        } else {
            null
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface
        )
    )
}

@Composable
internal fun DueAvatar(
    name: String,
    containerColor: Color,
    contentColor: Color,
    size: Int = 48
) {
    Surface(
        modifier = Modifier.size(size.dp),
        shape = CircleShape,
        color = containerColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                name.trim().firstOrNull()?.toString() ?: "?",
                color = contentColor,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
internal fun EmptyDueCard(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Default.People,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                message,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

@Composable
internal fun DueMessageCard(
    message: UiMessage,
    onDismiss: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (message.isSuccess) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.errorContainer
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(message.textRes),
                color = if (message.isSuccess) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onErrorContainer
                },
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.custdue_ok))
            }
        }
    }
}

internal fun formatDueMoney(poisha: Long): String =
    Money.formatWithSymbol(poisha, Locale.getDefault())

internal fun formatDueCount(count: Int): String =
    NumberFormat.getIntegerInstance(Locale.getDefault()).format(count)

internal fun formatDueDate(millis: Long): String =
    SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(millis))

private fun formatDueTime(millis: Long): String =
    SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(millis))

// ---------- Dialogs ----------

@Composable
private fun EditCustomerDialog(
    customer: Customer,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by remember(customer.id) { mutableStateOf(customer.name) }
    var phone by remember(customer.id) { mutableStateOf(customer.phone) }
    var address by remember(customer.id) { mutableStateOf(customer.address) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.custdue_edit_customer_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.custdue_customer_name)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(stringResource(R.string.custdue_phone)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone
                    )
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(stringResource(R.string.custdue_address)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, phone, address) },
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(R.string.custdue_update))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.custdue_cancel))
            }
        }
    )
}

@Composable
private fun AddCustomerDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.custdue_add_customer_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.custdue_customer_name)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(stringResource(R.string.custdue_phone)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone
                    )
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = {
                        Text(stringResource(R.string.custdue_address_optional))
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, phone, address) },
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(R.string.custdue_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.custdue_cancel))
            }
        }
    )
}

@Composable
private fun AddCustomerDueDialog(
    customers: List<CustomerBalance>,
    initialCustomer: CustomerBalance?,
    onDismiss: () -> Unit,
    onSave: (Long, String, String) -> Unit
) {
    var selected by remember { mutableStateOf(initialCustomer) }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.custdue_add_due_title)) },
        text = {
            Column {
                Box {
                    OutlinedButton(
                        onClick = { expanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            selected?.name
                                ?: stringResource(R.string.custdue_select_customer),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        customers.forEach { customer ->
                            DropdownMenuItem(
                                text = { Text(customer.name) },
                                onClick = {
                                    selected = customer
                                    expanded = false
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = {
                        Text(stringResource(R.string.custdue_due_amount_label))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal
                    )
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = {
                        Text(stringResource(R.string.custdue_note_optional_label))
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    selected?.let { onSave(it.customerId, amount, note) }
                },
                enabled = selected != null && amount.isNotBlank()
            ) {
                Text(stringResource(R.string.custdue_save_due))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.custdue_cancel))
            }
        }
    )
}

@Composable
internal fun PaymentDialog(
    title: String,
    amountLabel: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var amount by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text(amountLabel) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal
                )
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(amount) },
                enabled = amount.isNotBlank()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.custdue_cancel))
            }
        }
    )
}

@Composable
internal fun AddSupplierDueDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.supplier_add_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.supplier_name_label)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = {
                        Text(stringResource(R.string.supplier_amount_label))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal
                    )
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.supplier_note_label)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && amount.isNotBlank(),
                onClick = { onSave(name, amount, note) }
            ) {
                Text(stringResource(R.string.custdue_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.custdue_cancel))
            }
        }
    )
}

/**
 * Edit dialog for one due-history entry: amount, optional due date and note
 * (plus the supplier name for supplier dues). Saving goes through
 * DueRepository.updateDue in the ViewModels; a due linked to a sale never
 * reaches this dialog.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditDueDialog(
    item: DueListItem,
    title: String,
    amountLabel: String,
    noteLabel: String,
    paidHint: String?,
    showPartyName: Boolean,
    partyNameLabel: String,
    onDismiss: () -> Unit,
    onSave: (String, String, Long?, String) -> Unit
) {
    var partyName by remember(item.due.id) {
        mutableStateOf(item.due.partyName)
    }
    var amount by remember(item.due.id) {
        mutableStateOf(
            Money.toBigDecimal(item.due.principalPoisha)
                .stripTrailingZeros()
                .toPlainString()
        )
    }
    var note by remember(item.due.id) { mutableStateOf(item.due.note) }
    var dueDateMillis by remember(item.due.id) {
        mutableStateOf(item.due.dueDate)
    }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (showPartyName) {
                    OutlinedTextField(
                        value = partyName,
                        onValueChange = { partyName = it },
                        label = { Text(partyNameLabel) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text(amountLabel) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal
                    )
                )
                paidHint?.let { hint ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.custdue_due_date_optional),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(
                            horizontal = 10.dp,
                            vertical = 10.dp
                        )
                    ) {
                        Icon(
                            Icons.Default.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            dueDateMillis?.let { formatDueDate(it) }
                                ?: stringResource(
                                    R.string.custdue_no_due_date
                                ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    if (dueDateMillis != null) {
                        IconButton(onClick = { dueDateMillis = null }) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = stringResource(
                                    R.string.custdue_clear_due_date
                                )
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(noteLabel) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(partyName, amount, dueDateMillis, note)
                },
                enabled = amount.isNotBlank() &&
                    (!showPartyName || partyName.isNotBlank())
            ) {
                Text(stringResource(R.string.custdue_update))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.custdue_cancel))
            }
        }
    )

    if (showDatePicker) {
        // The Material date picker works in UTC midnights; the due date is
        // stored as local start-of-day, like the sale credit due date.
        val zone = ZoneId.systemDefault()
        val initialPickerMillis = dueDateMillis?.let { millis ->
            Instant.ofEpochMilli(millis)
                .atZone(zone)
                .toLocalDate()
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialPickerMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dueDateMillis = datePickerState.selectedDateMillis
                            ?.let { pickerMillis ->
                                Instant.ofEpochMilli(pickerMillis)
                                    .atZone(ZoneOffset.UTC)
                                    .toLocalDate()
                                    .atStartOfDay(zone)
                                    .toInstant()
                                    .toEpochMilli()
                            }
                        showDatePicker = false
                    }
                ) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
internal fun LinkedToSaleDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.custdue_cannot_edit_title)) },
        text = {
            Text(stringResource(R.string.custdue_linked_to_sale_message))
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(stringResource(R.string.custdue_ok))
            }
        }
    )
}
