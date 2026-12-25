package com.talkingmilo.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

private val MiloColors = lightColorScheme(
    primary = Color(0xFFB4561B),
    secondaryContainer = Color(0xFFFFE0C2),
    surface = Color(0xFFFFF8F1),
    background = Color(0xFFFFF8F1),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = MiloColors) {
                MiloScreen()
            }
        }
    }
}
