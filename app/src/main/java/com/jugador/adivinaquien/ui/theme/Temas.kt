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
    val usarSansForgetica: Boolean,
    // Tema claro: usa el esquema claro de Material para que
    // diálogos y menús también se vean claros.
    val esClaro: Boolean = false,
    // Acento para turno y ganador. Si no se define, se usa
    // el color de borde del tema.
    val acentoTurno: Color? = null,
    // Fondo con textura sutil (rayas diagonales tipo fibra
    // de carbono), dibujada en código sin imágenes.
    val fondoTexturizado: Boolean = false,
    // Fuente propia del tema: archivo base64 en assets/fonts
    // y nombre del archivo ya decodificado en la caché.
    val fuenteAsset: String? = null,
    val fuenteArchivo: String? = null,
    val fuenteInclinada: Boolean = false,
    // Tema peluche textil: costura punteada, sombras suaves
    // y textura de tela, dibujado en código sin imágenes.
    val esPeluche: Boolean = false,
    // Tema Morana: noche morada con cúpula de cristal,
    // estrellas, plantas y luces de ciudad, dibujado en
    // código sin imágenes; letra serif elegante y botón
    // principal en degradado morado a violeta.
    val esMorana: Boolean = false,
    // Tema Bosque de Jahir: verdes oscuros con dorado,
    // luna, luciérnagas y pinos dibujados en código
    // sin imágenes.
    val esBosque: Boolean = false,
    // Tema SansTill estilo porcelana marfil y dorado antiguo,
    // con relieve 3D y esquinas ornamentadas, dibujado en código.
    val esSansTill: Boolean = false
) {
    val colorTurno: Color get() = acentoTurno ?: border
}

object Temas {
    // Tema simple, neutral y moderno. Quien ya eligió un
    // tema conserva su elección guardada.
    val Neutral = TemaApp(
        id = "neutral",
        nombre = "Neutral",
        background = Color(0xFFF2F4F7),
        fondoSecundario = Color(0xFFE6EAF0),
        surface = Color(0xFFFFFFFF),
        primary = Color(0xFF5B7A99),
        onPrimary = Color(0xFFFFFFFF),
        secondary = Color(0xFF3E5C76),
        onSecondary = Color(0xFFFFFFFF),
        border = Color(0xFF93A7BC),
        text = Color(0xFF1F2933),
        textSecondary = Color(0xFF5F6B7A),
        buttonRadiusDp = 14,
        cardRadiusDp = 14,
        cardBorderWidthDp = 1,
        skewDeg = 0f,
        eliminatedAlpha = 0.3f,
        gridColumns = 4,
        usarSansForgetica = false,
        esClaro = true,
        acentoTurno = Color(0xFF5B7A99)
    )

    // Tema personal de Jony, ahora con estilo porcelana
    // marfil y dorado antiguo, manteniendo la fuente
    // Sans Forgetica y 5 columnas.
    val SansTill = TemaApp(
        id = "mi_tema",
        nombre = "SansTill",
        background = Color(0xFFF3EDE2),
        fondoSecundario = Color(0xFFE5DBC9),
        surface = Color(0xFFFFFCF7),
        primary = Color(0xFFC4A265),
        onPrimary = Color(0xFF4A351E),
        secondary = Color(0xFFD6BC8B),
        onSecondary = Color(0xFF3F2D18),
        border = Color(0xFFC2A064),
        text = Color(0xFF4A3520),
        textSecondary = Color(0xFF7A6448),
        buttonRadiusDp = 14,
        cardRadiusDp = 16,
        cardBorderWidthDp = 2,
        skewDeg = -7f,
        eliminatedAlpha = 0.35f,
        gridColumns = 5,
        usarSansForgetica = true,
        esClaro = true,
        esSansTill = true,
        fuenteAsset = "fonts/sans_forgetica.b64",
        fuenteArchivo = "SansForgetica-Regular.otf",
        fuenteInclinada = true
    )

