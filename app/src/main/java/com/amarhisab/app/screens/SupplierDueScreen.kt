package com.amarhisab.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.amarhisab.app.R
import com.amarhisab.app.viewmodels.SupplierDueViewModel

@Composable
fun SupplierDueScreen(
    viewModel: SupplierDueViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    var searchText by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedDueId by remember { mutableStateOf<Long?>(null) }

    val query = searchText.trim()
    val visibleDues = state.dues.filter {
        query.isEmpty() ||
            it.due.partyName.contains(query, ignoreCase = true) ||
            it.due.note.contains(query, ignoreCase = true)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            DueTopBar(
                title = stringResource(R.string.supplier_title),
                subtitle = stringResource(R.string.supplier_subtitle),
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
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor =
                                        MaterialTheme.colorScheme.errorContainer
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            horizontal = 16.dp,
                                            vertical = 16.dp
                                        ),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Handshake,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme
                                            .onErrorContainer,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(Modifier.size(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            stringResource(
                                                R.string.supplier_still_payable
                                            ),
                                            color = MaterialTheme.colorScheme
                                                .onErrorContainer,
                                            style = MaterialTheme.typography
                                                .titleMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            formatDueMoney(
                                                state.outstandingPoisha
                                            ),
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography
                                                .headlineMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                DueSummaryCard(
                                    title = stringResource(
                                        R.string.supplier_total_bought
                                    ),
                                    amountPoisha = state.totalDuePoisha,
                                    icon = Icons.Default.Payments,
                                    containerColor = MaterialTheme.colorScheme
                                        .surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme
                                        .onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                DueSummaryCard(
                                    title = stringResource(
                                        R.string.supplier_total_paid
                                    ),
                                    amountPoisha = state.totalPaidPoisha,
                                    icon = Icons.Default.CheckCircle,
                                    containerColor = MaterialTheme.colorScheme
                                        .primaryContainer,
                                    contentColor = MaterialTheme.colorScheme
                                        .onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        item {
                            DueSearchField(
                                value = searchText,
                                onValueChange = { searchText = it },
                                hint = stringResource(
                                    R.string.supplier_search_hint
                                )
                            )
                        }

                        item {
                            Text(
                                stringResource(R.string.supplier_list_title),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (visibleDues.isEmpty()) {
                            item {
                                EmptyDueCard(
                                    if (state.dues.isEmpty()) {
                                        stringResource(R.string.supplier_empty)
                                    } else {
                                        stringResource(
                                            R.string.supplier_empty_search
                                        )
                                    }
                                )
                            }
                        }

                        items(visibleDues, key = { it.due.id }) { item ->
                            SupplierDueDetailRow(
                                item = item,
                                onPay = { selectedDueId = item.due.id }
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
                    }
                }
            }

            if (state.isSaving) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        if (state.businessId != null) {
            FloatingActionButton(
                onClick = { showAddDialog = true },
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
                        R.string.custdue_add_supplier_due
                    ),
                    modifier = Modifier.size(30.dp)
                )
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
        PaymentDialog(
            title = stringResource(R.string.supplier_pay_title),
            amountLabel = stringResource(R.string.supplier_pay_amount_label),
            confirmLabel = stringResource(R.string.supplier_save_payment),
            onDismiss = { selectedDueId = null },
            onSave = { amount ->
                viewModel.paySupplierDue(dueId, amount)
                selectedDueId = null
            }
        )
    }
}

@Composable
private fun SupplierDueDetailRow(
    item: com.amarhisab.app.data.database.DueListItem,
    onPay: () -> Unit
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DueAvatar(
                    name = item.due.partyName,
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
                Spacer(Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        item.due.partyName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (item.due.note.isNotBlank()) {
                        Text(
                            stringResource(
                                R.string.custdue_note_label,
                                item.due.note
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                stringResource(
                    R.string.supplier_bought_label,
                    formatDueMoney(item.due.principalPoisha)
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                stringResource(
                    R.string.supplier_paid_label,
                    formatDueMoney(item.due.paidPoisha)
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                if (outstanding > 0) {
                    stringResource(
                        R.string.supplier_payable_label,
                        formatDueMoney(outstanding)
                    )
                } else {
                    stringResource(R.string.supplier_fully_paid)
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (outstanding > 0) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )

            if (outstanding > 0) {
                Spacer(Modifier.height(4.dp))
                androidx.compose.material3.OutlinedButton(
                    onClick = onPay,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(30.dp)
                ) {
                    Icon(
                        Icons.Default.Payments,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        stringResource(R.string.supplier_pay_button),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
