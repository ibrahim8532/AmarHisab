
package com.amarhisab.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AmarHisabSplashScreen() {
    val deepGreen = Color(0xFF063D2E)
    val emerald = Color(0xFF087A50)
    val gold = Color(0xFFD4A84B)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF032C24),
                        deepGreen,
                        Color(0xFF07563C)
                    )
                )
            )
    ) {
        // Decorative background circles
        Box(
            modifier = Modifier
                .size(280.dp)
                .offset(x = 190.dp, y = (-90).dp)
                .clip(CircleShape)
                .background(Color(0x1800C987))
        )
        Box(
            modifier = Modifier
                .size(230.dp)
                .align(Alignment.BottomStart)
                .offset(x = (-110).dp, y = 70.dp)
                .clip(CircleShape)
                .background(Color(0x1AD4A84B))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 42.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.size(124.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(116.dp)
                            .clip(RoundedCornerShape(32.dp))
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Calculate,
                            contentDescription = "Amar Hisab calculator",
                            tint = emerald,
                            modifier = Modifier.size(76.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(gold),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Verified",
                            tint = Color.White,
                            modifier = Modifier.size(27.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                Text(
                    text = "Amar Hisab",
                    color = Color.White,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(7.dp))

                Text(
                    text = "আমার হিসাব",
                    color = Color(0xFFFFD978),
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "আপনার ব্যবসা, আপনার হিসাব",
                    color = Color(0xFFE0F2E9),
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center
                )
            }

            // Simple storefront illustration
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Storefront,
                    contentDescription = "Business shop",
                    tint = Color(0xFFFFD978),
                    modifier = Modifier.size(112.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "সহজ হিসাব • সুন্দর ভবিষ্যৎ",
                    color = Color(0xFFD8EDE2),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "বাংলাদেশের ছোট ব্যবসার বিশ্বস্ত সঙ্গী",
                    color = Color(0xFFB8D7C7),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
