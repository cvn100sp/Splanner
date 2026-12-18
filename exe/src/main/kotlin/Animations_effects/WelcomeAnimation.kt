package com.windows.splanner

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import io.github.alexzhirkevich.compottie.*

@Composable
fun WelcomeAnimation(
    modifier: Modifier = Modifier
) {
    val composition by rememberLottieComposition {
        val json = checkNotNull(
            Thread.currentThread()
                .contextClassLoader
                .getResourceAsStream("Lottie/Welcome.json")
        ) {
            "Welcome.json not found"
        }.bufferedReader().use { it.readText() }

        LottieCompositionSpec.JsonString(json)
    }

    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = Compottie.IterateForever
    )

    Image(
        painter = rememberLottiePainter(
            composition = composition,
            progress = { progress }
        ),
        contentDescription = "Welcome",
        modifier = modifier
    )
}