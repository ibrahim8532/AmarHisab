package com.amarhisab.app.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amarhisab.app.R
import com.amarhisab.app.data.models.CashDirection
import com.amarhisab.app.data.models.CashEntrySource
import com.amarhisab.app.data.models.CashbookAdjustmentType
import com.amarhisab.app.data.models.CashbookEntry
import com.amarhisab.app.ui.theme.AmarHisabColors
import com.amarhisab.app.utils.Money
import com.amarhisab.app.viewmodels.CashbookViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class CashbookTab { SUMMARY, IN, OUT, ADJUST }

@Composable
fun CashbookScreen(
    viewModel: CashbookViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val message by viewModel.message.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()

    var tab by remember { mutableStateOf(CashbookTab.SUMMARY) }
    var amountVisible by remember { mutableStateOf(true) }
    var showAdjustmentDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<CashbookEntry?>(null) }
    var deletingEntry by remember { mutableStateOf<CashbookEntry?>(null) }

    var adjustmentType by remember {
        mutableStateOf(CashbookAdjustmentType.OWNER_DEPOSIT)
    }
    var amountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }

    fun openNewAdjustment(type: CashbookAdjustmentType) {
        editingEntry = null
        adjustmentType = type
        amountText = ""
        noteText = ""
        inputError = null
        viewModel.clearMessage()
        showAdjustmentDialog = true
    }

    fun openEditAdjustment(entry: CashbookEntry) {
        if (entry.source != CashEntrySource.OWNER_MOVEMENT) return

        editingEntry = entry
        adjustmentType = if (entry.direction == CashDirection.IN) {
            CashbookAdjustmentType.OWNER_DEPOSIT
        } else {
            CashbookAdjustmentType.OWNER_WITHDRAWAL
        }
        amountText = Money.format(entry.amountPoisha, Locale.US)
        noteText = entry.note
        inputError = null
        viewModel.clearMessage()
        showAdjustmentDialog = true
    }

    val entries = state.entries
    val cashIncome = entries
        .filter { it.source == CashEntrySource.TRANSACTION && it.direction == CashDirection.IN }
        .sumOf { it.amountPoisha }
    val dueCollection = entries
        .filter { it.source == CashEntrySource.DUE_PAYMENT && it.direction == CashDirection.IN }
        .sumOf { it.amountPoisha }
    val cashExpense = entries
        .filter { it.source == CashEntrySource.TRANSACTION && it.direction == CashDirection.OUT }
        .sumOf { it.amountPoisha }
    val payablePaid = entries
        .filter { it.source == CashEntrySource.DUE_PAYMENT && it.direction == CashDirection.OUT }
        .sumOf { it.amountPoisha }
    val ownerDeposit = entries
        .filter { it.source == CashEntrySource.OWNER_MOVEMENT && it.direction == CashDirection.IN }
        .sumOf { it.amountPoisha }
    val ownerWithdrawal = entries
        .filter { it.source == CashEntrySource.OWNER_MOVEMENT && it.direction == CashDirection.OUT }
        .sumOf { it.amountPoisha }
    val netChange = state.summary.cashInPoisha - state.summary.cashOutPoisha

    val visibleEntries = when (tab) {
        CashbookTab.SUMMARY -> entries
        CashbookTab.IN -> entries.filter { it.direction == CashDirection.IN }
        CashbookTab.OUT -> entries.filter { it.direction == CashDirection.OUT }
        CashbookTab.ADJUST ->
            entries.filter { it.source == CashEntrySource.OWNER_MOVEMENT }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        CashbookTopBar(onBack = onBack)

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
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        stringResource(R.string.cashbook_no_business),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                        bottom = 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        CashInHandCard(
                            amountPoisha = state.summary.closingBalancePoisha,
                            dateMillis = state.selectedDateMillis,
                            visible = amountVisible,
                            onToggleVisible = { amountVisible = !amountVisible }
                        )
                    }

                    item {
                        DateNavigation(
                            dateMillis = state.selectedDateMillis,
                            onPrevious = viewModel::showPreviousDay,
                            onToday = viewModel::showToday,
                            onNext = viewModel::showNextDay
                        )
                    }

                    item {
                        CashbookTabs(
                            selected = tab,
                            onSelect = { tab = it }
                        )
                    }

                    if (!showAdjustmentDialog) {
                        message?.let { text ->
                            item {
                                Text(
                                    text = text,
                                    color = if (
                                        text.contains("সংরক্ষণ হয়েছে") ||
                                        text.contains("সংশোধন হয়েছে") ||
                                        text.contains("মুছে ফেলা হয়েছে")
                                    ) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    when (tab) {
                        CashbookTab.SUMMARY -> {
                            item {
                                CashFlowCard(
                                    openingPoisha = state.summary.openingBalancePoisha,
                                    cashIncomePoisha = cashIncome,
                                    dueCollectionPoisha = dueCollection,
                                    cashExpensePoisha = cashExpense,
                                    payablePaidPoisha = payablePaid,
                                    ownerDepositPoisha = ownerDeposit,
                                    ownerWithdrawalPoisha = ownerWithdrawal,
                                    netChangePoisha = netChange,
                                    closingPoisha = state.summary.closingBalancePoisha
                                )
                            }
                            item {
                                Button(
                                    onClick = { tab = CashbookTab.ADJUST },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                ) {
                                    Icon(
                                        Icons.Default.Tune,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        stringResource(R.string.cashbook_adjust_button),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        CashbookTab.IN -> item {
                            TotalCard(
                                title = stringResource(R.string.cashbook_total_in),
                                amountPoisha = state.summary.cashInPoisha,
                                isIncome = true
                            )
                        }

                        CashbookTab.OUT -> item {
                            TotalCard(
                                title = stringResource(R.string.cashbook_total_out),
                                amountPoisha = state.summary.cashOutPoisha,
                                isIncome = false
                            )
                        }

                        CashbookTab.ADJUST -> item {
                            AdjustmentActions(
                                onOpeningBalance = {
                                    openNewAdjustment(
                                        CashbookAdjustmentType.OPENING_BALANCE
                                    )
                                },
                                onOwnerDeposit = {
                                    openNewAdjustment(
                                        CashbookAdjustmentType.OWNER_DEPOSIT
                                    )
                                },
                                onOwnerWithdrawal = {
                                    openNewAdjustment(
                                        CashbookAdjustmentType.OWNER_WITHDRAWAL
                                    )
                                }
                            )
                        }
                    }

                    item {
                        Text(
                            text = stringResource(
                                if (tab == CashbookTab.ADJUST) {
                                    R.string.cashbook_adjust_entries_title
                                } else {
                                    R.string.cashbook_entries_title
                                }
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    if (visibleEntries.isEmpty()) {
                        item {
                            EmptyEntriesCard(
                                message = stringResource(
                                    if (entries.isEmpty()) {
                                        R.string.cashbook_no_entries_day
                                    } else {
                                        R.string.cashbook_no_entries_tab
                                    }
                                )
                            )
                        }
                    } else {
                        items(
                            items = visibleEntries,
                            key = { it.id }
                        ) { entry ->
                            CashEntryCard(
                                entry = entry,
                                onEdit = { openEditAdjustment(entry) },
                                onDelete = {
                                    if (entry.source == CashEntrySource.OWNER_MOVEMENT) {
                                        deletingEntry = entry
                                    }
                                }
                            )
                        }
                    }

                    item {
                        Text(
                            text = stringResource(R.string.cashbook_note_cash_only),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }

    if (showAdjustmentDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isSaving) {
                    showAdjustmentDialog = false
                    editingEntry = null
                    viewModel.clearMessage()
                }
            },
            title = {
                Text(
                    text = if (editingEntry != null) {
                        stringResource(R.string.cashbook_edit_entry)
                    } else {
                        stringResource(
                            when (adjustmentType) {
                                CashbookAdjustmentType.OPENING_BALANCE ->
                                    R.string.cashbook_add_opening_balance
                                CashbookAdjustmentType.OWNER_DEPOSIT ->
                                    R.string.cashbook_owner_deposit
                                CashbookAdjustmentType.OWNER_WITHDRAWAL ->
                                    R.string.cashbook_owner_withdrawal
                            }
                        )
                    },
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            inputError = null
                        },
                        label = {
                            Text(stringResource(R.string.cashbook_amount_label))
                        },
                        singleLine = true,
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = {
                            Text(stringResource(R.string.cashbook_note_label))
                        },
                        singleLine = true,
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (inputError != null) {
                        Text(
                            text = stringResource(R.string.cashbook_amount_error),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    message?.let {
                        Text(
                            text = it,
                            color = if (
                                it.contains("সংরক্ষণ হয়েছে") ||
                                it.contains("সংশোধন হয়েছে")
                            ) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        val amount = Money.parse(amountText)

                        if (amount == null || amount <= 0L) {
                            inputError = "amount"
                        } else {
                            inputError = null
                            val oldEntry = editingEntry

                            if (oldEntry != null) {
                                viewModel.updateAdjustment(
                                    adjustmentId = oldEntry.referenceId,
                                    amountPoisha = amount,
                                    effectiveDate = oldEntry.dateMillis,
                                    note = noteText
                                )
                            } else {
                                viewModel.addAdjustment(
                                    type = adjustmentType,
                                    amountPoisha = amount,
                                    note = noteText
                                )
                            }

                            showAdjustmentDialog = false
                            editingEntry = null
                        }
                    }
                ) {
                    Text(
                        stringResource(
                            if (isSaving) {
                                R.string.cashbook_saving
                            } else {
                                R.string.cashbook_save
                            }
                        )
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        showAdjustmentDialog = false
                        editingEntry = null
                        viewModel.clearMessage()
                    }
                ) {
                    Text(stringResource(R.string.cashbook_cancel))
                }
            }
        )
    }

    deletingEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = {
                deletingEntry = null
            },
            title = {
                Text(stringResource(R.string.cashbook_delete_title))
            },
            text = {
                Text(stringResource(R.string.cashbook_delete_body))
            },
            confirmButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        viewModel.deleteAdjustment(entry.referenceId)
                        deletingEntry = null
                    }
                ) {
                    Text(
                        stringResource(R.string.cashbook_delete_confirm),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        deletingEntry = null
                    }
                ) {
                    Text(stringResource(R.string.cashbook_cancel))
                }
            }
        )
    }
}

@Composable
private fun CashbookTopBar(onBack: () -> Unit) {
    Surface(shadowElevation = 4.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(AmarHisabColors.Green900, AmarHisabColors.Green700)
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = Color.White
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.cashbook_title),
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    stringResource(R.string.cashbook_subtitle),
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CashInHandCard(
    amountPoisha: Long,
    dateMillis: Long,
    visible: Boolean,
    onToggleVisible: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(AmarHisabColors.Green800, AmarHisabColors.Green600)
                    )
                )
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.AccountBalanceWallet,
                    contentDescription = null,
                    tint = Color(0xFFFFD54F),
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.cashbook_cash_in_hand),
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (visible) {
                        Money.formatWithSymbol(amountPoisha, Locale.getDefault())
                    } else {
                        "••••••"
                    },
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    SimpleDateFormat(
                        "dd MMMM yyyy",
                        Locale.getDefault()
                    ).format(Date(dateMillis)),
                    color = Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onToggleVisible) {
                Icon(
                    imageVector = if (visible) {
                        Icons.Default.Visibility
                    } else {
                        Icons.Default.VisibilityOff
                    },
                    contentDescription = stringResource(
                        if (visible) {
                            R.string.cashbook_hide_amount
                        } else {
                            R.string.cashbook_show_amount
                        }
                    ),
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun DateNavigation(
    dateMillis: Long,
    onPrevious: () -> Unit,
    onToday: () -> Unit,
    onNext: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrevious) {
                Icon(
                    Icons.Default.ChevronLeft,
                    contentDescription = stringResource(
                        R.string.cashbook_previous_day
                    ),
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = SimpleDateFormat(
                            "dd MMM, yyyy",
                            Locale.getDefault()
                        ).format(Date(dateMillis)),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!isToday(dateMillis)) {
                    TextButton(
                        onClick = onToday,
                        contentPadding = PaddingValues(
                            horizontal = 8.dp,
                            vertical = 0.dp
                        )
                    ) {
                        Text(
                            stringResource(R.string.cashbook_today),
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            IconButton(
                onClick = onNext,
                enabled = !isToday(dateMillis)
            ) {
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = stringResource(
                        R.string.cashbook_next_day
                    ),
                    tint = if (isToday(dateMillis)) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }
        }
    }
}

@Composable
private fun CashbookTabs(
    selected: CashbookTab,
    onSelect: (CashbookTab) -> Unit
) {
    val tabs = listOf(
        CashbookTab.SUMMARY to R.string.cashbook_tab_summary,
        CashbookTab.IN to R.string.cashbook_tab_in,
        CashbookTab.OUT to R.string.cashbook_tab_out,
        CashbookTab.ADJUST to R.string.cashbook_tab_adjust
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tabs.forEach { (tab, labelRes) ->
            val isSelected = tab == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    )
                    .clickable(role = Role.Tab) { onSelect(tab) }
                    .padding(horizontal = 4.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(labelRes),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CashFlowCard(
    openingPoisha: Long,
    cashIncomePoisha: Long,
    dueCollectionPoisha: Long,
    cashExpensePoisha: Long,
    payablePaidPoisha: Long,
    ownerDepositPoisha: Long,
    ownerWithdrawalPoisha: Long,
    netChangePoisha: Long,
    closingPoisha: Long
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                stringResource(R.string.cashbook_flow_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            FlowRow(
                icon = Icons.Default.AccountBalanceWallet,
                label = stringResource(R.string.cashbook_opening_balance),
                amountPoisha = openingPoisha,
                sign = "",
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                label = stringResource(R.string.cashbook_cash_income),
                amountPoisha = cashIncomePoisha,
                sign = "+",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
            FlowRow(
                icon = Icons.Default.Handshake,
                label = stringResource(R.string.cashbook_due_collection),
                amountPoisha = dueCollectionPoisha,
                sign = "+",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
            if (ownerDepositPoisha != 0L) {
                FlowRow(
                    icon = Icons.Default.Add,
                    label = stringResource(R.string.cashbook_owner_deposit),
                    amountPoisha = ownerDepositPoisha,
                    sign = "+",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            FlowRow(
                icon = Icons.Default.ReceiptLong,
                label = stringResource(R.string.cashbook_cash_expense),
                amountPoisha = cashExpensePoisha,
                sign = "−",
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            )
            if (payablePaidPoisha != 0L) {
                FlowRow(
                    icon = Icons.Default.Payments,
                    label = stringResource(R.string.cashbook_payable_paid),
                    amountPoisha = payablePaidPoisha,
                    sign = "−",
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            if (ownerWithdrawalPoisha != 0L) {
                FlowRow(
                    icon = Icons.Default.Remove,
                    label = stringResource(R.string.cashbook_owner_withdrawal),
                    amountPoisha = ownerWithdrawalPoisha,
                    sign = "−",
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )

            FlowRow(
                icon = Icons.Default.Calculate,
                label = stringResource(R.string.cashbook_net_change),
                amountPoisha = kotlin.math.abs(netChangePoisha),
                sign = if (netChangePoisha < 0) "−" else "+",
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                bold = true
            )
            FlowRow(
                icon = Icons.Default.AccountBalanceWallet,
                label = stringResource(R.string.cashbook_closing_balance),
                amountPoisha = closingPoisha,
                sign = "",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                bold = true
            )
        }
    }
}

@Composable
private fun FlowRow(
    icon: ImageVector,
    label: String,
    amountPoisha: Long,
    sign: String,
    containerColor: Color,
    contentColor: Color,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(containerColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(19.dp)
            )
        }

        Spacer(Modifier.width(10.dp))

        Text(
            label,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.width(8.dp))

        Text(
            sign + Money.formatWithSymbol(amountPoisha, Locale.getDefault()),
            color = when (sign) {
                "+" -> MaterialTheme.colorScheme.secondary
                "−" -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurface
            },
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TotalCard(
    title: String,
    amountPoisha: Long,
    isIncome: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isIncome) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.errorContainer
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isIncome) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onErrorContainer
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(8.dp))
            Text(
                (if (isIncome) "+" else "−") +
                    Money.formatWithSymbol(amountPoisha, Locale.getDefault()),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (isIncome) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onErrorContainer
                },
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdjustmentActions(
    onOpeningBalance: () -> Unit,
    onOwnerDeposit: () -> Unit,
    onOwnerWithdrawal: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onOpeningBalance,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text(
                stringResource(R.string.cashbook_add_opening_balance),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOwnerDeposit,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.secondary
                )
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    stringResource(R.string.cashbook_owner_deposit),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = onOwnerWithdrawal,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Icon(
                    Icons.Default.Remove,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    stringResource(R.string.cashbook_owner_withdrawal),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EmptyEntriesCard(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.cashbook_no_entries),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CashEntryCard(
    entry: CashbookEntry,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isIncome = entry.direction == CashDirection.IN
    val canEdit = entry.source == CashEntrySource.OWNER_MOVEMENT
    val icon = when (entry.source) {
        CashEntrySource.TRANSACTION ->
            if (isIncome) {
                Icons.AutoMirrored.Filled.TrendingUp
            } else {
                Icons.Default.ReceiptLong
            }
        CashEntrySource.DUE_PAYMENT -> Icons.Default.Handshake
        CashEntrySource.OWNER_MOVEMENT -> Icons.Default.AccountBalanceWallet
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (isIncome) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = if (isIncome) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (entry.note.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = entry.note,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = SimpleDateFormat(
                            "hh:mm a",
                            Locale.getDefault()
                        ).format(Date(entry.dateMillis)) + " • " +
                            stringResource(
                                R.string.cashbook_balance_after,
                                Money.formatWithSymbol(
                                    entry.balanceAfterPoisha,
                                    Locale.getDefault()
                                )
                            ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(8.dp))

                Text(
                    text = (if (isIncome) "+" else "−") +
                        Money.formatWithSymbol(
                            entry.amountPoisha,
                            Locale.getDefault()
                        ),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isIncome) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (canEdit) {
                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onEdit) {
                        Text(
                            stringResource(R.string.cashbook_edit),
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    TextButton(onClick = onDelete) {
                        Text(
                            stringResource(R.string.cashbook_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

private fun isToday(dateMillis: Long): Boolean {
    val selected = Calendar.getInstance().apply {
        timeInMillis = dateMillis
    }

    val today = Calendar.getInstance()

    return selected.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
        selected.get(Calendar.DAY_OF_YEAR) ==
        today.get(Calendar.DAY_OF_YEAR)
}
