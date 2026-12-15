
package com.amarhisab.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amarhisab.app.data.models.CashDirection
import com.amarhisab.app.data.models.CashEntrySource
import com.amarhisab.app.data.models.CashbookAdjustmentType
import com.amarhisab.app.data.models.CashbookEntry
import com.amarhisab.app.utils.Money
import com.amarhisab.app.viewmodels.CashbookViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val CashGreen = Color(0xFF16834A)
private val LightGreen = Color(0xFFEAF6EE)
private val DarkGreen = Color(0xFF075D32)
private val CashRed = Color(0xFFCE3737)
private val PageBackground = Color(0xFFF8FBF8)
private val CardBackground = Color.White
private val SecondaryText = Color(0xFF737D75)

@Composable
fun CashbookScreen(
    viewModel: CashbookViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val message by viewModel.message.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBackground)
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(12.dp))

        OutlinedButton(
            onClick = onBack,
            shape = RoundedCornerShape(30.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = DarkGreen
            )
        ) {
            Text("← ফিরে যান", fontSize = 16.sp)
        }

        Spacer(Modifier.height(18.dp))

        Text(
            text = "ক্যাশবুক",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = DarkGreen
        )

        Spacer(Modifier.height(4.dp))

        Text(
            text = "প্রতিদিনের নগদ টাকা আসা-যাওয়ার হিসাব",
            color = SecondaryText,
            style = MaterialTheme.typography.bodyMedium
        )

        Spacer(Modifier.height(16.dp))

        DateNavigation(
            dateMillis = state.selectedDateMillis,
            onPrevious = viewModel::showPreviousDay,
            onToday = viewModel::showToday,
            onNext = viewModel::showNextDay
        )

        Spacer(Modifier.height(12.dp))

        Button(
            onClick = {
                openNewAdjustment(CashbookAdjustmentType.OPENING_BALANCE)
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = DarkGreen
            ),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("প্রাথমিক নগদ ব্যালেন্স যোগ করুন")
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    openNewAdjustment(CashbookAdjustmentType.OWNER_DEPOSIT)
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = CashGreen
                )
            ) {
                Text("মালিকের জমা")
            }

            OutlinedButton(
                onClick = {
                    openNewAdjustment(CashbookAdjustmentType.OWNER_WITHDRAWAL)
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = CashRed
                )
            ) {
                Text("মালিকের উত্তোলন")
            }
        }

        Spacer(Modifier.height(16.dp))

        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = CashGreen)
                }
            }

            state.businessId == null -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "আগে একটি ব্যবসা তৈরি করুন।",
                        color = SecondaryText
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    item {
                        OpeningBalanceCard(
                            state.summary.openingBalancePoisha
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SmallBalanceCard(
                                title = "নগদ জমা",
                                amount = state.summary.cashInPoisha,
                                isIncome = true,
                                modifier = Modifier.weight(1f)
                            )

                            SmallBalanceCard(
                                title = "নগদ খরচ",
                                amount = state.summary.cashOutPoisha,
                                isIncome = false,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    item {
                        ClosingBalanceCard(
                            state.summary.closingBalancePoisha
                        )
                    }

                    item {
                        Text(
                            text = "আজকের নগদ লেনদেন",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = DarkGreen
                        )
                    }

                    if (state.entries.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = CardBackground
                                ),
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "কোনো লেনদেন নেই",
                                        fontWeight = FontWeight.SemiBold,
                                        color = DarkGreen
                                    )

                                    Spacer(Modifier.height(6.dp))

                                    Text(
                                        text = "এই দিনে নগদ জমা বা খরচের হিসাব পাওয়া যায়নি।",
                                        color = SecondaryText
                                    )
                                }
                            }
                        }
                    } else {
                        items(
                            items = state.entries,
                            key = { it.id }
                        ) { entry ->
                            CashEntryCard(
                                entry = entry,
                                onEdit = {
                                    openEditAdjustment(entry)
                                },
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
                            text = "নোট: শুধু নগদ লেনদেন এখানে দেখানো হয়। বাকিতে বিক্রি বা কেনা হলে টাকা আদান-প্রদান না হওয়া পর্যন্ত ক্যাশবুকে যোগ হবে না।",
                            color = SecondaryText,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(vertical = 8.dp)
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
                        "হিসাব সম্পাদনা"
                    } else {
                        when (adjustmentType) {
                            CashbookAdjustmentType.OPENING_BALANCE ->
                                "প্রাথমিক নগদ ব্যালেন্স"
                            CashbookAdjustmentType.OWNER_DEPOSIT ->
                                "মালিকের জমা"
                            CashbookAdjustmentType.OWNER_WITHDRAWAL ->
                                "মালিকের উত্তোলন"
                        }
                    },
                    color = DarkGreen,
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
                        label = { Text("টাকার পরিমাণ (৳)") },
                        singleLine = true,
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("নোট (ঐচ্ছিক)") },
                        singleLine = true,
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )

                    inputError?.let {
                        Text(
                            text = it,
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
                            ) CashGreen else MaterialTheme.colorScheme.error,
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
                            inputError = "সঠিক টাকার পরিমাণ লিখুন।"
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
                    Text(if (isSaving) "সংরক্ষণ হচ্ছে..." else "সংরক্ষণ")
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
                    Text("বাতিল")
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
                Text("এন্ট্রি মুছে ফেলবেন?")
            },
            text = {
                Text(
                    "এই এন্ট্রিটি ক্যাশবুক থেকে সরানো হবে। " +
                        "ডেটাবেসে এটি সফট-ডিলিট হিসেবে থাকবে।"
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        viewModel.deleteAdjustment(entry.referenceId)
                        deletingEntry = null
                    }
                ) {
                    Text("হ্যাঁ, মুছুন", color = CashRed)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        deletingEntry = null
                    }
                ) {
                    Text("বাতিল")
                }
            }
        )
    }
}

