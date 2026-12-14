
package com.amarhisab.app.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.amarhisab.app.viewmodels.SupplierDueViewModel
import java.math.BigDecimal
import java.math.RoundingMode

@Composable
fun SupplierDueScreen(
    viewModel: SupplierDueViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var selectedDueId by remember { mutableStateOf<Long?>(null) }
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
            "সাপ্লাইয়ারের দেনা",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(Modifier.height(12.dp))

        when {
            state.isLoading -> CircularProgressIndicator()

            state.businessId == null -> Text("আগে একটি ব্যবসা তৈরি করুন।")

            else -> {
                SummaryCard("মোট কেনার বাকি", formatTaka(state.totalDuePoisha))
                SummaryCard("মোট পরিশোধ", formatTaka(state.totalPaidPoisha))
                SummaryCard("এখনো দিতে হবে", formatTaka(state.outstandingPoisha))

                Spacer(Modifier.height(14.dp))

                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("＋ নতুন সাপ্লাইয়ারের বাকি যোগ করুন")
                }

                Spacer(Modifier.height(18.dp))

                Text(
                    "সাপ্লাইয়ারের তালিকা",
                    style = MaterialTheme.typography.titleLarge
                )

                Spacer(Modifier.height(8.dp))

                if (state.dues.isEmpty()) {
                    Text("এখনো কোনো সাপ্লাইয়ারের বাকি যোগ করা হয়নি।")
                } else {
                    state.dues.forEach { item ->
                        val due = item.due
                        val outstanding =
                            (due.principalPoisha - due.paidPoisha).coerceAtLeast(0L)

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text(
                                    due.partyName,
                                    style = MaterialTheme.typography.titleLarge
                                )

                                Spacer(Modifier.height(6.dp))

                                Text("মোট কেনা: ${formatTaka(due.principalPoisha)}")
                                Text("পরিশোধ: ${formatTaka(due.paidPoisha)}")

                                Text(
                                    "এখনো দিতে হবে: ${formatTaka(outstanding)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.error
                                )

                                if (due.note.isNotBlank()) {
                                    Text("নোট: ${due.note}")
                                }

                                if (outstanding > 0L) {
                                    Spacer(Modifier.height(8.dp))

                                    OutlinedButton(
                                        onClick = {
                                            selectedDueId = due.id
                                            paymentAmount = ""
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("টাকা পরিশোধ করুন")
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

                state.message?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    if (showAddDialog) {
        AddSupplierDueDialog(
            onDismiss = { showAddDialog = false },
            onSave = { name, amount, note ->
                viewModel.addSupplierDue(name, amount, note)
                showAddDialog = false
            }
        )
    }

    selectedDueId?.let { dueId ->
        AlertDialog(
            onDismissRequest = { selectedDueId = null },
            title = { Text("সাপ্লাইয়ারকে টাকা দিন") },
            text = {
                OutlinedTextField(
                    value = paymentAmount,
                    onValueChange = { paymentAmount = it },
                    label = { Text("কত টাকা দিলেন?") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.paySupplierDue(dueId, paymentAmount)
                        selectedDueId = null
                    }
                ) {
                    Text("পরিশোধ সংরক্ষণ")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedDueId = null }) {
                    Text("বাতিল")
                }
            }
        )
    }
}

@Composable
private fun AddSupplierDueDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("নতুন সাপ্লাইয়ারের বাকি") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("সাপ্লাইয়ারের নাম") },
                    singleLine = true
                )

                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("মোট কত টাকা বাকি?") },
                    singleLine = true
                )

                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("কী মাল নিয়েছেন? (ঐচ্ছিক)") }
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && amount.isNotBlank(),
                onClick = { onSave(name, amount, note) }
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
private fun SummaryCard(title: String, amount: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title)
            Text(amount, style = MaterialTheme.typography.titleMedium)
        }
    }
}

private fun formatTaka(poisha: Long): String =
    "৳ " + BigDecimal.valueOf(poisha)
        .movePointLeft(2)
        .setScale(2, RoundingMode.HALF_UP)
        .toPlainString()
