package com.jugador.adivinaquien.ui

import androidx.compose.ui.graphics.Color
import com.jugador.adivinaquien.ui.theme.Temas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TemasTest {
    @Test
    fun sansTillConservaLosValoresDeJony() {
        val tema = Temas.SansTill
        assertEquals("mi_tema", tema.id)
        assertEquals("SansTill", tema.nombre)
        assertEquals(Color(0xFF0F131D), tema.background)
        assertEquals(Color(0xFF000000), tema.surface)
        assertEquals(Color(0xFF818E96), tema.primary)
        assertEquals(Color(0xFF616161), tema.text)
        assertEquals(0, tema.buttonRadiusDp)
        assertEquals(0, tema.cardRadiusDp)
        assertEquals(3, tema.cardBorderWidthDp)
        assertEquals(0.1f, tema.eliminatedAlpha)
        assertEquals(5, tema.gridColumns)
        assertTrue(tema.usarSansForgetica)
    }

    @Test
    fun normalConservaTableroDeCuatro() {
        assertEquals(4, Temas.Normal.gridColumns)
        assertTrue(Temas.lista.contains(Temas.Normal))
        assertTrue(Temas.lista.contains(Temas.SansTill))
    }
}
