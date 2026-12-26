
package com.amarhisab.app.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.amarhisab.app.R
import com.amarhisab.app.data.models.PaymentMethod
import com.amarhisab.app.ui.theme.AmarHisabColors
import com.amarhisab.app.data.models.TransactionType
import com.amarhisab.app.viewmodels.TransactionEntryViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.runtime.LaunchedEffect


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

    var datePickerOpen by rememberSaveable {
        mutableStateOf(false)
    }
    var categoryMenuOpen by remember {
        mutableStateOf(false)
    }
    var categoryDialogOpen by rememberSaveable {
    mutableStateOf(false)
}
var newCategoryName by rememberSaveable {
    mutableStateOf("")
}
    var paymentMenuOpen by remember {
        mutableStateOf(false)
    }

    val isIncome = state.type == TransactionType.INCOME

    val categories = if (isIncome) {
        state.incomeCategories.map { it.id to it.name }
    } else {
        state.expenseCategories.map { it.id to it.name }
    }

    val selectedCategoryName = categories
        .firstOrNull { it.first == state.selectedCategoryId }
        ?.second ?: "ক্যাটাগরি নির্বাচন করুন"

    val dateText = remember(state.selectedDateMillis) {
        SimpleDateFormat(
            "dd MMMM yyyy",
            Locale("bn", "BD")
        ).format(Date(state.selectedDateMillis))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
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
                    if (isIncome) Icons.Default.TrendingUp else Icons.Default.Payments,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .size(28.dp)
                )
            }
        }

        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

        if (state.isLoading) {
            Text(stringResource(R.string.entry_loading))
        } else if (state.businessId == null) {
            Text(stringResource(R.string.entry_no_business))
        } else if (state.saved) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        state.message ?: "হিসাব সংরক্ষণ হয়েছে।",
                        fontWeight = FontWeight.Bold
                    )

                    Button(
                        onClick = {
                            viewModel.resetForm()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("আরেকটি হিসাব যোগ করুন")
                    }

                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("ড্যাশবোর্ডে ফিরে যান")
                    }
                }
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "হিসাবের ধরন",
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.selectType(TransactionType.INCOME)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("আয়")
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.selectType(TransactionType.EXPENSE)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("খরচ")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = state.amountText,
                onValueChange = viewModel::onAmountChanged,
                label = { Text("টাকার পরিমাণ (৳)") },
                placeholder = { Text("যেমন ৫০০") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal
                ),
                shape = RoundedCornerShape(14.dp)
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "তারিখ",
                    fontWeight = FontWeight.Bold
                )

                OutlinedButton(
                    onClick = {
                        datePickerOpen = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(dateText)
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "ক্যাটাগরি",
                    fontWeight = FontWeight.Bold
                )

                OutlinedButton(
                    onClick = {
                        categoryMenuOpen = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(selectedCategoryName)
                }

                DropdownMenu(
                    expanded = categoryMenuOpen,
                    onDismissRequest = {
                        categoryMenuOpen = false
                    }
                ) {
                    categories.forEach { category ->
    DropdownMenuItem(
        text = { Text(category.second) },
        onClick = {
            viewModel.onCategorySelected(category.first)
            categoryMenuOpen = false
        }
    )
}

DropdownMenuItem(
    text = { Text("+ নতুন ক্যাটাগরি যোগ করুন") },
    onClick = {
        categoryMenuOpen = false
        newCategoryName = ""
        categoryDialogOpen = true
    }
)
                    }
                }
            

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "পেমেন্ট পদ্ধতি",
                    fontWeight = FontWeight.Bold
                )

                OutlinedButton(
                    onClick = {
                        paymentMenuOpen = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(paymentMethodLabel(state.paymentMethod))
                }

                DropdownMenu(
                    expanded = paymentMenuOpen,
                    onDismissRequest = {
                        paymentMenuOpen = false
                    }
                ) {
                    PaymentMethod.values().forEach { method ->
                        DropdownMenuItem(
                            text = {
                                Text(paymentMethodLabel(method))
                            },
                            onClick = {
                                viewModel.onPaymentMethodChanged(method)
                                paymentMenuOpen = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = state.noteText,
                onValueChange = viewModel::onNoteChanged,
                label = { Text("বিবরণ / নোট (ঐচ্ছিক)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp)
            )

            if (state.message != null) {
                Text(
                    state.message.orEmpty(),
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = viewModel::save,
                enabled = !state.isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    if (state.isSaving) {
                        "সংরক্ষণ হচ্ছে..."
                    } else if (isIncome) {
                        "আয় সংরক্ষণ করুন"
                    } else {
                        "খরচ সংরক্ষণ করুন"
                    }
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        }
    }

    if (categoryDialogOpen) {
    AlertDialog(
        onDismissRequest = {
            categoryDialogOpen = false
        },
        title = {
            Text("নতুন ক্যাটাগরি")
        },
        text = {
            OutlinedTextField(
                value = newCategoryName,
                onValueChange = {
                    newCategoryName = it
                },
                label = {
                    Text("ক্যাটাগরির নাম")
                },
                singleLine = true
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
                Text("যোগ করুন")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    categoryDialogOpen = false
                }
            ) {
                Text("বাতিল")
            }
        }
    )
}

    if (datePickerOpen) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = state.selectedDateMillis
        )

        DatePickerDialog(
            onDismissRequest = {
                datePickerOpen = false
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let {
                            viewModel.onDateChanged(it)
                        }
                        datePickerOpen = false
                    }
                ) {
                    Text("নির্বাচন করুন")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        datePickerOpen = false
                    }
                ) {
                    Text("বাতিল")
                }
            }
        ) {
            DatePicker(state = dateState)
        }
    }
}

private fun paymentMethodLabel(method: PaymentMethod): String =
    when (method) {
        PaymentMethod.CASH -> "ক্যাশ"
        PaymentMethod.BKASH -> "বিকাশ"
        PaymentMethod.NAGAD -> "নগদ (Nagad)"
        PaymentMethod.ROCKET -> "রকেট"
        PaymentMethod.BANK -> "ব্যাংক"
        PaymentMethod.CARD -> "কার্ড"
        PaymentMethod.OTHER -> "অন্যান্য"
            }
