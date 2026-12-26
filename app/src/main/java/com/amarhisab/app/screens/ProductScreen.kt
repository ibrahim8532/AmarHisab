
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import com.amarhisab.app.R
import com.amarhisab.app.data.models.Product
import com.amarhisab.app.ui.theme.AmarHisabColors
import com.amarhisab.app.utils.Money
import com.amarhisab.app.viewmodels.ProductViewModel
import java.util.Locale

private val ProductGreen = Color(0xFF16834A)
private val ProductDarkGreen = Color(0xFF075D32)
private val ProductLightGreen = Color(0xFFEAF6EE)
private val ProductRed = Color(0xFFCE3737)
private val ProductBackground = Color(0xFFF8FBF8)
private val ProductGray = Color(0xFF737D75)

@Composable
fun ProductScreen(
    viewModel: ProductViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    var showDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var deletingProduct by remember { mutableStateOf<Product?>(null) }

    var nameText by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }
    var searchText by remember { mutableStateOf("") }

    val filteredProducts = remember(state.products, searchText) {
        if (searchText.isBlank()) {
            state.products
        } else {
            state.products.filter {
                it.name.contains(searchText.trim(), ignoreCase = true)
            }
        }
    }

    fun openAddDialog() {
        editingProduct = null
        nameText = ""
        priceText = ""
        inputError = null
        viewModel.clearMessage()
        showDialog = true
    }

    fun openEditDialog(product: Product) {
        editingProduct = product
        nameText = product.name
        priceText = product.defaultUnitPricePoisha?.let {
            Money.format(it, Locale.US)
        } ?: ""
        inputError = null
        viewModel.clearMessage()
        showDialog = true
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
                .padding(horizontal = 8.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.product_title),
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                    Text(
                        stringResource(R.string.product_subtitle),
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        maxLines = 2
                    )
                }
                Icon(
                    Icons.Default.Inventory2,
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
                .padding(horizontal = 18.dp)
        ) {
        Spacer(Modifier.height(16.dp))

        Button(
            onClick = ::openAddDialog,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(13.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ProductDarkGreen
            )
        ) {
            Text(
                text = "+ নতুন পণ্য যোগ করুন",
                fontSize = 16.sp
            )
        }

        Spacer(Modifier.height(14.dp))

        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = ProductGreen)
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
                        color = ProductGray
                    )
                }
            }

            state.products.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "এখনো কোনো পণ্য যোগ করা হয়নি।",
                            color = ProductGray
                        )

                        Spacer(Modifier.height(10.dp))

                        Text(
                            "নতুন পণ্য যোগ করুন বাটনে চাপ দিন।",
                            color = ProductGray
                        )
                    }
                }
            }

            else -> {
                Text(
                    text = "পণ্যের তালিকা (${filteredProducts.size}/${state.products.size})",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = ProductDarkGreen
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = {
                        Text(stringResource(R.string.product_search_hint))
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    },
                    trailingIcon = {
                        if (searchText.isNotEmpty()) {
                            TextButton(
                                onClick = { searchText = "" }
                            ) {
                                Text(
                                    "মুছুন",
                                    color = ProductGreen
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(13.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ProductGreen,
                        unfocusedBorderColor = ProductLightGreen,
                        focusedLabelColor = ProductGreen
                    )
                )

                Spacer(Modifier.height(12.dp))

                if (filteredProducts.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "কোনো পণ্য পাওয়া যায়নি।",
                                color = ProductGray,
                                fontWeight = FontWeight.SemiBold
                            )

                            Spacer(Modifier.height(8.dp))

                            Text(
                                "অন্য নাম দিয়ে খুঁজে দেখুন।",
                                color = ProductGray
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(
                            items = filteredProducts,
                            key = { it.id }
                        ) { product ->
                            ProductCard(
                                product = product,
                                onEdit = {
                                    openEditDialog(product)
                                },
                                onDelete = {
                                    deletingProduct = product
                                }
                            )
                        }
                    }
                }
            }
        }

        state.message?.let { message ->
            Text(
                text = message,
                color = if (
                    message.contains("হয়েছে") ||
                    message.contains("যোগ")
                ) ProductGreen else ProductRed,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!state.isSaving) {
                    showDialog = false
                    editingProduct = null
                    viewModel.clearMessage()
                }
            },
            title = {
                Text(
                    text = if (editingProduct == null) {
                        "নতুন পণ্য যোগ করুন"
                    } else {
                        "পণ্য সম্পাদনা করুন"
                    },
                    color = ProductDarkGreen,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = nameText,
                        onValueChange = {
                            nameText = it
                            inputError = null
                        },
                        label = { Text("পণ্যের নাম") },
                        singleLine = true,
                        enabled = !state.isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = priceText,
                        onValueChange = {
                            priceText = it
                            inputError = null
                        },
                        label = {
                            Text("প্রতি পিসের দাম (৳)")
                        },
                        placeholder = {
                            Text("যেমন: ১০.০০")
                        },
                        singleLine = true,
                        enabled = !state.isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "দাম না দিলে বিক্রির সময় হাতে দাম লিখতে পারবেন।",
                        color = ProductGray,
                        style = MaterialTheme.typography.bodySmall
                    )

                    inputError?.let {
                        Text(
                            text = it,
                            color = ProductRed,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !state.isSaving,
                    onClick = {
                        when {
                            nameText.isBlank() -> {
                                inputError = "পণ্যের নাম লিখুন।"
                            }

                            priceText.isNotBlank() &&
                                Money.parse(priceText) == null -> {
                                inputError = "সঠিক টাকার পরিমাণ লিখুন।"
                            }

                            priceText.isNotBlank() &&
                                Money.parse(priceText) == 0L -> {
                                inputError = "দাম শূন্যের বেশি হতে হবে।"
                            }

                            else -> {
                                val product = editingProduct

                                if (product == null) {
                                    viewModel.addProduct(
                                        name = nameText.trim(),
                                        priceText = priceText.trim()
                                    )
                                } else {
                                    viewModel.updateProduct(
                                        productId = product.id,
                                        name = nameText.trim(),
                                        priceText = priceText.trim()
                                    )
                                }

                                showDialog = false
                                editingProduct = null
                            }
                        }
                    }
                ) {
                    Text(
                        if (state.isSaving) "সংরক্ষণ হচ্ছে..."
                        else "সংরক্ষণ",
                        color = ProductGreen
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !state.isSaving,
                    onClick = {
                        showDialog = false
                        editingProduct = null
                        viewModel.clearMessage()
                    }
                ) {
                    Text("বাতিল")
                }
            }
        )
    }

    deletingProduct?.let { product ->
        AlertDialog(
            onDismissRequest = {
                deletingProduct = null
            },
            title = {
                Text("পণ্য সরিয়ে ফেলবেন?")
            },
            text = {
                Text(
                    "“${product.name}” পণ্যটি তালিকা থেকে সরানো হবে। " +
                        "আগের বিক্রির ইতিহাস অক্ষত থাকবে।"
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !state.isSaving,
                    onClick = {
                        viewModel.deleteProduct(product.id)
                        deletingProduct = null
                    }
                ) {
                    Text("হ্যাঁ, সরান", color = ProductRed)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        deletingProduct = null
                    }
                ) {
                    Text("বাতিল")
                }
            }
        )
    }
    }
}

@Composable
private fun ProductCard(
    product: Product,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = ProductDarkGreen
                    )

                    Spacer(Modifier.height(5.dp))

                    Text(
                        text = product.defaultUnitPricePoisha?.let {
                            "প্রতি পিস: " +
                                Money.formatWithSymbol(
                                    it,
                                    Locale("bn", "BD")
                                )
                        } ?: "নির্ধারিত দাম নেই",
                        color = ProductGray,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Surface(
                    color = ProductLightGreen,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(
                        text = "পিস",
                        color = ProductDarkGreen,
                        modifier = Modifier.padding(
                            horizontal = 13.dp,
                            vertical = 6.dp
                        ),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            HorizontalDivider(color = ProductLightGreen)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onEdit) {
                    Text(
                        "সম্পাদনা",
                        color = ProductGreen
                    )
                }

                TextButton(onClick = onDelete) {
                    Text(
                        "সরান",
                        color = ProductRed
                    )
                }
            }
        }
    }
}
