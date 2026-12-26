package com.amarhisab.app.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amarhisab.app.R
import com.amarhisab.app.data.models.TransactionRecord
import com.amarhisab.app.data.models.TransactionType
import com.amarhisab.app.ui.theme.AmarHisabColors
import com.amarhisab.app.utils.Money
import com.amarhisab.app.viewmodels.ReportDayIncome
import com.amarhisab.app.viewmodels.ReportPeriod
import com.amarhisab.app.viewmodels.ReportViewModel
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val MAX_DETAIL_ENTRIES = 50

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    viewModel: ReportViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val locale = Locale.getDefault()
    var showDatePicker by remember { mutableStateOf(false) }
    var customPickStep by remember { mutableStateOf(0) }
    var customStartMillis by remember { mutableStateOf(0L) }

    val periodLabel = when (state.period) {
        ReportPeriod.DAILY -> stringResource(R.string.report_today)
        ReportPeriod.MONTHLY -> stringResource(R.string.report_this_month)
        ReportPeriod.YEARLY -> stringResource(R.string.report_this_year)
        ReportPeriod.CUSTOM -> stringResource(R.string.report_custom_range)
    }
    val rangeText = remember(state.period, state.rangeStartMillis, state.rangeEndMillis, locale) {
        formatRange(state.period, state.rangeStartMillis, state.rangeEndMillis, locale)
    }
    val profitRateText = remember(state.totalIncomePoisha, state.netPoisha, locale) {
        if (state.totalIncomePoisha <= 0L) {
            "—"
        } else {
            val rate = state.netPoisha.toDouble() * 100.0 /
                state.totalIncomePoisha.toDouble()
            NumberFormat.getNumberInstance(locale).apply {
                minimumFractionDigits = 1
                maximumFractionDigits = 1
            }.format(rate) + "%"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // ---------- Header ----------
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.report_title),
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        stringResource(R.string.report_subtitle),
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        maxLines = 2
                    )
                }
                Icon(
                    Icons.Default.ReceiptLong,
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
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // ---------- Period tabs ----------
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PeriodTab(
                    text = stringResource(R.string.report_daily),
                    selected = state.period == ReportPeriod.DAILY,
                    modifier = Modifier.weight(1f)
                ) { viewModel.selectPeriod(ReportPeriod.DAILY) }
                PeriodTab(
                    text = stringResource(R.string.report_monthly),
                    selected = state.period == ReportPeriod.MONTHLY,
                    modifier = Modifier.weight(1f)
                ) { viewModel.selectPeriod(ReportPeriod.MONTHLY) }
                PeriodTab(
                    text = stringResource(R.string.report_yearly),
                    selected = state.period == ReportPeriod.YEARLY,
                    modifier = Modifier.weight(1f)
                ) { viewModel.selectPeriod(ReportPeriod.YEARLY) }
                PeriodTab(
                    text = stringResource(R.string.report_custom),
                    selected = state.period == ReportPeriod.CUSTOM,
                    modifier = Modifier.weight(1f)
                ) {
                    viewModel.selectPeriod(ReportPeriod.CUSTOM)
                    customPickStep = 1
                    showDatePicker = true
                }
            }

            Spacer(Modifier.height(12.dp))

            // ---------- Date selector ----------
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(1.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.period != ReportPeriod.CUSTOM) {
                        IconButton(onClick = { viewModel.shiftPeriod(-1) }) {
                            Icon(
                                Icons.Default.ChevronLeft,
                                contentDescription = stringResource(R.string.report_prev),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button) {
                                if (state.period == ReportPeriod.CUSTOM) {
                                    customPickStep = 1
                                }
                                showDatePicker = true
                            }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                periodLabel,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Text(
                                rangeText,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    if (state.period != ReportPeriod.CUSTOM) {
                        IconButton(onClick = { viewModel.shiftPeriod(1) }) {
                            Icon(
                                Icons.Default.ChevronRight,
                                contentDescription = stringResource(R.string.report_next),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                stringResource(R.string.report_loading),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                state.businessId == null -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Text(
                            stringResource(R.string.report_no_business),
                            modifier = Modifier.padding(24.dp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                else -> {
                    // ---------- Income / expense cards ----------
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SummaryCard(
                            title = stringResource(R.string.report_total_income),
                            amount = Money.formatWithSymbol(state.totalIncomePoisha, locale),
                            icon = Icons.Default.ShoppingCart,
                            container = MaterialTheme.colorScheme.primaryContainer,
                            content = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryCard(
                            title = stringResource(R.string.report_total_expense),
                            amount = Money.formatWithSymbol(state.totalExpensePoisha, locale),
                            icon = Icons.Default.Payments,
                            container = MaterialTheme.colorScheme.errorContainer,
                            content = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    // ---------- Profit card ----------
                    val profit = state.netPoisha >= 0L
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (profit) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (profit) AmarHisabColors.Green700
                                        else AmarHisabColors.Red
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (profit) {
                                        Icons.AutoMirrored.Filled.TrendingUp
                                    } else {
                                        Icons.AutoMirrored.Filled.TrendingDown
                                    },
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    stringResource(
                                        if (profit) R.string.report_net_profit
                                        else R.string.report_net_loss
                                    ),
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    Money.formatWithSymbol(
                                        if (profit) state.netPoisha else -state.netPoisha,
                                        locale
                                    ),
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    stringResource(R.string.report_profit_rate),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    textAlign = TextAlign.End
                                )
                                Text(
                                    profitRateText,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (profit) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // ---------- Transaction count ----------
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        elevation = CardDefaults.cardElevation(1.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                stringResource(R.string.report_transactions),
                                modifier = Modifier.weight(1f),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                stringResource(
                                    R.string.report_count,
                                    NumberFormat.getIntegerInstance(locale)
                                        .format(state.transactionCount)
                                ),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // ---------- Last 7 days chart ----------
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        elevation = CardDefaults.cardElevation(1.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                stringResource(R.string.report_last7),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(14.dp))
                            Last7DaysChart(days = state.last7Days, locale = locale)
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    // ---------- Details ----------
                    Text(
                        stringResource(R.string.report_details),
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(10.dp))

                    if (state.transactions.isEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Text(
                                stringResource(R.string.report_no_entries),
                                modifier = Modifier.padding(20.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val shown = state.transactions.take(MAX_DETAIL_ENTRIES)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            elevation = CardDefaults.cardElevation(1.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                                shown.forEachIndexed { index, entry ->
                                    if (index > 0) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant
                                        )
                                    }
                                    DetailEntryRow(entry = entry, locale = locale)
                                }
                            }
                        }
                        if (state.transactions.size > shown.size) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                stringResource(
                                    R.string.report_showing_latest,
                                    NumberFormat.getIntegerInstance(locale)
                                        .format(shown.size),
                                    NumberFormat.getIntegerInstance(locale)
                                        .format(state.transactions.size)
                                ),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        )
                    ) {
                        Text(
                            stringResource(R.string.report_note),
                            modifier = Modifier.padding(15.dp),
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            fontSize = 13.sp,
                            lineHeight = 20.sp
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDatePicker) key(customPickStep) {
        val initialMillis = when {
            customPickStep == 2 -> customStartMillis
            state.rangeStartMillis > 0L -> state.rangeStartMillis
            else -> System.currentTimeMillis()
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = localDayToUtcDate(initialMillis)
        )
        DatePickerDialog(
            onDismissRequest = {
                showDatePicker = false
                customPickStep = 0
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selected = datePickerState.selectedDateMillis
                        if (selected != null) {
                            val localDay = utcDateToLocalDay(selected)
                            when (customPickStep) {
                                1 -> {
                                    customStartMillis = localDay
                                    customPickStep = 2
                                    // Reopen for the end date.
                                    showDatePicker = false
                                    showDatePicker = true
                                }
                                2 -> {
                                    viewModel.setCustomRange(customStartMillis, localDay)
                                    customPickStep = 0
                                    showDatePicker = false
                                }
                                else -> {
                                    viewModel.selectAnchorDate(localDay)
                                    showDatePicker = false
                                }
                            }
                        } else {
                            showDatePicker = false
                            customPickStep = 0
                        }
                    }
                ) {
                    Text(stringResource(R.string.common_select))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDatePicker = false
                        customPickStep = 0
                    }
                ) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                title = {
                    Text(
                        stringResource(
                            when (customPickStep) {
                                1 -> R.string.report_pick_start
                                2 -> R.string.report_pick_end
                                else -> R.string.report_pick_date
                            }
                        ),
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp)
                    )
                },
                headline = {
                    Text(
                        stringResource(R.string.report_date),
                        modifier = Modifier.padding(start = 24.dp)
                    )
                }
            )
        }
    }
}

@Composable
private fun PeriodTab(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(role = Role.Tab, onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surface
        },
        shadowElevation = if (selected) 2.dp else 1.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text,
                modifier = Modifier.padding(horizontal = 4.dp),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                softWrap = false,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun SummaryCard(
    title: String,
    amount: String,
    icon: ImageVector,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = container)
    ) {
        Column(modifier = Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    title,
                    color = content,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                amount,
                color = content,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun Last7DaysChart(days: List<ReportDayIncome>, locale: Locale) {
    val barColor = MaterialTheme.colorScheme.primary
    val emptyColor = MaterialTheme.colorScheme.outlineVariant
    val maxIncome = days.maxOfOrNull { it.incomePoisha } ?: 0L
    val dayFormat = remember(locale) { SimpleDateFormat("d", locale) }
    val weekdayFormat = remember(locale) { SimpleDateFormat("EEE", locale) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        days.forEach { day ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                ) {
                    val fraction = if (maxIncome <= 0L) {
                        0f
                    } else {
                        day.incomePoisha.toFloat() / maxIncome.toFloat()
                    }
                    val barWidth = size.width * 0.62f
                    val barHeight = if (day.incomePoisha > 0L) {
                        maxOf(size.height * fraction, 6.dp.toPx())
                    } else {
                        4.dp.toPx()
                    }
                    drawRoundRect(
                        color = if (day.incomePoisha > 0L) barColor else emptyColor,
                        topLeft = Offset(
                            x = (size.width - barWidth) / 2f,
                            y = size.height - barHeight
                        ),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    dayFormat.format(Date(day.dayStartMillis)),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    weekdayFormat.format(Date(day.dayStartMillis)),
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DetailEntryRow(entry: TransactionRecord, locale: Locale) {
    val isIncome = entry.type == TransactionType.INCOME
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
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
                if (isIncome) {
                    Icons.AutoMirrored.Filled.TrendingUp
                } else {
                    Icons.AutoMirrored.Filled.TrendingDown
                },
                contentDescription = null,
                tint = if (isIncome) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onErrorContainer
                },
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                entry.note.ifBlank {
                    stringResource(
                        if (isIncome) R.string.report_income_entry
                        else R.string.report_expense_entry
                    )
                },
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                SimpleDateFormat("dd MMM yyyy, hh:mm a", locale)
                    .format(Date(entry.transactionDate)),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            (if (isIncome) "+" else "−") +
                Money.formatWithSymbol(entry.amountPoisha, locale),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = if (isIncome) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.error
            },
            maxLines = 1
        )
    }
}

private fun formatRange(
    period: ReportPeriod,
    startMillis: Long,
    endMillis: Long,
    locale: Locale
): String {
    if (startMillis <= 0L) return ""
    return when (period) {
        ReportPeriod.DAILY ->
            SimpleDateFormat("dd MMMM yyyy", locale).format(Date(startMillis))
        ReportPeriod.MONTHLY ->
            SimpleDateFormat("MMMM yyyy", locale).format(Date(startMillis))
        ReportPeriod.YEARLY ->
            SimpleDateFormat("yyyy", locale).format(Date(startMillis))
        ReportPeriod.CUSTOM -> {
            val endDay = Calendar.getInstance().apply {
                timeInMillis = endMillis
                add(Calendar.DAY_OF_MONTH, -1)
            }.timeInMillis
            val format = SimpleDateFormat("dd MMM yyyy", locale)
            format.format(Date(startMillis)) + " – " + format.format(Date(endDay))
        }
    }
}

private fun localDayToUtcDate(millis: Long): Long {
    val local = Calendar.getInstance().apply { timeInMillis = millis }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(
            local.get(Calendar.YEAR),
            local.get(Calendar.MONTH),
            local.get(Calendar.DAY_OF_MONTH)
        )
    }.timeInMillis
}

private fun utcDateToLocalDay(millis: Long): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = millis
    }
    return Calendar.getInstance().apply {
        clear()
        set(
            utc.get(Calendar.YEAR),
            utc.get(Calendar.MONTH),
            utc.get(Calendar.DAY_OF_MONTH)
        )
    }.timeInMillis
}
