package com.jugador.adivinaquien

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.jugador.adivinaquien.ui.AdivinaQuienApp

private val EsquemaOscuro = darkColorScheme(
    primary = Color(0xFF8B5CF6),
    onPrimary = Color.White,
    secondary = Color(0xFF10B981),
    onSecondary = Color(0xFF06281D),
    tertiary = Color(0xFFF5C451),
    background = Color(0xFF121622),
    onBackground = Color(0xFFF2F4FA),
    surface = Color(0xFF181E2E),
    onSurface = Color(0xFFF2F4FA),
    surfaceVariant = Color(0xFF232B40),
    onSurfaceVariant = Color(0xFFC7CEE0),
    outline = Color(0xFF3A4560)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = EsquemaOscuro) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier.safeDrawingPadding()
                    ) {
                        AdivinaQuienApp()
                    }
                }
            }
        }
    }
}
