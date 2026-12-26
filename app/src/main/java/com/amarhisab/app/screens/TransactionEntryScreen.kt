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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amarhisab.app.R
import com.amarhisab.app.data.models.PaymentMethod
import com.amarhisab.app.data.models.TransactionType
import com.amarhisab.app.ui.categoryDisplayName
import com.amarhisab.app.ui.paymentMethodLabel
import com.amarhisab.app.ui.theme.AmarHisabColors
import com.amarhisab.app.viewmodels.TransactionEntryViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEntryScreen(
    viewModel: TransactionEntryViewModel,
    initialType: TransactionType,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(initialType) {
        viewModel.selectType(initialType)
    }

    var datePickerOpen by rememberSaveable { mutableStateOf(false) }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    var categoryDialogOpen by rememberSaveable { mutableStateOf(false) }
    var newCategoryName by rememberSaveable { mutableStateOf("") }
    var paymentMenuOpen by remember { mutableStateOf(false) }

    val isIncome = state.type == TransactionType.INCOME
    val categories = if (isIncome) {
        state.incomeCategories.map { it.id to it.name }
    } else {
        state.expenseCategories.map { it.id to it.name }
    }
    val selectedCategoryName = categories
        .firstOrNull { it.first == state.selectedCategoryId }
        ?.second
    val locale = Locale.getDefault()
    val dateText = remember(state.selectedDateMillis, locale) {
        SimpleDateFormat("dd MMMM yyyy", locale)
            .format(Date(state.selectedDateMillis))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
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
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = Color.White
                    )
                }
                Text(
                    stringResource(
                        if (isIncome) R.string.entry_income_title
                        else R.string.entry_expense_title
                    ),
                    modifier = Modifier.weight(1f),
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2
                )
                Icon(
                    if (isIncome) {
                        Icons.AutoMirrored.Filled.TrendingUp
                    } else {
                        Icons.Default.Payments
                    },
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .size(28.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when {
                state.isLoading -> Text(stringResource(R.string.entry_loading))
                state.businessId == null ->
                    Text(stringResource(R.string.entry_no_business))
                state.saved -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor =
                                MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                state.message?.let {
                                    stringResource(it.textRes)
                                } ?: stringResource(R.string.transaction_saved),
                                color =
                                    MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Button(
                                onClick = viewModel::resetForm,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    stringResource(
                                        R.string.transaction_add_another
                                    ),
                                    maxLines = 2
                                )
                            }
                            OutlinedButton(
                                onClick = onBack,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    stringResource(
                                        R.string.transaction_back_dashboard
                                    ),
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
                else -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        elevation = CardDefaults.cardElevation(1.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                stringResource(R.string.transaction_type),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TransactionTypeButton(
                                    label = stringResource(
                                        R.string.transaction_income
                                    ),
                                    icon =
                                        Icons.AutoMirrored.Filled.TrendingUp,
                                    selected = isIncome,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        viewModel.selectType(
                                            TransactionType.INCOME
                                        )
                                    }
                                )
                                TransactionTypeButton(
                                    label = stringResource(
                                        R.string.transaction_expense
                                    ),
                                    icon =
                                        Icons.AutoMirrored.Filled.TrendingDown,
                                    selected = !isIncome,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        viewModel.selectType(
                                            TransactionType.EXPENSE
                                        )
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = state.amountText,
                        onValueChange = viewModel::onAmountChanged,
                        label = {
                            Text(
                                stringResource(
                                    R.string.transaction_amount_label
                                )
                            )
                        },
                        placeholder = {
                            Text(
                                stringResource(
                                    R.string.transaction_amount_hint
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )

                    FieldSection(
                        label = stringResource(R.string.transaction_date)
                    ) {
                        OutlinedButton(
                            onClick = { datePickerOpen = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(
                                horizontal = 12.dp,
                                vertical = 12.dp
                            )
                        ) {
                            Icon(
                                Icons.Default.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                dateText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    FieldSection(
                        label = stringResource(R.string.transaction_category)
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { categoryMenuOpen = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(
                                    horizontal = 12.dp,
                                    vertical = 12.dp
                                )
                            ) {
                                Text(
                                    selectedCategoryName?.let {
                                        categoryDisplayName(it)
                                    } ?: stringResource(
                                        R.string.transaction_category_select
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            DropdownMenu(
                                expanded = categoryMenuOpen,
                                onDismissRequest = {
                                    categoryMenuOpen = false
                                }
                            ) {
                                categories.forEach { category ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                categoryDisplayName(
                                                    category.second
                                                )
                                            )
                                        },
                                        onClick = {
                                            viewModel.onCategorySelected(
                                                category.first
                                            )
                                            categoryMenuOpen = false
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                R.string.transaction_add_category
                                            )
                                        )
                                    },
                                    onClick = {
                                        categoryMenuOpen = false
                                        newCategoryName = ""
                                        categoryDialogOpen = true
                                    }
                                )
                            }
                        }
                    }

                    FieldSection(
                        label = stringResource(
                            R.string.sale_payment_method_label
                        )
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { paymentMenuOpen = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(
                                    horizontal = 12.dp,
                                    vertical = 12.dp
                                )
                            ) {
                                Text(
                                    paymentMethodLabel(state.paymentMethod),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            DropdownMenu(
                                expanded = paymentMenuOpen,
                                onDismissRequest = {
                                    paymentMenuOpen = false
                                }
                            ) {
                                PaymentMethod.entries.forEach { method ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(paymentMethodLabel(method))
                                        },
                                        onClick = {
                                            viewModel.onPaymentMethodChanged(
                                                method
                                            )
                                            paymentMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = state.noteText,
                        onValueChange = viewModel::onNoteChanged,
                        label = {
                            Text(
                                stringResource(
                                    R.string.transaction_note_label
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp)
                    )

                    state.message?.let { message ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (message.isSuccess) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.errorContainer
                                }
                            )
                        ) {
                            Text(
                                stringResource(message.textRes),
                                modifier = Modifier.padding(14.dp),
                                color = if (message.isSuccess) {
                                    MaterialTheme.colorScheme
                                        .onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme
                                        .onErrorContainer
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Button(
                        onClick = viewModel::save,
                        enabled = !state.isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(
                                when {
                                    state.isSaving ->
                                        R.string.transaction_saving
                                    isIncome ->
                                        R.string.transaction_save_income
                                    else -> R.string.transaction_save_expense
                                }
                            ),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (categoryDialogOpen) {
        AlertDialog(
            onDismissRequest = { categoryDialogOpen = false },
            title = {
                Text(stringResource(R.string.transaction_new_category))
            },
            text = {
                OutlinedTextField(
                    value = newCategoryName,
                    onValueChange = { newCategoryName = it },
                    label = {
                        Text(
                            stringResource(
                                R.string.transaction_category_name
                            )
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newCategoryName.isNotBlank()) {
                            viewModel.addCategory(newCategoryName)
                            categoryDialogOpen = false
                        }
                    }
                ) {
                    Text(stringResource(R.string.transaction_add))
                }
            },
            dismissButton = {
                TextButton(onClick = { categoryDialogOpen = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (datePickerOpen) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = state.selectedDateMillis
        )
        DatePickerDialog(
            onDismissRequest = { datePickerOpen = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let {
                            viewModel.onDateChanged(it)
                        }
                        datePickerOpen = false
                    }
                ) {
                    Text(stringResource(R.string.common_select))
                }
            },
            dismissButton = {
                TextButton(onClick = { datePickerOpen = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        ) {
            DatePicker(state = dateState)
        }
    }
}

@Composable
private fun TransactionTypeButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    if (selected) {
        Button(
            onClick = onClick,
            modifier = modifier.height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                label,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.height(52.dp),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                label,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FieldSection(
    label: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            label,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        content()
    }
}
