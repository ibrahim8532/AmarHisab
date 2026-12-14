package com.amarhisab.app.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.amarhisab.app.viewmodels.CustomerDueViewModel
import java.math.BigDecimal
import java.math.RoundingMode

@Composable
fun CustomerDueScreen(
    viewModel: CustomerDueViewModel,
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
                SummaryCard("মোট বাকি", formatTaka(state.totalDuePoisha))
                SummaryCard("মোট জমা", formatTaka(state.totalReceivedPoisha))
                SummaryCard("এখনো পাওনা", formatTaka(state.totalOutstandingPoisha))

                Spacer(Modifier.height(20.dp))

                Text(
                    "কাস্টমার তালিকা",
                    style = MaterialTheme.typography.titleLarge
                )

                Spacer(Modifier.height(10.dp))

                if (!state.hasCustomers) {
                    Text("এখনো কোনো কাস্টমারের বাকি হিসাব নেই।")
                } else {
                    state.customers.forEach { customer ->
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
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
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
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title)
            Text(amount, style = MaterialTheme.typography.titleMedium)
        }
    }
}

private fun formatTaka(poisha: Long): String {
    return "৳ " + BigDecimal.valueOf(poisha)
        .movePointLeft(2)
        .setScale(2, RoundingMode.HALF_UP)
        .toPlainString()
}