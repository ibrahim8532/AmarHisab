
package com.amarhisab.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                AmarHisabDashboard()
            }
        }
    }
}

@Composable
fun AmarHisabDashboard() {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "আমার হিসাব",
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }
    ) { padding ->

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            item {
                Text(
                    text = "ড্যাশবোর্ড",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(
                            text = "বর্তমান ব্যালেন্স",
                            color = MaterialTheme.colorScheme.onPrimary
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "৳ ০.০০",
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SummaryCard(
                        title = "মোট আয়",
                        amount = "৳ ০.০০",
                        modifier = Modifier.weight(1f)
                    )

                    SummaryCard(
                        title = "মোট খরচ",
                        amount = "৳ ০.০০",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Text(
                    text = "দ্রুত কাজ",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionCard("➕  নতুন আয় যোগ করুন")
                    QuickActionCard("➖  নতুন খরচ যোগ করুন")
                    QuickActionCard("👤  কাস্টমার হিসাব")
                    QuickActionCard("📒  বাকি ও ধার হিসাব")
                }
            }

            item {
                Text(
                    text = "সাম্প্রতিক লেনদেন",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "এখনো কোনো লেনদেন যোগ করা হয়নি।",
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SummaryCard(
    title: String,
    amount: String,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(text = title)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = amount,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun QuickActionCard(title: String) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = title,
            modifier = Modifier.padding(18.dp),
            fontSize = 16.sp
        )
    }
}
