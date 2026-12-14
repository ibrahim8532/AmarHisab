
package com.amarhisab.app.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.amarhisab.app.viewmodels.ReportPeriod
import com.amarhisab.app.viewmodels.ReportViewModel
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReportScreen(
    viewModel: ReportViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        OutlinedButton(onClick = onBack) {
            Text("← ফিরে যান")
        }

        Spacer(Modifier.height(18.dp))

        Text(
            "আয়-ব্যয়ের রিপোর্ট",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(Modifier.height(8.dp))

        Text(
            if (state.period == ReportPeriod.DAILY)
                "আজকের হিসাব"
            else
                "চলতি মাসের হিসাব",
            style = MaterialTheme.typography.titleMedium
        )

        Spacer(Modifier.height(18.dp))

        if (state.isLoading) {
            CircularProgressIndicator()
            Text("রিপোর্ট তৈরি হচ্ছে...")
        } else if (state.businessId == null) {
            Text("আগে একটি ব্যবসা তৈরি করুন।")
        } else {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = viewModel::showDailyReport,
                    modifier = Modifier.weight(1f),
                    enabled = state.period != ReportPeriod.DAILY
                ) {
                    Text("দৈনিক")
                }

                Button(
                    onClick = viewModel::showMonthlyReport,
                    modifier = Modifier.weight(1f),
                    enabled = state.period != ReportPeriod.MONTHLY
                ) {
                    Text("মাসিক")
                }
            }

            Spacer(Modifier.height(18.dp))

            ReportCard(
                title = "মোট আয়",
                amount = formatTaka(state.totalIncomePoisha)
            )

            ReportCard(
                title = "মোট খরচ",
                amount = formatTaka(state.totalExpensePoisha)
            )

            ReportCard(
                title = if (state.netPoisha >= 0)
                    "লাভ"
                else
                    "ক্ষতি",
                amount = formatTaka(
                    if (state.netPoisha >= 0)
                        state.netPoisha
                    else
                        -state.netPoisha
                ),
                highlight = true
            )

            ReportCard(
                title = "মোট লেনদেন",
                amount = state.transactionCount.toString() + " টি"
            )

            Spacer(Modifier.height(18.dp))

            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp)
                ) {
                    Text(
                        "রিপোর্টের বিবরণ",
                        style = MaterialTheme.typography.titleLarge
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(
                        "তারিখ: " + if (
                            state.period == ReportPeriod.DAILY
                        ) {
                            SimpleDateFormat(
                                "dd-MM-yyyy",
                                Locale("bn", "BD")
                            ).format(Date())
                        } else {
                            SimpleDateFormat(
                                "MMMM yyyy",
                                Locale("bn", "BD")
                            ).format(Date())
                        }
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        "আয় থেকে খরচ বাদ দিয়ে লাভ বা ক্ষতি হিসাব করা হয়েছে।"
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                "নোট: এই রিপোর্টে সংরক্ষিত আয় ও খরচের লেনদেন গণনা করা হয়। " +
                    "বাকি আদায় ও সরবরাহকারীকে পরিশোধ আলাদা হিসাব হিসেবে থাকে।",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun ReportCard(
    title: String,
    amount: String,
    highlight: Boolean = false
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium
            )

            Text(
                amount,
                style = MaterialTheme.typography.titleLarge,
                color = if (highlight)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun formatTaka(poisha: Long): String {
    return "৳ " + BigDecimal.valueOf(poisha)
        .movePointLeft(2)
        .setScale(2, RoundingMode.HALF_UP)
        .toPlainString()
}
