package com.pyincc.pet

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.delay

/** Local static branding; app resources are initialized after this short splash. */
@Composable
internal fun PyinccStartup(content: @Composable () -> Unit) {
    var startupComplete by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!startupComplete) {
            delay(700L)
            startupComplete = true
        }
    }
    if (startupComplete) {
        content()
    } else {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            Image(
                painter = painterResource(R.drawable.pyincc_startup_background),
                contentDescription = "PYINCC",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
        }
    }
}
