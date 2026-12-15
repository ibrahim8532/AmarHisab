
package com.amarhisab.app.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.amarhisab.app.data.models.CustomerBalance
import com.amarhisab.app.viewmodels.CustomerDueViewModel
import java.math.BigDecimal
import java.math.RoundingMode

@Composable
fun CustomerDueScreen(
    viewModel: CustomerDueViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    var searchText by remember { mutableStateOf("") }
    var selectedCustomerId by remember { mutableStateOf<Long?>(null) }
    var showCustomerDialog by remember { mutableStateOf(false) }
    var showDueDialog by remember { mutableStateOf(false) }
    var selectedForDue by remember { mutableStateOf<CustomerBalance?>(null) }
    var paymentDueId by remember { mutableStateOf<Long?>(null) }

    val selectedCustomer = state.customers.firstOrNull {
        it.customerId == selectedCustomerId
    }

    val filteredCustomers = state.customers.filter {
        it.name.contains(searchText, ignoreCase = true) ||
            it.phone.contains(searchText, ignoreCase = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        OutlinedButton(onClick = {
            if (selectedCustomerId != null) {
                selectedCustomerId = null
            } else {
                onBack()
            }
        }) {
            Text("← ফিরে যান")
        }

        Spacer(Modifier.height(16.dp))

        if (selectedCustomer == null) {
            Text(
                "কাস্টমার তালিকা",
                style = MaterialTheme.typography.headlineMedium
            )

            Spacer(Modifier.height(14.dp))

            when {
                state.isLoading -> {
                    CircularProgressIndicator()
                    Text("কাস্টমারের হিসাব লোড হচ্ছে...")
                }

                state.businessId == null -> {
                    Text("আগে একটি ব্যবসা তৈরি করুন।")
                }

                else -> {
                    SummaryCard(
                        "মোট কাস্টমার",
                        state.customers.size.toString()
                    )
                    SummaryCard(
                        "মোট পাওনা",
                        formatTaka(state.totalOutstandingPoisha)
                    )

                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = searchText,
                        onValueChange = { searchText = it },
                        label = { Text("নাম বা মোবাইল দিয়ে খুঁজুন") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Spacer(Modifier.height(10.dp))

                    Button(
                        onClick = { showCustomerDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("+ নতুন কাস্টমার যোগ করুন")
                    }

                    Spacer(Modifier.height(16.dp))

                    if (filteredCustomers.isEmpty()) {
                        Text(
                            if (state.customers.isEmpty())
                                "এখনো কোনো কাস্টমার যোগ করা হয়নি।"
                            else
                                "কোনো কাস্টমার পাওয়া যায়নি।"
                        )
                    } else {
                        filteredCustomers.forEach { customer ->
                            CustomerListCard(
                                customer = customer,
                                onClick = {
                                    selectedCustomerId = customer.customerId
                                }
                            )
                        }
                    }
                }
            }
        } else {
            CustomerDetailsContent(
                customer = selectedCustomer,
                dues = state.dues.filter {
                    it.due.customerId == selectedCustomer.customerId
                },
                onAddDue = {
                    selectedForDue = selectedCustomer
                    showDueDialog = true
                },
                onReceive = { dueId ->
                    paymentDueId = dueId
                }
            )
        }

        if (state.isSaving) {
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth()
            )
        }

        state.message?.let { message ->
            Spacer(Modifier.height(12.dp))
            Text(
                message,
                color = MaterialTheme.colorScheme.primary
            )
            TextButton(onClick = viewModel::clearMessage) {
                Text("ঠিক আছে")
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
private fun CustomerListCard(
    customer: CustomerBalance,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                customer.name,
                style = MaterialTheme.typography.titleLarge
            )

            if (customer.phone.isNotBlank()) {
                Text("মোবাইল: ${customer.phone}")
            }

            Spacer(Modifier.height(8.dp))

            Text("মোট বাকি: ${formatTaka(customer.totalDuePoisha)}")
            Text("জমা: ${formatTaka(customer.totalReceivedPoisha)}")

            Text(
                "বর্তমান পাওনা: ${formatTaka(customer.outstandingPoisha)}",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.titleMedium
            )

            Spacer(Modifier.height(6.dp))

            Text(
                "বিস্তারিত দেখতে চাপ দিন →",
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun CustomerDetailsContent(
    customer: CustomerBalance,
    dues: List<com.amarhisab.app.data.database.DueListItem>,
    onAddDue: () -> Unit,
    onReceive: (Long) -> Unit
) {
    Text(
        customer.name,
        style = MaterialTheme.typography.headlineMedium
    )

    if (customer.phone.isNotBlank()) {
        Text("মোবাইল: ${customer.phone}")
    }

    Spacer(Modifier.height(16.dp))

    SummaryCard("মোট বাকি", formatTaka(customer.totalDuePoisha))
    SummaryCard("মোট জমা", formatTaka(customer.totalReceivedPoisha))
    SummaryCard("বর্তমান পাওনা", formatTaka(customer.outstandingPoisha))

    Spacer(Modifier.height(14.dp))

    Button(
        onClick = onAddDue,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("+ নতুন বাকি যোগ করুন")
    }

    Spacer(Modifier.height(18.dp))

    Text(
        "বাকি লেনদেনের ইতিহাস",
        style = MaterialTheme.typography.titleLarge
    )

    Spacer(Modifier.height(8.dp))

    if (dues.isEmpty()) {
        Text("এই কাস্টমারের কোনো বাকি লেনদেন নেই।")
    } else {
        dues.forEach { item ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "বাকির পরিমাণ: ${formatTaka(item.due.principalPoisha)}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text("জমা: ${formatTaka(item.due.paidPoisha)}")
                    Text(
                        "বাকি আছে: ${formatTaka(item.outstandingPoisha)}",
                        color = MaterialTheme.colorScheme.error
                    )

                    if (item.due.note.isNotBlank()) {
                        Text("বিবরণ: ${item.due.note}")
                    }

                    Text(
                        "তারিখ: ${formatDate(item.due.issueDate)}",
                        style = MaterialTheme.typography.bodySmall
                    )

                    if (item.outstandingPoisha > 0) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onReceive(item.due.id) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("টাকা আদায় করুন")
                        }
                    } else {
                        Text(
                            "সম্পূর্ণ পরিশোধ হয়েছে",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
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
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title)
            Text(
                amount,
                style = MaterialTheme.typography.titleMedium
            )
        }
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
