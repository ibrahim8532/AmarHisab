
package com.amarhisab.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                DashboardScreen()
            }
        }
    }
}

@Composable
fun DashboardScreen() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(
                text = "আমার হিসাব",
                fontSize = 28.sp,
                style = MaterialTheme.typography.headlineMedium
            )

            Text(
                text = "আপনার ব্যবসার হিসাব এক জায়গায়",
                fontSize = 14.sp
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "হিসাবের সারাংশ",
                style = MaterialTheme.typography.titleLarge
            )

            Spacer(modifier = Modifier.height(12.dp))

            SummaryCard("মোট আয়", "৳ 0.00")
            SummaryCard("মোট খরচ", "৳ 0.00")
            SummaryCard("বর্তমান ব্যালেন্স", "৳ 0.00")
            SummaryCard("মোট বাকি ও ধার", "৳ 0.00")

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "দ্রুত হিসাব",
                style = MaterialTheme.typography.titleLarge
            )

            Spacer(modifier = Modifier.height(12.dp))

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "আয় ও খরচ",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text("আয় যোগ করুন")
                    Text("খরচ যোগ করুন")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "অন্যান্য হিসাব",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text("কাস্টমারের হিসাব")
                    Text("বাকি ও ধার")
                    Text("দৈনিক রিপোর্ট")
                    Text("মাসিক রিপোর্ট")
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Amar Hisab • বাংলাদেশি টাকা (৳)",
                modifier = Modifier.align(Alignment.CenterHorizontally),
                fontSize = 12.sp
            )
        }
    }
}

@Composable
fun SummaryCard(title: String, amount: String) {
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
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(amount, style = MaterialTheme.typography.titleLarge)
        }
    }
}
