
package com.amarhisab.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource

@Composable
fun AmarHisabSplashScreen() {
    Image(
        painter = painterResource(
            id = R.drawable.amar_hisab_splash
        ),
        contentDescription = "Amar Hisab Splash Screen",
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop
    )
}
