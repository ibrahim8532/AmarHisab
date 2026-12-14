
package com.amarhisab.app.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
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

    var showCustomerDialog by remember { mutableStateOf(false) }
    var showDueDialog by remember { mutableStateOf(false) }

    var selectedCustomer by remember {
        mutableStateOf<CustomerBalance?>(null)
    }

    var paymentDueId by remember { mutableStateOf<Long?>(null) }

    var paymentAmount by remember { mutableStateOf("") }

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
            "কাস্টমারের বাকি হিসাব",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(Modifier.height(16.dp))

        when {
            state.isLoading -> {
                CircularProgressIndicator()
                Text("হিসাব লোড হচ্ছে...")
            }

            state.businessId == null -> {
                Text("আগে একটি ব্যবসা তৈরি করুন।")
            }

            else -> {
                SummaryCard(
                    "মোট বাকি",
                    formatTaka(state.totalDuePoisha)
                )

                SummaryCard(
                    "মোট জমা",
                    formatTaka(state.totalReceivedPoisha)
                )

                SummaryCard(
                    "এখনো পাওনা",
                    formatTaka(state.totalOutstandingPoisha)
                )

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = { showCustomerDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("+ নতুন কাস্টমার যোগ করুন")
                }

                Spacer(Modifier.height(10.dp))

                OutlinedButton(
                    onClick = { showDueDialog = true },
                    enabled = state.customers.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("+ কাস্টমারের বাকি যোগ করুন")
                }

                Spacer(Modifier.height(20.dp))

                Text(
                    "কাস্টমার তালিকা",
                    style = MaterialTheme.typography.titleLarge
                )

                Spacer(Modifier.height(10.dp))

                if (!state.hasCustomers) {
                    Text("এখনো কোনো কাস্টমার যোগ করা হয়নি।")
                } else {
                    state.customers.forEach { customer ->
                        CustomerCard(
                            customer = customer,
                            onAddDue = {
                                selectedCustomer = customer
                                showDueDialog = true
                            },
                            onReceive = {
                                selectedCustomer = customer
                                paymentDueId = state.dues
                                    .firstOrNull {
                                        it.due.customerId == customer.customerId &&
                                            it.outstandingPoisha > 0
                                    }?.due?.id
                            }
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                Text(
                    "বাকি লেনদেনের তালিকা",
                    style = MaterialTheme.typography.titleLarge
                )

                Spacer(Modifier.height(10.dp))

                if (state.dues.isEmpty()) {
                    Text("এখনো কোনো বাকি লেনদেন নেই।")
                } else {
                    state.dues.forEach { item ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Text(
                                    item.customerName ?: "কাস্টমার",
                                    style = MaterialTheme.typography.titleMedium
                                )

                                Text(
                                    "মোট বাকি: ${formatTaka(item.due.principalPoisha)}"
                                )

                                Text(
                                    "জমা: ${formatTaka(item.due.paidPoisha)}"
                                )

                                Text(
                                    "এখনো পাওনা: ${formatTaka(item.outstandingPoisha)}",
                                    color = MaterialTheme.colorScheme.error
                                )

                                if (item.outstandingPoisha > 0) {
                                    Spacer(Modifier.height(8.dp))

                                    OutlinedButton(
                                        onClick = {
                                            paymentDueId = item.due.id
                                            selectedCustomer = null
                                            paymentAmount = ""
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("টাকা আদায় করুন")
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.isSaving) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                state.message?.let { message ->
                    Spacer(Modifier.height(10.dp))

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
            initialCustomer = selectedCustomer,
            onDismiss = {
                showDueDialog = false
                selectedCustomer = null
            },
            onSave = { customerId, amount, note ->
                viewModel.addCustomerDue(
                    customerId,
                    amount,
                    note
                )
                showDueDialog = false
                selectedCustomer = null
            }
        )
    }

    paymentDueId?.let { dueId ->
        PaymentDialog(
            onDismiss = {
                paymentDueId = null
            },
            onSave = { amount ->
                viewModel.receivePayment(dueId, amount)
                paymentDueId = null
            }
        )
    }
}

@Composable
private fun CustomerCard(
    customer: CustomerBalance,
    onAddDue: () -> Unit,
    onReceive: () -> Unit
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
                customer.name,
                style = MaterialTheme.typography.titleLarge
            )

            if (customer.phone.isNotBlank()) {
                Text("মোবাইল: ${customer.phone}")
            }

            Spacer(Modifier.height(8.dp))

            Text("মোট বাকি: ${formatTaka(customer.totalDuePoisha)}")
            Text("জমা দিয়েছে: ${formatTaka(customer.totalReceivedPoisha)}")

            Text(
                "বর্তমান পাওনা: ${formatTaka(customer.outstandingPoisha)}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error
            )

            Spacer(Modifier.height(8.dp))

            OutlinedButton(
                onClick = onAddDue,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("এই কাস্টমারের বাকি যোগ করুন")
            }

            OutlinedButton(
                onClick = onReceive,
                enabled = customer.outstandingPoisha > 0,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("টাকা আদায় করুন")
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
                    singleLine = true
                )

                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("মোবাইল নম্বর") },
                    singleLine = true
                )

                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("ঠিকানা (ঐচ্ছিক)") }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(name, phone, address)
                },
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
    var selected by remember {
        mutableStateOf(initialCustomer)
    }

    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("কাস্টমারের বাকি যোগ করুন") },
        text = {
            Column {
                Text("কাস্টমার নির্বাচন করুন")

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
                    singleLine = true
                )

                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("বিবরণ (ঐচ্ছিক)") }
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
