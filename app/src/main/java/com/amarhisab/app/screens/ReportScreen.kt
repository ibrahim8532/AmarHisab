
package com.amarhisab.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amarhisab.app.viewmodels.ReportPeriod
import com.amarhisab.app.viewmodels.ReportViewModel
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Green = Color(0xFF087443)
private val DarkGreen = Color(0xFF075B35)
private val LightGreen = Color(0xFFE4F5EA)
private val LightRed = Color(0xFFFFE9E8)
private val Red = Color(0xFFC62828)
private val LightBlue = Color(0xFFE8EFFF)
private val Blue = Color(0xFF193B78)
private val PageBackground = Color(0xFFF7FAF8)
private val TextDark = Color(0xFF17231B)
private val TextMuted = Color(0xFF78847C)

@Composable
fun ReportScreen(
    viewModel: ReportViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val isDaily = state.period == ReportPeriod.DAILY

    val dateText = if (isDaily) {
        SimpleDateFormat(
            "dd MMMM yyyy",
            Locale("bn", "BD")
        ).format(Date())
    } else {
        SimpleDateFormat(
            "MMMM yyyy",
            Locale("bn", "BD")
        ).format(Date())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {

        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onBack,
                shape = RoundedCornerShape(30.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = Green
                )
            ) {
                Text("← ফিরে যান", fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.weight(1f))

            Text(
                "Amar Hisab",
                color = DarkGreen,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp
            )
        }

        Spacer(Modifier.height(25.dp))

        Text(
            "▥  আয়-ব্যয়ের রিপোর্ট",
            fontSize = 27.sp,
            fontWeight = FontWeight.ExtraBold,
            color = DarkGreen
        )

        Spacer(Modifier.height(5.dp))

        Text(
            "আপনার ব্যবসার আয়, খরচ ও লাভ-ক্ষতির সারসংক্ষেপ",
            fontSize = 13.sp,
            color = TextMuted
        )

        Spacer(Modifier.height(22.dp))

        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Green)
            }
        } else if (state.businessId == null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                )
            ) {
                Text(
                    "আগে একটি ব্যবসা তৈরি করুন।",
                    modifier = Modifier.padding(24.dp),
                    color = TextDark
                )
            }
        } else {

            // Daily / Monthly selector
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PeriodButton(
                        text = "▦  দৈনিক",
                        selected = isDaily,
                        modifier = Modifier.weight(1f)
                    ) {
                        viewModel.showDailyReport()
                    }

                    PeriodButton(
                        text = "▦  মাসিক",
                        selected = !isDaily,
                        modifier = Modifier.weight(1f)
                    ) {
                        viewModel.showMonthlyReport()
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Period card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = LightGreen
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(17.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            if (isDaily) "আজকের হিসাব" else "চলতি মাসের হিসাব",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkGreen
                        )

                        Spacer(Modifier.height(4.dp))

                        Text(
                            dateText,
                            fontSize = 14.sp,
                            color = TextMuted
                        )
                    }

                    Text(
                        "৳",
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = Green
                    )
                }
            }

            Spacer(Modifier.height(17.dp))

            // Income and expense cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryCard(
                    title = "মোট আয়",
                    amount = formatReportTaka(state.totalIncomePoisha),
                    color = DarkGreen,
                    background = LightGreen,
                    modifier = Modifier.weight(1f)
                )

                SummaryCard(
                    title = "মোট খরচ",
                    amount = formatReportTaka(state.totalExpensePoisha),
                    color = Red,
                    background = LightRed,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(10.dp))

            // Transaction count
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(17.dp),
                colors = CardDefaults.cardColors(
                    containerColor = LightBlue
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(17.dp)
                ) {
                    Text(
                        "মোট লেনদেন",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Blue
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        "${state.transactionCount} টি",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Blue
                    )
                }
            }

            Spacer(Modifier.height(13.dp))

            // Profit / Loss
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (state.netPoisha >= 0L) {
                        Green
                    } else {
                        Red
                    }
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(21.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "৳",
                        fontSize = 39.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    Spacer(Modifier.width(17.dp))

                    Column {
                        Text(
                            if (state.netPoisha >= 0L) "নিট লাভ" else "নিট ক্ষতি",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 16.sp
                        )

                        Spacer(Modifier.height(5.dp))

                        Text(
                            formatReportTaka(
                                if (state.netPoisha >= 0L) {
                                    state.netPoisha
                                } else {
                                    -state.netPoisha
                                }
                            ),
                            color = Color.White,
                            fontSize = 27.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // Details
            Text(
                "রিপোর্টের বিবরণ",
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = DarkGreen
            )

            Spacer(Modifier.height(10.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(19.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                ),
                elevation = CardDefaults.cardElevation(2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(17.dp)
                ) {
                    DetailRow(
                        "রিপোর্টের সময়",
                        if (isDaily) "দৈনিক" else "মাসিক"
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 11.dp),
                        color = PageBackground
                    )

                    DetailRow("তারিখ", dateText)

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 11.dp),
                        color = PageBackground
                    )

                    DetailRow(
                        "মোট আয়",
                        formatReportTaka(state.totalIncomePoisha),
                        DarkGreen
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 11.dp),
                        color = PageBackground
                    )

                    DetailRow(
                        "মোট খরচ",
                        formatReportTaka(state.totalExpensePoisha),
                        Red
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 11.dp),
                        color = PageBackground
                    )

                    DetailRow(
                        if (state.netPoisha >= 0L) "নিট লাভ" else "নিট ক্ষতি",
                        formatReportTaka(
                            if (state.netPoisha >= 0L) {
                                state.netPoisha
                            } else {
                                -state.netPoisha
                            }
                        ),
                        if (state.netPoisha >= 0L) Green else Red
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 11.dp),
                        color = PageBackground
                    )

                    DetailRow(
                        "মোট লেনদেন",
                        "${state.transactionCount} টি"
                    )
                }
            }

            Spacer(Modifier.height(13.dp))

            // Important note
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(15.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFFFF6DF)
                )
            ) {
                Text(
                    text = "নোট: এই রিপোর্টে সংরক্ষিত আয় ও খরচের লেনদেন গণনা করা হয়। বাকি আদায় ও সরবরাহকারীকে পরিশোধ আলাদা হিসাব হিসেবে থাকে।",
                    modifier = Modifier.padding(15.dp),
                    color = Color(0xFF765B2C),
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )
            }
        }

        Spacer(Modifier.height(25.dp))
    }
}

@Composable
private fun PeriodButton(
    text: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(51.dp),
        shape = RoundedCornerShape(13.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) Green else PageBackground,
            contentColor = if (selected) Color.White else DarkGreen
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = if (selected) 2.dp else 0.dp
        )
    ) {
        Text(
            text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SummaryCard(
    title: String,
    amount: String,
    color: Color,
    background: Color,
    modifier: Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = background
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(15.dp)
        ) {
            Text(
                title,
                color = color,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(13.dp))

            Text(
                amount,
                color = color,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun DetailRow(
    title: String,
    value: String,
    valueColor: Color = TextDark
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            fontSize = 14.sp,
            color = TextMuted
        )

        Text(
            value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

private fun formatReportTaka(poisha: Long): String {
    return "৳ " + BigDecimal.valueOf(poisha)
        .movePointLeft(2)
        .setScale(2, RoundingMode.HALF_UP)
        .toPlainString()
}
