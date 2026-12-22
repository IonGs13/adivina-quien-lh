package com.jugador.adivinaquien

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.Modifier
import com.jugador.adivinaquien.ui.AdivinaQuienApp
import com.jugador.adivinaquien.ui.theme.Temas

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("adivinaquien", Context.MODE_PRIVATE)
        Temas.cargar(this, prefs)
        setContent {
            val tema = Temas.actual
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
                    Box(modifier = Modifier.safeDrawingPadding()) {
                        AdivinaQuienApp()
                    }
                }
            }
        }
    }
}
