package com.jugador.adivinaquien

import android.content.Context
import android.os.Bundle
import android.graphics.Color as ColorAndroid
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import com.jugador.adivinaquien.ui.AdivinaQuienApp
import com.jugador.adivinaquien.ui.theme.Temas

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Pantalla completa: la barra de arriba (hora, señal,
        // batería) se sigue viendo, pero transparente, sin la
        // franja gris; el fondo del tema llega hasta el borde.
        enableEdgeToEdge()
        val prefs = getSharedPreferences("adivinaquien", Context.MODE_PRIVATE)
        Temas.cargar(this, prefs)
        setContent {
            val tema = Temas.actual
            // Iconos de la barra legibles según el tema: oscuros
            // sobre temas claros, claros sobre temas oscuros.
            SideEffect {
                val estilo = if (tema.esClaro) {
                    SystemBarStyle.light(
                        ColorAndroid.TRANSPARENT, ColorAndroid.TRANSPARENT
                    )
                } else {
                    SystemBarStyle.dark(ColorAndroid.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = estilo,
                    navigationBarStyle = estilo
                )
            }
            // Neutral es claro: su esquema también, para que
            // diálogos y menús no salgan oscuros.
            val esquema = if (tema.esClaro) {
                lightColorScheme(
                primary = tema.primary,
                onPrimary = tema.onPrimary,
                secondary = tema.secondary,
                onSecondary = tema.onSecondary,
                tertiary = tema.border,
                background = tema.background,
                onBackground = tema.text,
                surface = tema.surface,
                onSurface = tema.text,
                surfaceVariant = tema.surface,
                onSurfaceVariant = tema.textSecondary,
                outline = tema.border
                )
            } else {
                darkColorScheme(
                primary = tema.primary,
                onPrimary = tema.onPrimary,
                secondary = tema.secondary,
                onSecondary = tema.onSecondary,
                tertiary = tema.border,
                background = tema.background,
                onBackground = tema.text,
                surface = tema.surface,
                onSurface = tema.text,
                surfaceVariant = tema.surface,
                onSurfaceVariant = tema.textSecondary,
                outline = tema.border
                )
            }
            MaterialTheme(
                colorScheme = esquema,
                typography = Temas.tipografia(tema)
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AdivinaQuienApp()
                    }
                }
            }
        }
    }
}
