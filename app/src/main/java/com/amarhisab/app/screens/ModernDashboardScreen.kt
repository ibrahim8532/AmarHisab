package com.amarhisab.app.screens

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.math.BigDecimal
import java.math.RoundingMode

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

import com.amarhisab.app.data.repositories.DefaultProduct
import com.amarhisab.app.viewmodels.DashboardViewModel
import com.amarhisab.app.viewmodels.DefaultNames

private val Green = Color(0xFF087A45)
private val LightGreen = Color(0xFFE4F5EA)
private val PageBackground = Color(0xFFF5F8F6)
private val DarkText = Color(0xFF17231B)
private val Red = Color(0xFFD32F2F)

@Composable
fun ModernDashboardScreen(
    viewModel: DashboardViewModel,
    onAddSale: () -> Unit,
    onShowHistory: () -> Unit,
    onShowCustomerDues: () -> Unit,
    onShowSupplierDues: () -> Unit,
    onShowReports: () -> Unit,
    onShowCashbook: () -> Unit,
    onShowProducts: () -> Unit,
    onShowMenu: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    var businessName by rememberSaveable {
        mutableStateOf("মোলা সিঙ্গারা")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBackground)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Green)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "🧮 Amar Hisab",
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "আমার হিসাব",
                    color = Color.White.copy(alpha = 0.9f)
                )
            }

            Text(
                "🔔",
                style = MaterialTheme.typography.headlineMedium
            )
        }

        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Green)
            }
        } else if (!state.hasBusiness) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White
                    ),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Text(
                            "আপনার ব্যবসা তৈরি করুন",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(12.dp))

                        OutlinedTextField(
                            value = businessName,
                            onValueChange = {
                                businessName = it
                                viewModel.clearSetupError()
                            },
                            label = { Text("ব্যবসার নাম") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        if (state.setupErrorRes != null) {
                            Text(
                                "ব্যবসার নাম সঠিক নয়। আবার চেষ্টা করুন।",
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Spacer(Modifier.height(14.dp))

                        Button(
                            onClick = {
                                viewModel.createBusiness(
                                    businessName,
                                    DefaultNames(
                                        incomeCategories = listOf("বিক্রি"),
                                        expenseCategories = listOf(
                                            "কাঁচামাল",
                                            "যাতায়াত",
                                            "অন্যান্য"
                                        ),
                                        products = listOf(
                                            DefaultProduct("পুরি"),
                                            DefaultProduct("মোলা সিঙ্গারা"),
                                            DefaultProduct("পেঁয়াজ")
                                        )
                                    )
                                )
                            },
                            enabled = !state.isCreatingBusiness &&
                                businessName.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Green
                            )
                        ) {
                            Text(
                                if (state.isCreatingBusiness)
                                    "তৈরি হচ্ছে..."
                                else
                                    "ব্যবসা তৈরি করুন"
                            )
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(Modifier.height(14.dp))

                // Active business
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White
                    ),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "🏪",
                            style = MaterialTheme.typography.headlineMedium
                        )

                        Spacer(Modifier.width(12.dp))

                        Column {
                            Text(
                                state.businessName.orEmpty(),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = DarkText
                            )

                            Text(
                                "আপনার সক্রিয় ব্যবসা",
                                color = Color.Gray,
                                style = MaterialTheme.typography.bodySmall
                            )

                            Text(
                                LocalDate.now().format(
                                    DateTimeFormatter.ofPattern(
                                        "dd MMMM, yyyy",
                                        Locale("bn", "BD")
                                    )
                                ),
                                color = Green,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Today's summary
                Text(
                    "আজকের হিসাব",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = DarkText
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryTile(
                        title = "আজকের বিক্রি",
                        amount = formatDashboardTaka(
                            state.todayIncomePoisha
                        ),
                        emoji = "🛒",
                        amountColor = Green,
                        modifier = Modifier.weight(1f)
                    )

                    SummaryTile(
                        title = "আজকের খরচ",
                        amount = formatDashboardTaka(
                            state.todayExpensePoisha
                        ),
                        emoji = "🪙",
                        amountColor = Red,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Today's profit
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor =
                            if (state.todayProfitPoisha >= 0L)
                                LightGreen
                            else
                                Color(0xFFFFEBEE)
                    ),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (state.todayProfitPoisha >= 0L)
                                "📈"
                            else
                                "📉",
                            style = MaterialTheme.typography.headlineLarge
                        )

                        Spacer(Modifier.width(14.dp))

                        Column {
                            Text(
                                if (state.todayProfitPoisha >= 0L)
                                    "আজকের লাভ"
                                else
                                    "আজকের লোকসান",
                                color = DarkText
                            )

                            Text(
                                formatDashboardTaka(
                                    kotlin.math.abs(
                                        state.todayProfitPoisha
                                    )
                                ),
                                color =
                                    if (state.todayProfitPoisha >= 0L)
                                        Green
                                    else
                                        Red,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Current balance
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = LightGreen
                    ),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "💰",
                            style = MaterialTheme.typography.headlineLarge
                        )

                        Spacer(Modifier.width(14.dp))

                        Column {
                            Text(
                                "বর্তমান ব্যালেন্স",
                                color = DarkText
                            )

                            Text(
                                formatDashboardTaka(
                                    state.balancePoisha
                                ),
                                color = Green,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Due summary
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryTile(
                        title = "মোট পাওনা",
                        amount = formatDashboardTaka(
                            state.receivablesPoisha
                        ),
                        emoji = "🤝",
                        amountColor = Green,
                        modifier = Modifier.weight(1f)
                    )

                    SummaryTile(
                        title = "মোট দেনা",
                        amount = formatDashboardTaka(
                            state.payablesPoisha
                        ),
                        emoji = "🧾",
                        amountColor = Red,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(16.dp))

                // All-time totals
                Text(
                    "সর্বমোট হিসাব",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = DarkText
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryTile(
                        title = "মোট আয়",
                        amount = formatDashboardTaka(
                            state.totalIncomePoisha
                        ),
                        emoji = "⬆️",
                        amountColor = Green,
                        modifier = Modifier.weight(1f)
                    )

                    SummaryTile(
                        title = "মোট খরচ",
                        amount = formatDashboardTaka(
                            state.totalExpensePoisha
                        ),
                        emoji = "⬇️",
                        amountColor = Red,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(22.dp))

                // Quick actions
                Text(
                    "দ্রুত কাজ",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = DarkText
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ActionTile(
    emoji = "➕",
    title = "নতুন বিক্রি",
    modifier = Modifier.weight(1f),
    highlighted = true,
    onClick = onAddSale
)
                    ActionTile(
                        emoji = "📒",
                        title = "ক্যাশবুক",
                        modifier = Modifier.weight(1f),
                        onClick = onShowCashbook
                    )

                    ActionTile(
                        emoji = "📦",
                        title = "পণ্য ও স্টক",
                        modifier = Modifier.weight(1f),
                        onClick = onShowProducts
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ActionTile(
                        emoji = "👥",
                        title = "বাকি আদায়",
                        modifier = Modifier.weight(1f),
                        onClick = onShowCustomerDues
                    )

                    ActionTile(
                        emoji = "🚚",
                        title = "সাপ্লায়ার দেনা",
                        modifier = Modifier.weight(1f),
                        onClick = onShowSupplierDues
                    )

                    ActionTile(
                        emoji = "📊",
                        title = "রিপোর্ট",
                        modifier = Modifier.weight(1f),
                        onClick = onShowReports
                    )
                }

                Spacer(Modifier.height(12.dp))

                OutlinedButton(
                    onClick = onShowHistory,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("🧾   বিক্রির ইতিহাস দেখুন")
                }

                Spacer(Modifier.height(20.dp))
            }
        }

        // Bottom navigation
        NavigationBar(
            containerColor = Color.White,
            contentColor = Green
        ) {
            NavigationBarItem(
                selected = true,
                onClick = {},
                icon = { Text("🏠") },
                label = { Text("হোম") }
            )

            NavigationBarItem(
                selected = false,
                onClick = onAddSale,
                icon = { Text("🛒") },
                label = { Text("বিক্রি") }
            )

            NavigationBarItem(
                selected = false,
                onClick = onShowCashbook,
                icon = { Text("📒") },
                label = { Text("হিসাব") }
            )

            NavigationBarItem(
                selected = false,
                onClick = onShowReports,
                icon = { Text("📊") },
                label = { Text("রিপোর্ট") }
            )

            NavigationBarItem(
                selected = false,
                onClick = onShowMenu,
                icon = { Text("☰") },
                label = { Text("মেনু") }
            )
        }
    }
}

@Composable
private fun SummaryTile(
    title: String,
    amount: String,
    emoji: String,
    amountColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(emoji)
                Spacer(Modifier.width(6.dp))

                Text(
                    title,
                    color = DarkText,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(Modifier.height(8.dp))

            Text(
                amount,
                color = amountColor,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
@Composable
private fun ActionTile(
    emoji: String,
    title: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier.height(100.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlighted) Green else Color.White
        ),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                emoji,
                style = MaterialTheme.typography.headlineMedium
            )

            Spacer(Modifier.height(6.dp))

            Text(
                title,
                color = if (highlighted) Color.White else DarkText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun formatDashboardTaka(poisha: Long): String {
    return "৳ " + BigDecimal.valueOf(poisha)
        .movePointLeft(2)
        .setScale(2, RoundingMode.HALF_UP)
        .toPlainString()
}
