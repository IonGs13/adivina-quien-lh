package com.jugador.adivinaquien.game

import com.jugador.adivinaquien.data.models.Character
import com.jugador.adivinaquien.data.models.GamePhase
import com.jugador.adivinaquien.data.models.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameEngineTest {

    private val players = listOf(
        Player("p1", "Ana", isHost = true),
        Player("p2", "Luis", isHost = false),
        Player("p3", "Marta", isHost = false)
    )

    private val characters = (1..6).map {
        Character("c$it", "Personaje $it", "categories/test/c$it.webp", "test")
    }

    private fun newEngine() = GameEngine(players, characters, Random(42))

    // Todos eligen personaje para su jugador asignado.
    private fun assignAll(engine: GameEngine) {
        players.forEachIndexed { index, player ->
            assertTrue(engine.chooseSecret(player.id, characters[index].id))
        }
    }

    @Test
    fun `nadie se elige el personaje a si mismo`() {
        val engine = newEngine()
        players.forEach { player ->
            assertNotEquals(player.id, engine.targetFor(player.id))
        }
    }

    @Test
    fun `un personaje puede ser secreto de dos jugadores`() {
        // Permitir repetidos evita que un rechazo revele
        // el personaje secreto de otro jugador.
        val engine = newEngine()
        assertTrue(engine.chooseSecret("p1", "c1"))
        assertTrue(engine.chooseSecret("p2", "c1"))
    }

    @Test
    fun `cuando todos eligen empieza el juego`() {
        val engine = newEngine()
        assignAll(engine)
        assertEquals(GamePhase.GAMEPLAY, engine.phase)
    }

    @Test
    fun `si adivina mal no pasa nada y puede seguir intentando`() {
        val engine = newEngine()
        assignAll(engine)
        val secret = engine.secretFor("p1")!!
        val wrong = characters.first { it.id != secret }.id

        assertEquals(GuessResult.WRONG, engine.guess("p1", wrong))
        assertNull(engine.winnerId)
        assertEquals(GamePhase.GAMEPLAY, engine.phase)
        // Y después puede acertar y ganar.
        assertEquals(GuessResult.CORRECT, engine.guess("p1", secret))
        assertEquals("p1", engine.winnerId)
        assertEquals(GamePhase.GAME_OVER, engine.phase)
    }

    @Test
    fun `los descartados son privados de cada jugador`() {
        val engine = newEngine()
        assignAll(engine)
        engine.toggleEliminated("p1", "c4")
        assertTrue("c4" in engine.eliminatedFor("p1"))
        assertFalse("c4" in engine.eliminatedFor("p2"))
    }

    @Test
    fun `se puede repetir la partida sin reiniciar`() {
        val engine = newEngine()
        assignAll(engine)
        engine.guess("p1", engine.secretFor("p1")!!)
        engine.reset()
        assertEquals(GamePhase.CHARACTER_ASSIGNMENT, engine.phase)
        assertNull(engine.winnerId)
        assertNull(engine.secretFor("p1"))
    }
}
