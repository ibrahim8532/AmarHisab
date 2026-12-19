
package com.amarhisab.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private data class BusinessTypeOption(
    val title: String,
    val key: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

@Composable
fun BusinessSetupScreen(
    onCreateBusiness: suspend (String, String) -> Boolean
) {
    val options = listOf(
    BusinessTypeOption("মুদি / দোকান", "SHOP", Icons.Default.Store),
    BusinessTypeOption("ফেরি / মোবাইল ব্যবসা", "MOBILE_VENDOR", Icons.Default.DirectionsWalk),
    BusinessTypeOption("অনলাইন ব্যবসা", "ONLINE", Icons.Default.ShoppingCart),
    BusinessTypeOption("খাবার / রেস্টুরেন্ট", "RESTAURANT", Icons.Default.Restaurant),
    BusinessTypeOption("সার্ভিস / উৎপাদন", "SERVICE", Icons.Default.Build),
    BusinessTypeOption("অন্যান্য ব্যবসা", "OTHER", Icons.Default.Business)
)

    var selectedType by remember { mutableStateOf(1) }
    var businessName by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val green = Color(0xFF087A50)
    val darkGreen = Color(0xFF064E3B)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF7FBF8))
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))

        Icon(
            Icons.Default.Storefront,
            contentDescription = null,
            tint = green,
            modifier = Modifier.size(66.dp)
        )

        Spacer(Modifier.height(12.dp))

        Text(
            "আপনার ব্যবসা সেটআপ করুন",
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold,
            color = darkGreen,
            textAlign = TextAlign.Center
        )

        Text(
            "আপনার ব্যবসার ধরন নির্বাচন করুন",
            color = Color(0xFF64756B),
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 20.dp)
        )

        options.chunked(2).forEach { rowOptions ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowOptions.forEach { option ->
                    val index = options.indexOf(option)
                    val selected = selectedType == index

                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .height(112.dp)
                            .clickable { selectedType = index },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected)
                                Color(0xFFE1F3E8) else Color.White
                        ),
                        border = if (selected)
                            androidx.compose.foundation.BorderStroke(
                                2.dp, green
                            ) else null
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                option.icon,
                                contentDescription = null,
                                tint = if (selected) green else darkGreen,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                option.title,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                color = darkGreen
                            )
                        }
                    }
                }
                if (rowOptions.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        Spacer(Modifier.height(8.dp))

        Text(
            "আপনার ব্যবসার নাম লিখুন",
            modifier = Modifier.fillMaxWidth(),
            fontWeight = FontWeight.Bold,
            color = darkGreen
        )

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = businessName,
            onValueChange = {
                businessName = it
                errorText = ""
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("যেমন: মোলা সিঙ্গারা") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text
            )
        )

        if (errorText.isNotBlank()) {
            Text(
                errorText,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        Spacer(Modifier.height(22.dp))

        Button(
            onClick = {
                val name = businessName.trim()
                if (name.isBlank()) {
                    errorText = "ব্যবসার নাম লিখুন"
                } else if (!saving) {
                    saving = true
                    errorText = ""
                    scope.launch {
                        val success = onCreateBusiness(
    name,
    options[selectedType].key
)
                        saving = false
                        if (!success) {
                            errorText = "ব্যবসা তৈরি হয়নি। আবার চেষ্টা করুন।"
                        }
                    }
                }
            },
            enabled = !saving,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = green
            )
        ) {
            if (saving) {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Text(
                    "ব্যবসা তৈরি করুন",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            "আপনার ব্যবসার হিসাব এখন থেকে সহজেই রাখুন",
            color = Color(0xFF718477),
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}
