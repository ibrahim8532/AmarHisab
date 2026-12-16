package com.amarhisab.app.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.amarhisab.app.data.database.DueListItem
import com.amarhisab.app.data.models.Customer
import com.amarhisab.app.data.models.CustomerBalance
import com.amarhisab.app.viewmodels.CustomerDueViewModel
import java.math.BigDecimal
import java.math.RoundingMode
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext

@Composable
fun CustomerDueScreen(
    viewModel: CustomerDueViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var searchText by remember { mutableStateOf("") }
    var selectedCustomerId by remember { mutableStateOf<Long?>(null) }
    var showCustomerDialog by remember { mutableStateOf(false) }
    var showEditCustomerDialog by remember { mutableStateOf(false) }
    var selectedCustomerTab by remember { mutableStateOf(0) }
    var showDueDialog by remember { mutableStateOf(false) }
    var selectedForDue by remember { mutableStateOf<CustomerBalance?>(null) }
    var paymentDueId by remember { mutableStateOf<Long?>(null) }

    val selectedCustomer = state.customers.firstOrNull {
        it.customerId == selectedCustomerId
    }

    val selectedCustomerInfo = state.customerDetails.firstOrNull {
        it.id == selectedCustomerId
    }

    val filteredCustomers = state.customers.filter {
        it.name.contains(searchText, ignoreCase = true) ||
            it.phone.contains(searchText, ignoreCase = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        if (selectedCustomer == null) {
            CustomerListHeader(onBack)

            Column(Modifier.padding(horizontal = 18.dp)) {
                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ListSummaryCard(
                        title = "মোট কাস্টমার",
                        value = state.customers.size.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    ListSummaryCard(
                        title = "মোট পাওনা",
                        value = formatTaka(state.totalOutstandingPoisha),
                        modifier = Modifier.weight(1f),
                        highlight = true
                    )
                }

                Spacer(Modifier.height(16.dp))

                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("নাম বা মোবাইল দিয়ে খুঁজুন") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(Modifier.height(12.dp))

                Button(
                    onClick = { showCustomerDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        "+ নতুন কাস্টমার যোগ করুন",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                Spacer(Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "সব কাস্টমার",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        "${filteredCustomers.size} জন",
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(Modifier.height(10.dp))

                when {
                    state.isLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(35.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    state.businessId == null -> {
                        EmptyCustomerMessage("আগে একটি ব্যবসা তৈরি করুন।")
                    }

                    filteredCustomers.isEmpty() -> {
                        EmptyCustomerMessage(
                            if (state.customers.isEmpty())
                                "এখনো কোনো কাস্টমার যোগ করা হয়নি।"
                            else
                                "এই নামে কোনো কাস্টমার পাওয়া যায়নি।"
                        )
                    }

                    else -> {
                        filteredCustomers.forEach { customer ->
                            CustomerListCard(
                                customer = customer,
                                onClick = {
                                    selectedCustomerId = customer.customerId
                                    selectedCustomerTab = 0
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))
            }
        } else {
            CustomerDetailsHeader(
                customer = selectedCustomer,
                customerInfo = selectedCustomerInfo,
                onBack = { selectedCustomerId = null },
                onEdit = { showEditCustomerDialog = true }
            )

            Column(Modifier.padding(horizontal = 18.dp)) {
                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailSummaryCard(
                        "মোট বাকি",
                        formatTaka(selectedCustomer.totalDuePoisha),
                        Modifier.weight(1f)
                    )
                    DetailSummaryCard(
                        "মোট জমা",
                        formatTaka(selectedCustomer.totalReceivedPoisha),
                        Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(10.dp))

                OutstandingSummaryCard(selectedCustomer.outstandingPoisha)

                Spacer(Modifier.height(16.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            selectedForDue = selectedCustomer
                            showDueDialog = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 54.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("+ নতুন বাকি")
                    }

                    OutlinedButton(
                        onClick = {
                            state.dues.firstOrNull {
                                it.due.customerId == selectedCustomer.customerId &&
                                    it.outstandingPoisha > 0
                            }?.let {
                                paymentDueId = it.due.id
                            }
                        },
                        enabled = state.dues.any {
                            it.due.customerId == selectedCustomer.customerId &&
                                it.outstandingPoisha > 0
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 54.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("টাকা আদায়")
                    }
                }

                Spacer(Modifier.height(20.dp))

                TabRow(selectedTabIndex = selectedCustomerTab) {
                    listOf(
                        "লেনদেনের ইতিহাস",
                        "সারসংক্ষেপ",
                        "কাস্টমার তথ্য"
                    ).forEachIndexed { index, title ->
                        Tab(
                            selected = selectedCustomerTab == index,
                            onClick = { selectedCustomerTab = index },
                            text = {
                                Text(title, maxLines = 1)
                            }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                when (selectedCustomerTab) {
                    0 -> {
                        val customerDues = state.dues.filter {
                            it.due.customerId == selectedCustomer.customerId
                        }

                        if (customerDues.isEmpty()) {
                            EmptyCustomerMessage(
                                "এই কাস্টমারের কোনো বাকি লেনদেন নেই।"
                            )
                        } else {
                            customerDues.forEach { item ->
                                CustomerDueHistoryCard(
                                    item = item,
                                    onReceive = {
                                        paymentDueId = item.due.id
                                    }
                                )
                            }
                        }
                    }


                )
                Spacer(Modifier.height(6.dp))
                Text(
                    formatTaka(selectedCustomer.outstandingPoisha),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.headlineMedium
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text("চলমান বাকি")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "$openCount টি",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text("পরিশোধ সম্পন্ন")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "$paidCount টি",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        DetailInformationCard(
            "মোট বাকি লেনদেন",
            "${customerDues.size} টি"
        )
    }
}

2 -> {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "কাস্টমারের ব্যক্তিগত তথ্য",
            style = MaterialTheme.typography.titleLarge
        )

        CustomerInfoItem(
            icon = "♙",
            title = "কাস্টমারের নাম",
            value = selectedCustomerInfo?.name
                ?.takeIf { it.isNotBlank() }
                ?: selectedCustomer.name
        )

        CustomerInfoItem(
            icon = "☎",
            title = "মোবাইল নম্বর",
            value = selectedCustomerInfo?.phone
                ?.takeIf { it.isNotBlank() }
                ?: "নম্বর দেওয়া হয়নি"
        )

        val customerPhone = selectedCustomerInfo?.phone
            ?.takeIf { it.isNotBlank() }
            .orEmpty()

        val dialablePhone = customerPhone.filter {
            it.isDigit() || it == '+'
        }

        val whatsappPhone = normalizeWhatsAppPhone(customerPhone)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    context.startActivity(
                        Intent(
                            Intent.ACTION_DIAL,
                            Uri.parse("tel:$dialablePhone")
                        )
                    )
                },
                enabled = dialablePhone.isNotBlank(),
                modifier = Modifier.weight(1f)
            ) {
                Text("☎ ফোন কল")
            }

            Button(
                onClick = {
                    context.startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://wa.me/$whatsappPhone")
                        )
                    )
                },
                enabled = whatsappPhone.isNotBlank(),
                modifier = Modifier.weight(1f)
            ) {
                Text("WhatsApp")
            }
        }

        CustomerInfoItem(
            icon = "⌖",
            title = "ঠিকানা",
            value = selectedCustomerInfo?.address
                ?.takeIf { it.isNotBlank() }
                ?: "ঠিকানা দেওয়া হয়নি"
        )

        CustomerInfoItem(
            icon = "☷",
            title = "অতিরিক্ত তথ্য",
            value = selectedCustomerInfo?.notes
                ?.takeIf { it.isNotBlank() }
                ?: "কোনো অতিরিক্ত তথ্য নেই"
        )

        Button(
            onClick = {
                showEditCustomerDialog = true
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(
                "✎  কাস্টমারের তথ্য সম্পাদনা",
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}
}

                Spacer(Modifier.height(18.dp))
            }
        }

        if (state.isSaving) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth()
            )
        }

        state.message?.let { message ->
            Column(Modifier.padding(16.dp)) {
                Text(
                    message,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(onClick = viewModel::clearMessage) {
                    Text("ঠিক আছে")
                }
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
            onDismiss = {
                showEditCustomerDialog = false
            },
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
            onDismiss = { paymentDueId = null },
            onSave = { amount ->
                viewModel.receivePayment(dueId, amount)
                paymentDueId = null
            }
        )
    }
}

@Composable
private fun CustomerListHeader(onBack: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp)) {
            OutlinedButton(
                onClick = onBack,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("← ফিরে যান")
            }

            Spacer(Modifier.height(12.dp))

            Text(
                "কাস্টমার ম্যানেজমেন্ট",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onPrimary
            )

            Text(
                "আপনার সব কাস্টমারের হিসাব এক জায়গায়",
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun CustomerDetailsHeader(
    customer: CustomerBalance,
    customerInfo: Customer?,
    onBack: () -> Unit,
    onEdit: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onBack,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("← কাস্টমার তালিকায় ফিরুন")
                }

                TextButton(onClick = onEdit) {
                    Text(
                        "✎ সম্পাদনা",
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)
                ) {
                    Text(
                        customer.name.take(1),
                        modifier = Modifier.padding(
                            horizontal = 18.dp,
                            vertical = 12.dp
                        ),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }

                Spacer(Modifier.width(14.dp))

                Column {
                    Text(
                        customer.name,
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )

                    if (customer.phone.isNotBlank()) {
                        Text(
                            "☎ ${customer.phone}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }

                    customerInfo?.address
                        ?.takeIf { it.isNotBlank() }
                        ?.let {
                            Text(
                                "⌖ $it",
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                            )
                        }
                }
            }

            Spacer(Modifier.height(8.dp))

            Text(
                "কাস্টমার হিসাব",
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun DetailInformationCard(title: String, value: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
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
                title,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(12.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
private fun CustomerInfoItem(
    icon: String,
    title: String,
    value: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(
                alpha = 0.55f
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    icon,
                    modifier = Modifier.padding(
                        horizontal = 14.dp,
                        vertical = 12.dp
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleLarge
                )
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(5.dp))

                Text(
                    value,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun ListSummaryCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlight)
                MaterialTheme.colorScheme.errorContainer
            else
                MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                color = if (highlight)
                    MaterialTheme.colorScheme.error
                else
                    MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun CustomerListCard(
    customer: CustomerBalance,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        customer.name.take(1),
                        modifier = Modifier.padding(
                            horizontal = 15.dp,
                            vertical = 9.dp
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(Modifier.weight(1f)) {
                    Text(
                        customer.name,
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (customer.phone.isNotBlank()) {
                        Text(
                            customer.phone,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    "দেখুন →",
                    color = MaterialTheme.colorScheme.primary
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        "মোট বাকি",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(formatTaka(customer.totalDuePoisha))
                }

                Column {
                    Text(
                        "মোট জমা",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(formatTaka(customer.totalReceivedPoisha))
                }
            }

            Spacer(Modifier.height(10.dp))

            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "বর্তমান পাওনা",
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        formatTaka(customer.outstandingPoisha),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailSummaryCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
private fun OutstandingSummaryCard(amount: Long) {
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
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "বর্তমান পাওনা",
                color = MaterialTheme.colorScheme.error
            )
            Text(
                formatTaka(amount),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun CustomerDueHistoryCard(
    item: DueListItem,
    onReceive: () -> Unit
) {
    val dateText = java.text.SimpleDateFormat(
        "dd MMM yyyy",
        java.util.Locale("bn", "BD")
    ).format(java.util.Date(item.due.issueDate))

    val timeText = java.text.SimpleDateFormat(
        "hh:mm a",
        java.util.Locale("bn", "BD")
    ).format(java.util.Date(item.due.issueDate))

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        ),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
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
                    modifier = Modifier.width(92.dp),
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
                        Text(
                            "▣",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.titleMedium
                        )

                        Spacer(Modifier.height(5.dp))

                        Text(
                            dateText,
                            style = MaterialTheme.typography.labelMedium
                        )

                        Text(
                            timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "বাকির পরিমাণ",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )

                        Text(
                            formatTaka(item.due.principalPoisha),
                            style = MaterialTheme.typography.titleMedium,
                            softWrap = false
                        )
                    }

                    Spacer(Modifier.height(9.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "জমা",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )

                        Text(
                            formatTaka(item.due.paidPoisha),
                            style = MaterialTheme.typography.bodyMedium,
                            softWrap = false
                        )
                    }

                    Spacer(Modifier.height(9.dp))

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
                                "বাকি আছে",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )

                            Text(
                                formatTaka(item.outstandingPoisha),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.titleSmall,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            if (item.due.note.isNotBlank()) {
                Spacer(Modifier.height(10.dp))

                Text(
                    "বিবরণ: ${item.due.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (item.outstandingPoisha > 0) {
                Spacer(Modifier.height(12.dp))

                OutlinedButton(
                    onClick = onReceive,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(30.dp)
                ) {
                    Text("৳ টাকা আদায় করুন")
                }
            } else {
                Spacer(Modifier.height(10.dp))

                Text(
                    "✓ সম্পূর্ণ টাকা আদায় হয়েছে",
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
    }
}

                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )

                        Text(
                            formatTaka(item.due.paidPoisha),
                            style = MaterialTheme.typography.bodyMedium,
                            softWrap = false
                        )
                    }

                    Spacer(Modifier.height(9.dp))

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
                                "বাকি আছে",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )

                            Text(
                                formatTaka(item.outstandingPoisha),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.titleSmall,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            if (item.due.note.isNotBlank()) {
                Spacer(Modifier.height(10.dp))

                Text(
                    "বিবরণ: ${item.due.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (item.outstandingPoisha > 0) {
                Spacer(Modifier.height(12.dp))

                OutlinedButton(
                    onClick = onReceive,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(30.dp)
                ) {
                    Text("৳ টাকা আদায় করুন")
                }
            } else {
                Spacer(Modifier.height(10.dp))

                Text(
                    "✓ সম্পূর্ণ টাকা আদায় হয়েছে",
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
    }
}

@Composable
private fun EmptyCustomerMessage(message: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Text(
            message,
            modifier = Modifier.padding(20.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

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
        title = { Text("কাস্টমারের তথ্য সম্পাদনা") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("কাস্টমারের নাম") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("মোবাইল নম্বর") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("ঠিকানা") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, phone, address) },
                enabled = name.isNotBlank()
            ) {
                Text("আপডেট")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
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
        title = { Text("নতুন কাস্টমার") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("কাস্টমারের নাম") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("মোবাইল নম্বর") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("ঠিকানা (ঐচ্ছিক)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, phone, address) },
                enabled = name.isNotBlank()
            ) {
                Text("সংরক্ষণ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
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
        title = { Text("কাস্টমারের বাকি যোগ করুন") },
        text = {
            Column {
                Box {
                    OutlinedButton(
                        onClick = { expanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(selected?.name ?: "কাস্টমার নির্বাচন করুন")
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
                    label = { Text("বাকির পরিমাণ (৳)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("বিবরণ (ঐচ্ছিক)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    selected?.let {
                        onSave(it.customerId, amount, note)
                    }
                },
                enabled = selected != null && amount.isNotBlank()
            ) {
                Text("বাকি সংরক্ষণ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
            }
        }
    )
}

@Composable
private fun PaymentDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var amount by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("টাকা আদায়") },
        text = {
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("জমার পরিমাণ (৳)") },
                singleLine = true
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(amount) },
                enabled = amount.isNotBlank()
            ) {
                Text("জমা সংরক্ষণ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
            }
        }
    )
}

private fun normalizeWhatsAppPhone(phone: String): String {
    var digits = phone
        .mapNotNull { it.digitToIntOrNull()?.toString() }
        .joinToString("")

    if (digits.startsWith("00")) {
        digits = digits.removePrefix("00")
    }

    return when {
        digits.startsWith("880") -> digits
        digits.startsWith("0") -> "88$digits"
        digits.startsWith("1") && digits.length == 10 -> "880$digits"
        else -> digits
    }
}

private fun formatTaka(poisha: Long): String {
    return "৳ " + BigDecimal.valueOf(poisha)
        .movePointLeft(2)
        .setScale(2, RoundingMode.HALF_UP)
        .toPlainString()
}

private fun formatDate(millis: Long): String {
    return java.text.SimpleDateFormat(
        "dd-MM-yyyy, hh:mm a",
        java.util.Locale("bn", "BD")
    ).format(java.util.Date(millis))
}