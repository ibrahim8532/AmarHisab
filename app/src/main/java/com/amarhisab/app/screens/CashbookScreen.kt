
package com.amarhisab.app.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.amarhisab.app.data.models.CashDirection
import com.amarhisab.app.data.models.CashbookEntry
import com.amarhisab.app.utils.Money
import com.amarhisab.app.viewmodels.CashbookViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CashbookScreen(
    viewModel: CashbookViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        OutlinedButton(onClick = onBack) {
            Text("← ফিরে যান")
        }

        Spacer(Modifier.height(12.dp))

        Text(
            text = "ক্যাশবুক",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "প্রতিদিনের নগদ টাকা আসা-যাওয়ার হিসাব",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = viewModel::showPreviousDay) {
                Text("‹ আগের দিন")
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = SimpleDateFormat(
                        "dd MMM yyyy",
                        Locale("bn", "BD")
                    ).format(Date(state.selectedDateMillis)),
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = viewModel::showToday) {
                    Text("আজ")
                }
            }

            OutlinedButton(
                onClick = viewModel::showNextDay,
                enabled = !isToday(state.selectedDateMillis)
            ) {
                Text("পরের দিন ›")
            }
        }

        Spacer(Modifier.height(12.dp))

        if (state.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (state.businessId == null) {
            Text("আগে একটি ব্যবসা তৈরি করুন।")
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    CashSummaryCard(
                        title = "দিনের শুরুতে নগদ",
                        amount = state.summary.openingBalancePoisha
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CashSmallCard(
                            title = "নগদ জমা",
                            amount = state.summary.cashInPoisha,
                            modifier = Modifier.weight(1f),
                            positive = true
                        )

                        CashSmallCard(
                            title = "নগদ খরচ",
                            amount = state.summary.cashOutPoisha,
                            modifier = Modifier.weight(1f),
                            positive = false
                        )
                    }
                }

                item {
                    CashSummaryCard(
                        title = "দিন শেষে হাতে নগদ",
                        amount = state.summary.closingBalancePoisha,
                        highlight = true
                    )
                }

                item {
                    Text(
                        text = "আজকের নগদ লেনদেন",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (state.entries.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("এই দিনে কোনো নগদ লেনদেন নেই।")
                            }
                        }
                    }
                } else {
                    items(
                        items = state.entries,
                        key = { it.id }
                    ) { entry ->
                        CashEntryRow(entry)
                    }
                }

                item {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "নোট: শুধু নগদ লেনদেন এখানে দেখানো হয়। বাকি বিক্রি বা বাকিতে কেনা নগদ আদান-প্রদান না হওয়া পর্যন্ত এখানে যোগ হয় না।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun CashSummaryCard(
    title: String,
    amount: Long,
    highlight: Boolean = false
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (highlight)
                MaterialTheme.colorScheme.primaryContainer
            else
                MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = Money.formatWithSymbol(amount, Locale("bn", "BD")),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun CashSmallCard(
    title: String,
    amount: Long,
    modifier: Modifier = Modifier,
    positive: Boolean
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = Money.formatWithSymbol(amount, Locale("bn", "BD")),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (positive)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun CashEntryRow(entry: CashbookEntry) {
    val isIn = entry.direction == CashDirection.IN

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    fontWeight = FontWeight.SemiBold
                )

                if (entry.note.isNotBlank()) {
                    Text(
                        text = entry.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = SimpleDateFormat(
                        "hh:mm a",
                        Locale("bn", "BD")
                    ).format(Date(entry.dateMillis)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = (if (isIn) "+" else "−") +
                    Money.formatWithSymbol(
                        entry.amountPoisha,
                        Locale("bn", "BD")
                    ),
                fontWeight = FontWeight.Bold,
                color = if (isIn)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.error
            )
        }
    }
}

private fun isToday(dateMillis: Long): Boolean {
    val selected = java.util.Calendar.getInstance().apply {
        timeInMillis = dateMillis
    }
    val today = java.util.Calendar.getInstance()

    return selected.get(java.util.Calendar.YEAR) ==
        today.get(java.util.Calendar.YEAR) &&
        selected.get(java.util.Calendar.DAY_OF_YEAR) ==
        today.get(java.util.Calendar.DAY_OF_YEAR)
}