@Composable
private fun DateNavigation(
    dateMillis: Long,
    onPrevious: () -> Unit,
    onToday: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        OutlinedButton(
            onClick = onPrevious,
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(horizontal = 10.dp)
        ) {
            Text("‹ আগের দিন", color = DarkGreen)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = SimpleDateFormat(
                    "dd MMM, yyyy",
                    Locale("bn", "BD")
                ).format(Date(dateMillis)),
                fontWeight = FontWeight.Bold,
                color = DarkGreen,
                fontSize = 15.sp
            )

            TextButton(onClick = onToday) {
                Text("আজ", color = CashGreen)
            }
        }

        OutlinedButton(
            onClick = onNext,
            enabled = !isToday(dateMillis),
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(horizontal = 10.dp)
        ) {
            Text("পরের দিন ›", color = DarkGreen)
        }
    }
}

@Composable
private fun OpeningBalanceCard(amount: Long) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Text(
            text = "দিনের শুরুতে নগদ",
            style = MaterialTheme.typography.titleMedium,
            color = DarkGreen
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = Money.formatWithSymbol(amount, Locale("bn", "BD")),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = CashGreen
        )
    }
}

@Composable
private fun SmallBalanceCard(
    title: String,
    amount: Long,
    isIncome: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = CardBackground
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = DarkGreen
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = Money.formatWithSymbol(amount, Locale("bn", "BD")),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (isIncome) CashGreen else CashRed
            )
        }
    }
}

@Composable
private fun ClosingBalanceCard(amount: Long) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = LightGreen
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp)
        ) {
            Text(
                text = "দিন শেষে হাতে নগদ",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = DarkGreen
            )

            Spacer(Modifier.height(10.dp))

            Text(
                text = Money.formatWithSymbol(amount, Locale("bn", "BD")),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = CashGreen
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

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = CardBackground
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(17.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = DarkGreen
                    )

                    if (entry.note.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = entry.note,
                            color = SecondaryText,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = SimpleDateFormat(
                            "hh:mm a",
                            Locale("bn", "BD")
                        ).format(Date(entry.dateMillis)),
                        color = SecondaryText,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(Modifier.width(8.dp))

                Text(
                    text = (if (isIncome) "+" else "−") +
                        Money.formatWithSymbol(
                            entry.amountPoisha,
                            Locale("bn", "BD")
                        ),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isIncome) CashGreen else CashRed
                )
            }

            if (canEdit) {
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onEdit) {
                        Text("সম্পাদনা", color = CashGreen)
                    }

                    TextButton(onClick = onDelete) {
                        Text("মুছুন", color = CashRed)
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
