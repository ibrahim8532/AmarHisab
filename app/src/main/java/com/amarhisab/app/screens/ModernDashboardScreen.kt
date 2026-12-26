package com.amarhisab.app.screens

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.amarhisab.app.R
import com.amarhisab.app.data.repositories.DefaultProduct
import com.amarhisab.app.ui.theme.AmarHisabColors
import com.amarhisab.app.utils.Money
import com.amarhisab.app.viewmodels.DashboardViewModel
import com.amarhisab.app.viewmodels.DefaultNames

/**
 * Home / dashboard, laid out after the approved design reference
 * (dark green header, six summary cards, quick actions, five bottom tabs).
 * All navigation callbacks and amounts come from the existing ViewModel;
 * this file only changes how they look.
 */
@Composable
fun ModernDashboardScreen(
    viewModel: DashboardViewModel,
    onAddSale: () -> Unit,
    onAddIncome: () -> Unit,
    onAddExpense: () -> Unit,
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
        mutableStateOf("সিঙ্গারা")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        DashboardHeader()

        if (state.isLoading) {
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
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Text(
                            stringResource(R.string.dashboard_create_business_title),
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
                            label = {
                                Text(
                                    stringResource(
                                        R.string.dashboard_business_name_label
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        if (state.setupErrorRes != null) {
                            Text(
                                stringResource(
                                    R.string.dashboard_business_name_error
                                ),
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
                                            "যাতায়াত",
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(
                                stringResource(
                                    if (state.isCreatingBusiness) {
                                        R.string.dashboard_creating
                                    } else {
                                        R.string.dashboard_create_business
                                    }
                                )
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

                BusinessCard(businessName = state.businessName.orEmpty())

                Spacer(Modifier.height(18.dp))

                SectionTitle(stringResource(R.string.dashboard_today_summary))

                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryTile(
                        title = stringResource(R.string.dashboard_today_sale),
                        amount = formatDashboardTaka(state.todayIncomePoisha),
                        icon = Icons.Default.ShoppingCart,
                        iconColor = AmarHisabColors.Green700,
                        iconContainer = AmarHisabColors.Green100,
                        amountColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryTile(
                        title = stringResource(R.string.dashboard_today_expense),
                        amount = formatDashboardTaka(state.todayExpensePoisha),
                        icon = Icons.Default.Payments,
                        iconColor = AmarHisabColors.Red,
                        iconContainer = AmarHisabColors.RedContainer,
                        amountColor = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryTile(
                        title = stringResource(R.string.dashboard_today_profit),
                        amount = formatDashboardTaka(state.todayProfitPoisha),
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        iconColor = AmarHisabColors.Green700,
                        iconContainer = AmarHisabColors.Green100,
                        amountColor = if (state.todayProfitPoisha < 0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SummaryTile(
                        title = stringResource(R.string.dashboard_cash_in_hand),
                        amount = formatDashboardTaka(state.cashInHandPoisha),
                        icon = Icons.Default.AccountBalanceWallet,
                        iconColor = AmarHisabColors.Teal,
                        iconContainer = AmarHisabColors.TealContainer,
                        amountColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryTile(
                        title = stringResource(
                            R.string.dashboard_total_receivable
                        ),
                        amount = formatDashboardTaka(state.receivablesPoisha),
                        icon = Icons.Default.People,
                        iconColor = AmarHisabColors.Amber,
                        iconContainer = AmarHisabColors.AmberContainer,
                        amountColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryTile(
                        title = stringResource(R.string.dashboard_total_payable),
                        amount = formatDashboardTaka(state.payablesPoisha),
                        icon = Icons.Default.Handshake,
                        iconColor = AmarHisabColors.Red,
                        iconContainer = AmarHisabColors.RedContainer,
                        amountColor = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(18.dp))

                SectionTitle(stringResource(R.string.dashboard_quick_actions))

                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionTile(
                        icon = Icons.Default.Add,
                        title = stringResource(R.string.dashboard_new_sale),
                        modifier = Modifier.weight(1f),
                        highlighted = true,
                        onClick = onAddSale
                    )
                    ActionTile(
                        icon = Icons.Default.Payments,
                        title = stringResource(R.string.dashboard_add_income),
                        modifier = Modifier.weight(1f),
                        onClick = onAddIncome
                    )
                    ActionTile(
                        icon = Icons.Default.Remove,
                        title = stringResource(R.string.dashboard_add_expense),
                        modifier = Modifier.weight(1f),
                        onClick = onAddExpense
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionTile(
                        icon = Icons.Default.AccountBalanceWallet,
                        title = stringResource(R.string.dashboard_collect_due),
                        modifier = Modifier.weight(1f),
                        onClick = onShowCustomerDues
                    )
                    ActionTile(
                        icon = Icons.Default.Person,
                        title = stringResource(R.string.dashboard_customer),
                        modifier = Modifier.weight(1f),
                        onClick = onShowCustomerDues
                    )
                    ActionTile(
                        icon = Icons.Default.BarChart,
                        title = stringResource(R.string.dashboard_report),
                        modifier = Modifier.weight(1f),
                        onClick = onShowReports
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionTile(
                        icon = Icons.Default.Handshake,
                        title = stringResource(R.string.dashboard_supplier_due),
                        modifier = Modifier.weight(1f),
                        onClick = onShowSupplierDues
                    )
                    ActionTile(
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        title = stringResource(R.string.dashboard_cashbook),
                        modifier = Modifier.weight(1f),
                        onClick = onShowCashbook
                    )
                    ActionTile(
                        icon = Icons.Default.Inventory2,
                        title = stringResource(R.string.dashboard_products_stock),
                        modifier = Modifier.weight(1f),
                        onClick = onShowProducts
                    )
                }

                Spacer(Modifier.height(12.dp))

                OutlinedButton(
                    onClick = onShowHistory,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ReceiptLong,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.dashboard_sale_history))
                }

                Spacer(Modifier.height(20.dp))
            }
        }

        DashboardBottomBar(
            onAddSale = onAddSale,
            onShowCashbook = onShowCashbook,
            onShowReports = onShowReports,
            onShowMenu = onShowMenu
        )
    }
}

@Composable
private fun DashboardHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        AmarHisabColors.Green900,
                        AmarHisabColors.Green800
                    )
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Calculate,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Amar Hisab",
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                stringResource(R.string.dashboard_app_name_bn),
                color = Color.White.copy(alpha = 0.9f),
                style = MaterialTheme.typography.bodyMedium
            )
        }

        // Decorative for now: there is no notification screen yet, so this is
        // a plain icon, not a button that does nothing.
        Icon(
            imageVector = Icons.Default.Notifications,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(26.dp)
        )
    }
}

@Composable
private fun BusinessCard(businessName: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Storefront,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(30.dp)
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    businessName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    stringResource(R.string.dashboard_active_business),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        stringResource(
                            R.string.dashboard_today_prefix,
                            LocalDate.now().format(
                                DateTimeFormatter.ofPattern(
                                    "dd MMMM, yyyy (EEEE)",
                                    Locale("bn", "BD")
                                )
                            )
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground
    )
}

@Composable
private fun SummaryTile(
    title: String,
    amount: String,
    icon: ImageVector,
    iconColor: Color,
    iconContainer: Color,
    amountColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(iconContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    title,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2
                )
            }

            Spacer(Modifier.height(10.dp))

            Text(
                amount,
                color = amountColor,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ActionTile(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val container = if (highlighted) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surface
    }
    val content = if (highlighted) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val iconTint = if (highlighted) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.primary
    }

    Card(
        onClick = onClick,
        modifier = modifier.height(96.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(30.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                title,
                color = content,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun DashboardBottomBar(
    onAddSale: () -> Unit,
    onShowCashbook: () -> Unit,
    onShowReports: () -> Unit,
    onShowMenu: () -> Unit
) {
    val itemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.primary
    ) {
        NavigationBarItem(
            selected = true,
            onClick = {},
            icon = {
                Icon(
                    imageVector = Icons.Default.Home,
                    contentDescription = null
                )
            },
            label = { Text(stringResource(R.string.dashboard_tab_home)) },
            colors = itemColors
        )
        NavigationBarItem(
            selected = false,
            onClick = onAddSale,
            icon = {
                Icon(
                    imageVector = Icons.Default.ShoppingCart,
                    contentDescription = null
                )
            },
            label = { Text(stringResource(R.string.dashboard_tab_sale)) },
            colors = itemColors
        )
        NavigationBarItem(
            selected = false,
            onClick = onShowCashbook,
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null
                )
            },
            label = { Text(stringResource(R.string.dashboard_tab_accounts)) },
            colors = itemColors
        )
        NavigationBarItem(
            selected = false,
            onClick = onShowReports,
            icon = {
                Icon(
                    imageVector = Icons.Default.BarChart,
                    contentDescription = null
                )
            },
            label = { Text(stringResource(R.string.dashboard_tab_report)) },
            colors = itemColors
        )
        NavigationBarItem(
            selected = false,
            onClick = onShowMenu,
            icon = {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = null
                )
            },
            label = { Text(stringResource(R.string.dashboard_tab_menu)) },
            colors = itemColors
        )
    }
}

private fun formatDashboardTaka(poisha: Long): String {
    // Bengali digits to match the design; the amount itself is unchanged.
    return Money.formatWithSymbol(poisha, Locale("bn", "BD"))
}