    // Auto de lujo deportivo: negro texturizado, verde
    // metálico, gris cromo y dorado pálido solo en turno
    // y ganador. Fuente Ninja Naruto (de fans, por sk89q).
    val DiezDiecisiete = TemaApp(
        id = "10_17",
        nombre = "10/17",
        background = Color(0xFF0A0C0B),
        fondoSecundario = Color(0xFF141816),
        surface = Color(0xFF101312),
        primary = Color(0xFF0E9F6E),
        onPrimary = Color(0xFF03130C),
        secondary = Color(0xFFC7CDD1),
        onSecondary = Color(0xFF101312),
        border = Color(0xFF12B981),
        text = Color(0xFFE8ECEA),
        textSecondary = Color(0xFF9AA5A0),
        buttonRadiusDp = 6,
        cardRadiusDp = 6,
        cardBorderWidthDp = 2,
        skewDeg = 0f,
        eliminatedAlpha = 0.25f,
        gridColumns = 4,
        usarSansForgetica = false,
        acentoTurno = Color(0xFFD9C58A),
        fondoTexturizado = true,
        fuenteAsset = "fonts/ninja_naruto.b64",
        fuenteArchivo = "njnaruto.ttf"
    )

    // Peluche textil, con los valores exactos de Jony:
    // lila, rosa y cian, todo muy redondeado, tablero de
    // 5 columnas y fuente normal del teléfono.
    val Plush = TemaApp(
        id = "plush",
        nombre = "Plush",
        background = Color(0xFFD699FF),
        fondoSecundario = Color(0xFFE8BFFF),
        surface = Color(0xFFFF8AF1),
        primary = Color(0xFF00FFFF),
        onPrimary = Color(0xFF0000FF),
        secondary = Color(0xFFA800EB),
        onSecondary = Color(0xFFFFFFFF),
        border = Color(0xFF00FFFF),
        text = Color(0xFF3F0069),
        textSecondary = Color(0xFF0000FF),
        buttonRadiusDp = 26,
        cardRadiusDp = 26,
        cardBorderWidthDp = 4,
        skewDeg = 0f,
        eliminatedAlpha = 0.76f,
        gridColumns = 5,
        usarSansForgetica = false,
        esClaro = true,
        esPeluche = true
    )

    // Morana, el tema de Erick: azul marino oscuro con
    // cúpula de cristal y estrellas, plantas en las
    // esquinas y luces de ciudad moradas y violetas.
    // Letra serif elegante, bordes finos morados y
    // tablero de 4 columnas como el de siempre.
    val Morana = TemaApp(
        id = "morana",
        nombre = "Morana",
        background = Color(0xFF120735),
        fondoSecundario = Color(0xFF070218),
        surface = Color(0xFF1B0B45),
        primary = Color(0xFF7C3AED),
        onPrimary = Color(0xFFFFFFFF),
        secondary = Color(0xFFA78BFA),
        onSecondary = Color(0xFF1E1040),
        border = Color(0xFFA78BFA),
        text = Color(0xFFEDE9FE),
        textSecondary = Color(0xFFB7A6E8),
        buttonRadiusDp = 18,
        cardRadiusDp = 18,
        cardBorderWidthDp = 1,
        skewDeg = 0f,
        eliminatedAlpha = 0.3f,
        gridColumns = 4,
        usarSansForgetica = false,
        acentoTurno = Color(0xFFC084FC),
        esMorana = true
    )

    // Bosque, el tema de Jahir: verdes oscuros elegantes
    // con dorado, que combina con el marco dorado de las
    // tarjetas. Tablero de 4 columnas como el de siempre.
    val Bosque = TemaApp(
        id = "bosque",
        nombre = "Bosque",
        background = Color(0xFF0A2116),
        fondoSecundario = Color(0xFF1B4332),
        surface = Color(0xFF173B2A),
        primary = Color(0xFFC9A227),
        onPrimary = Color(0xFF1A1200),
        secondary = Color(0xFF95D5B2),
        onSecondary = Color(0xFF0A2116),
        border = Color(0xFFD4AF37),
        text = Color(0xFFF2F7ED),
        textSecondary = Color(0xFFB7D8C2),
        buttonRadiusDp = 16,
        cardRadiusDp = 16,
        cardBorderWidthDp = 1,
        skewDeg = 0f,
        eliminatedAlpha = 0.3f,
        gridColumns = 4,
        usarSansForgetica = false,
        acentoTurno = Color(0xFFD4AF37),
        esBosque = true
    )

