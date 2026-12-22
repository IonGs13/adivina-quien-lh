package com.jugador.adivinaquien.ui.theme

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.compose.material3.Typography
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import java.io.File

// Temas visuales de la app. Cada hermano puede agregar el suyo
// sumando una entrada a Temas.lista; la elección se guarda en
// el teléfono (SharedPreferences) y es solo local: no viaja
// por la red ni cambia el protocolo del juego.
data class TemaApp(
    val id: String,
    val nombre: String,
    val background: Color,
    val fondoSecundario: Color,
    val surface: Color,
    val primary: Color,
    val onPrimary: Color,
    val secondary: Color,
    val onSecondary: Color,
    val border: Color,
    val text: Color,
    val textSecondary: Color,
    val buttonRadiusDp: Int,
    val cardRadiusDp: Int,
    val cardBorderWidthDp: Int,
    val skewDeg: Float,
    val eliminatedAlpha: Float,
    val gridColumns: Int,
    val usarSansForgetica: Boolean
)

object Temas {
    // El tema de siempre, tal como se veía la app.
    val Normal = TemaApp(
        id = "normal",
        nombre = "Normal",
        background = Color(0xFF121622),
        fondoSecundario = Color(0xFF181E2E),
        surface = Color(0xFF1E2638),
        primary = Color(0xFF8B5CF6),
        onPrimary = Color.White,
        secondary = Color(0xFF10B981),
        onSecondary = Color(0xFF06281D),
        border = Color(0xFFF5C451),
        text = Color(0xFFF2F4FA),
        textSecondary = Color(0xFFAEB8CC),
        buttonRadiusDp = 16,
        cardRadiusDp = 14,
        cardBorderWidthDp = 1,
        skewDeg = 0f,
        eliminatedAlpha = 0.35f,
        gridColumns = 4,
        usarSansForgetica = false
    )

    // Tema personal de Jony, con sus valores exactos.
    val SansTill = TemaApp(
        id = "mi_tema",
        nombre = "SansTill",
        background = Color(0xFF0F131D),
        fondoSecundario = Color(0xFF000000),
        surface = Color(0xFF000000),
        primary = Color(0xFF818E96),
        onPrimary = Color(0xFF000000),
        secondary = Color(0xFFFFFFFF),
        onSecondary = Color(0xFF000000),
        border = Color(0xFF8D9FBA),
        text = Color(0xFF616161),
        textSecondary = Color(0xFF4F4F4F),
        buttonRadiusDp = 0,
        cardRadiusDp = 0,
        cardBorderWidthDp = 3,
        skewDeg = -7f,
        eliminatedAlpha = 0.1f,
        gridColumns = 5,
        usarSansForgetica = true
    )

    val lista: List<TemaApp> = listOf(Normal, SansTill)

    var actual: TemaApp by mutableStateOf(Normal)
        private set

    // Fuente Sans Forgetica (RMIT, CC BY-NC) cargada desde assets.
    var fuenteForgetica: FontFamily? = null
        private set

    fun cargar(context: Context, prefs: SharedPreferences) {
        val id = prefs.getString("tema", Normal.id)
        actual = lista.firstOrNull { it.id == id } ?: Normal
        if (fuenteForgetica == null) {
            fuenteForgetica = cargarFuente(context)
        }
    }

    fun aplicar(prefs: SharedPreferences, tema: TemaApp) {
        actual = tema
        prefs.edit().putString("tema", tema.id).apply()
    }

    // La fuente viaja en assets como texto base64 (el repo se
    // sube como texto); se decodifica una vez a la caché.
    private fun cargarFuente(context: Context): FontFamily? {
        return try {
            val destino = File(context.cacheDir, "SansForgetica-Regular.otf")
            if (!destino.exists() || destino.length() == 0L) {
                val base64 = context.assets
                    .open("fonts/sans_forgetica.b64")
                    .bufferedReader().readText()
                destino.writeBytes(Base64.decode(base64, Base64.DEFAULT))
            }
            FontFamily(Font(destino))
        } catch (e: Exception) {
            null
        }
    }

    // Tipografía del tema: Sans Forgetica con inclinación
    // (aproxima el skewX de -7 grados sin romper el layout).
    fun tipografia(tema: TemaApp): Typography {
        val base = Typography()
        if (!tema.usarSansForgetica) return base
        val familia = fuenteForgetica ?: FontFamily.Cursive
        fun estilo(s: TextStyle): TextStyle =
            s.copy(fontFamily = familia, fontStyle = FontStyle.Italic)
        return Typography(
            displayLarge = estilo(base.displayLarge),
            displayMedium = estilo(base.displayMedium),
            displaySmall = estilo(base.displaySmall),
            headlineLarge = estilo(base.headlineLarge),
            headlineMedium = estilo(base.headlineMedium),
            headlineSmall = estilo(base.headlineSmall),
            titleLarge = estilo(base.titleLarge),
            titleMedium = estilo(base.titleMedium),
            titleSmall = estilo(base.titleSmall),
            bodyLarge = estilo(base.bodyLarge),
            bodyMedium = estilo(base.bodyMedium),
            bodySmall = estilo(base.bodySmall),
            labelLarge = estilo(base.labelLarge),
            labelMedium = estilo(base.labelMedium),
            labelSmall = estilo(base.labelSmall)
        )
    }
}
