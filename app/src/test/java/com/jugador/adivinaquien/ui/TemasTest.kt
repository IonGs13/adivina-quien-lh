package com.jugador.adivinaquien.ui

import androidx.compose.ui.graphics.Color
import com.jugador.adivinaquien.ui.theme.Temas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Base64

class TemasTest {
    @Test
    fun sansTillConservaLosValoresDeJony() {
        val tema = Temas.SansTill
        assertEquals("mi_tema", tema.id)
        assertEquals("SansTill", tema.nombre)
        assertEquals(Color(0xFFF3EDE2), tema.background)
        assertEquals(Color(0xFFFFFCF7), tema.surface)
        assertEquals(Color(0xFFC4A265), tema.primary)
        assertEquals(Color(0xFF4A3520), tema.text)
        assertEquals(14, tema.buttonRadiusDp)
        assertEquals(16, tema.cardRadiusDp)
        assertEquals(2, tema.cardBorderWidthDp)
        assertEquals(0.35f, tema.eliminatedAlpha)
        assertEquals(5, tema.gridColumns)
        assertTrue(tema.usarSansForgetica)
        assertTrue(tema.esSansTill)
    }

    @Test
    fun neutralConservaSusValores() {
        val tema = Temas.Neutral
        assertEquals("neutral", tema.id)
        assertEquals("Neutral", tema.nombre)
        assertEquals(Color(0xFFF2F4F7), tema.background)
        assertEquals(Color(0xFFFFFFFF), tema.surface)
        assertEquals(Color(0xFF5B7A99), tema.primary)
        assertEquals(Color(0xFF1F2933), tema.text)
        assertEquals(14, tema.buttonRadiusDp)
        assertEquals(14, tema.cardRadiusDp)
        assertEquals(4, tema.gridColumns)
        assertTrue(tema.esClaro)
        // Neutral sigue primero en la lista de Ajustes.
        assertEquals(Temas.Neutral, Temas.lista.first())
    }

    @Test
    fun moranaEsElTemaPorDefecto() {
        val tema = Temas.Morana
        assertEquals("morana", tema.id)
        assertEquals("Morana", tema.nombre)
        assertEquals(Color(0xFF120735), tema.background)
        assertEquals(Color(0xFF1B0B45), tema.surface)
        assertEquals(Color(0xFF7C3AED), tema.primary)
        assertEquals(Color(0xFFFFFFFF), tema.onPrimary)
        assertEquals(Color(0xFFA78BFA), tema.border)
        assertEquals(Color(0xFFEDE9FE), tema.text)
        assertEquals(18, tema.buttonRadiusDp)
        assertEquals(18, tema.cardRadiusDp)
        assertEquals(1, tema.cardBorderWidthDp)
        assertEquals(4, tema.gridColumns)
        assertTrue(tema.esMorana)
        // Sin elección guardada se ve Morana; quien ya
        // eligió otro tema conserva el suyo.
        assertEquals(Temas.Morana, Temas.porDefecto)
    }

    @Test
    fun diezDiecisieteConservaSusColores() {
        val tema = Temas.DiezDiecisiete
        assertEquals("10_17", tema.id)
        assertEquals("10/17", tema.nombre)
        assertEquals(Color(0xFF0A0C0B), tema.background)
        assertEquals(Color(0xFF101312), tema.surface)
        assertEquals(Color(0xFF0E9F6E), tema.primary)
        assertEquals(Color(0xFF12B981), tema.border)
        assertEquals(Color(0xFFC7CDD1), tema.secondary)
        // Dorado pálido solo para turno y ganador.
        assertEquals(Color(0xFFD9C58A), tema.colorTurno)
        assertEquals(6, tema.buttonRadiusDp)
        assertEquals(6, tema.cardRadiusDp)
        assertEquals(2, tema.cardBorderWidthDp)
        assertEquals(4, tema.gridColumns)
        assertTrue(tema.fondoTexturizado)
        assertEquals("fonts/ninja_naruto.b64", tema.fuenteAsset)
    }

    @Test
    fun plushConservaLosValoresDeJony() {
        val tema = Temas.Plush
        assertEquals("plush", tema.id)
        assertEquals("Plush", tema.nombre)
        assertEquals(Color(0xFFD699FF), tema.background)
        assertEquals(Color(0xFFFF8AF1), tema.surface)
        assertEquals(Color(0xFF00FFFF), tema.primary)
        assertEquals(Color(0xFF0000FF), tema.onPrimary)
        assertEquals(Color(0xFFA800EB), tema.secondary)
        assertEquals(Color(0xFF00FFFF), tema.border)
        assertEquals(Color(0xFF3F0069), tema.text)
        assertEquals(Color(0xFF0000FF), tema.textSecondary)
        assertEquals(26, tema.buttonRadiusDp)
        assertEquals(26, tema.cardRadiusDp)
        assertEquals(4, tema.cardBorderWidthDp)
        assertEquals(0.76f, tema.eliminatedAlpha)
        assertEquals(5, tema.gridColumns)
        assertTrue(tema.esPeluche)
        assertTrue(tema.esClaro)
    }

    @Test
    fun bosqueConservaSusValores() {
        val tema = Temas.Bosque
        assertEquals("bosque", tema.id)
        assertEquals("Bosque", tema.nombre)
        assertEquals(Color(0xFF0A2116), tema.background)
        assertEquals(Color(0xFF173B2A), tema.surface)
        assertEquals(Color(0xFFC9A227), tema.primary)
        assertEquals(Color(0xFFD4AF37), tema.border)
        assertEquals(Color(0xFFF2F7ED), tema.text)
        assertEquals(16, tema.buttonRadiusDp)
        assertEquals(16, tema.cardRadiusDp)
        assertEquals(1, tema.cardBorderWidthDp)
        assertEquals(4, tema.gridColumns)
        assertTrue(tema.esBosque)
    }

    @Test
    fun listaDeTemasEnOrden() {
        assertEquals(
            listOf("Neutral", "SansTill", "10/17", "Plush", "Morana", "Bosque"),
            Temas.lista.map { it.nombre }
        )
    }

    @Test
    fun texturasPelucheDelPrototipoEstanDentroYValidas() {
        // Prototipo 4.1: texturas de peluche como imagen para
        // la pantalla de inicio con Plush, dentro de la app.
        val dir = listOf(
            File("src/main/assets/texturas"),
            File("app/src/main/assets/texturas")
        ).firstOrNull { it.isDirectory }
            ?: error("No se encontró la carpeta de texturas")
        listOf("fondo", "cian", "rosa", "rosa_claro", "campo")
            .forEach { nombre ->
                val archivo = File(dir, "plush_$nombre.webp.b64")
                assertTrue("Falta la textura $nombre", archivo.isFile)
                val bytes = Base64.getMimeDecoder()
                    .decode(archivo.readText())
                assertTrue(
                    "La textura $nombre está vacía",
                    bytes.size > 1000
                )
                // Cabecera WebP: RIFF....WEBP
                assertEquals(
                    "RIFF",
                    String(bytes.copyOfRange(0, 4), Charsets.US_ASCII)
                )
                assertEquals(
                    "WEBP",
                    String(bytes.copyOfRange(8, 12), Charsets.US_ASCII)
                )
            }
    }
}