    val lista: List<TemaApp> =
        listOf(Neutral, SansTill, DiezDiecisiete, Plush, Morana, Bosque)

    // Morana es el tema por defecto si no hay elección
    // guardada; quien ya eligió otro tema conserva el suyo.
    val porDefecto: TemaApp = Morana

    var actual: TemaApp by mutableStateOf(porDefecto)
        private set

    // Fuentes propias ya cargadas, por id de tema.
    private val fuentes = mutableMapOf<String, FontFamily?>()

    fun cargar(context: Context, prefs: SharedPreferences) {
        val id = prefs.getString("tema", porDefecto.id)
        // Un id viejo que ya no existe (p. ej. "normal" de la
        // 3.0) cae al tema por defecto, Morana.
        actual = lista.firstOrNull { it.id == id } ?: porDefecto
        lista.forEach { tema ->
            if (tema.fuenteAsset != null && tema.id !in fuentes) {
                fuentes[tema.id] = cargarFuente(context, tema)
            }
        }
    }

    fun aplicar(prefs: SharedPreferences, tema: TemaApp) {
        actual = tema
        prefs.edit().putString("tema", tema.id).apply()
    }

    // Las fuentes viajan en assets como texto base64 (el repo
    // se sube como texto); se decodifican una vez a la caché.
    private fun cargarFuente(context: Context, tema: TemaApp): FontFamily? {
        val asset = tema.fuenteAsset ?: return null
        val archivo = tema.fuenteArchivo ?: return null
        return try {
            val destino = File(context.cacheDir, archivo)
            if (!destino.exists() || destino.length() == 0L) {
                val base64 = context.assets
                    .open(asset)
                    .bufferedReader().readText()
                destino.writeBytes(Base64.decode(base64, Base64.DEFAULT))
            }
            FontFamily(Font(destino))
        } catch (e: Exception) {
            null
        }
    }

    // Tipografía del tema. SansTill usa Sans Forgetica con
    // inclinación (aproxima su skewX de -7 grados sin romper
    // el layout); 10/17 usa Ninja Naruto tal cual; Morana
    // usa la serif elegante del teléfono, tipo portada de
    // libro. Si la fuente no cargó, SansTill cae a cursiva
    // y 10/17 a la fuente normal del teléfono.
    fun tipografia(tema: TemaApp): Typography {
        val base = Typography()
        if (tema.esMorana) {
            fun serif(s: TextStyle): TextStyle =
                s.copy(fontFamily = FontFamily.Serif)
            return Typography(
                displayLarge = serif(base.displayLarge),
                displayMedium = serif(base.displayMedium),
                displaySmall = serif(base.displaySmall),
                headlineLarge = serif(base.headlineLarge),
                headlineMedium = serif(base.headlineMedium),
                headlineSmall = serif(base.headlineSmall),
                titleLarge = serif(base.titleLarge),
                titleMedium = serif(base.titleMedium),
                titleSmall = serif(base.titleSmall),
                bodyLarge = serif(base.bodyLarge),
                bodyMedium = serif(base.bodyMedium),
                bodySmall = serif(base.bodySmall),
                labelLarge = serif(base.labelLarge),
                labelMedium = serif(base.labelMedium),
                labelSmall = serif(base.labelSmall)
            )
        }
        if (tema.fuenteAsset == null) return base
        val familia = fuentes[tema.id]
            ?: if (tema.usarSansForgetica) FontFamily.Cursive else return base
        fun estilo(s: TextStyle): TextStyle = s.copy(
            fontFamily = familia,
            fontStyle = if (tema.fuenteInclinada) {
                FontStyle.Italic
            } else {
                FontStyle.Normal
            }
        )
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
