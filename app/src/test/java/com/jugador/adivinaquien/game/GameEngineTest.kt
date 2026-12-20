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

    // Con semilla fija el azar siempre sale igual, pero las
    // pruebas leen currentTurnPlayerId en vez de suponer a
    // quién le tocó el primer turno.
    private fun newEngine(
        enginePlayers: List<Player> = players,
        enforceTurns: Boolean = true
    ) = GameEngine(enginePlayers, characters, Random(42), enforceTurns)

    // Todos eligen personaje para su jugador asignado.
    private fun assignAll(
        engine: GameEngine,
        enginePlayers: List<Player> = players
    ) {
        enginePlayers.forEachIndexed { index, player ->
            assertTrue(engine.chooseSecret(player.id, characters[index].id))
        }
    }

    // Motor ya en la etapa de adivinar, con su primer turno dado.
    private fun engineInGameplay(): GameEngine {
        val engine = newEngine()
        assignAll(engine)
        assertEquals(GamePhase.GAMEPLAY, engine.phase)
        return engine
    }

    // El jugador que sigue después de este en el orden de turnos.
    private fun nextAfter(engine: GameEngine, playerId: String): String {
        val order = engine.turnOrder
        return order[(order.indexOf(playerId) + 1) % order.size]
    }

    // Pasa los turnos de los demás hasta que le toque a este jugador.
    private fun passUntilTurnOf(engine: GameEngine, playerId: String) {
        var guard = 0
        while (engine.currentTurnPlayerId != playerId && guard < 10) {
            assertTrue(engine.passTurn(engine.currentTurnPlayerId!!))
            guard++
        }
        assertEquals(playerId, engine.currentTurnPlayerId)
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
    fun `cuando todos eligen empieza el juego con un primer turno`() {
        val engine = engineInGameplay()
        // El primer turno es al azar, pero tiene que ser de
        // uno de los jugadores y estar en el orden de turnos.
        assertTrue(engine.currentTurnPlayerId!! in players.map { it.id })
        assertEquals(players.map { it.id }, engine.turnOrder)
        assertTrue(engine.isTurnOf(engine.currentTurnPlayerId!!))
    }

    @Test
    fun `si adivina mal pasa el turno y despues puede acertar`() {
        val engine = engineInGameplay()
        val turnId = engine.currentTurnPlayerId!!
        val secret = engine.secretFor(turnId)!!
        val wrong = characters.first { it.id != secret }.id

        assertEquals(GuessResult.WRONG, engine.guess(turnId, wrong))
        assertNull(engine.winnerId)
        assertEquals(GamePhase.GAMEPLAY, engine.phase)
        // Fallar le pasa el turno al siguiente: ya no es el suyo.
        assertNotEquals(turnId, engine.currentTurnPlayerId)
        assertEquals(GuessResult.NOT_YOUR_TURN, engine.guess(turnId, secret))

        // Cuando los demás pasan su turno y le toca otra vez,
        // puede acertar y ganar.
        passUntilTurnOf(engine, turnId)
        assertEquals(GuessResult.CORRECT, engine.guess(turnId, secret))
        assertEquals(turnId, engine.winnerId)
        assertEquals(GamePhase.GAME_OVER, engine.phase)
        assertNull(engine.currentTurnPlayerId)
    }

    @Test
    fun `solo puede adivinar el jugador de turno`() {
        val engine = engineInGameplay()
        val turnId = engine.currentTurnPlayerId!!
        val otherId = players.first { it.id != turnId }.id

        // Ni siquiera acertando puede ganar fuera de su turno.
        val secret = engine.secretFor(otherId)!!
        assertEquals(GuessResult.NOT_YOUR_TURN, engine.guess(otherId, secret))
        assertNull(engine.winnerId)
        assertEquals(GamePhase.GAMEPLAY, engine.phase)
        assertEquals(turnId, engine.currentTurnPlayerId)
    }

    @Test
    fun `fallar descarta el personaje y pasa el turno al siguiente`() {
        val engine = engineInGameplay()
        val turnId = engine.currentTurnPlayerId!!
        val secret = engine.secretFor(turnId)!!
        val wrong = characters.first { it.id != secret }.id

        assertEquals(GuessResult.WRONG, engine.guess(turnId, wrong))
        assertTrue(wrong in engine.eliminatedFor(turnId))
        assertEquals(nextAfter(engine, turnId), engine.currentTurnPlayerId)
    }

    @Test
    fun `solo el jugador de turno puede pasar el turno`() {
        val engine = engineInGameplay()
        val turnId = engine.currentTurnPlayerId!!
        val otherId = players.first { it.id != turnId }.id

        // Otro jugador no puede pasar un turno que no es suyo.
        assertFalse(engine.passTurn(otherId))
        assertEquals(turnId, engine.currentTurnPlayerId)

        // El de turno sí, y el turno va al siguiente en el orden.
        assertTrue(engine.passTurn(turnId))
        assertEquals(nextAfter(engine, turnId), engine.currentTurnPlayerId)

        // Y ya no puede volver a pasar: ahora es de otro.
        assertFalse(engine.passTurn(turnId))
    }

    @Test
    fun `los descartados son privados y solo se marcan en tu turno`() {
        val engine = engineInGameplay()
        val turnId = engine.currentTurnPlayerId!!
        val otherId = players.first { it.id != turnId }.id

        assertTrue(engine.toggleEliminated(turnId, "c4"))
        assertTrue("c4" in engine.eliminatedFor(turnId))
        assertFalse("c4" in engine.eliminatedFor(otherId))

        // Fuera de su turno no puede marcar descartados.
        assertFalse(engine.toggleEliminated(otherId, "c5"))
        assertFalse("c5" in engine.eliminatedFor(otherId))
    }

    @Test
    fun `en un solo telefono no hay turnos`() {
        val engine = newEngine(enforceTurns = false)
        assignAll(engine)
        assertEquals(GamePhase.GAMEPLAY, engine.phase)
        assertNull(engine.currentTurnPlayerId)
        players.forEach { assertTrue(engine.isTurnOf(it.id)) }

        // Fallar no pasa ningún turno: puede seguir intentando.
        val secret = engine.secretFor("p1")!!
        val wrong = characters.first { it.id != secret }.id
        assertEquals(GuessResult.WRONG, engine.guess("p1", wrong))
        assertFalse(engine.passTurn("p1"))
        assertEquals(GuessResult.CORRECT, engine.guess("p1", secret))
        assertEquals("p1", engine.winnerId)
    }

    @Test
    fun `si se sale el de turno en el juego sigue y pasa al siguiente`() {
        val engine = engineInGameplay()
        val turnId = engine.currentTurnPlayerId!!
        // El siguiente en el orden, calculado antes de que se salga.
        val expectedNext = nextAfter(engine, turnId)

        assertEquals(PlayerLeftResult.CONTINUES, engine.removePlayer(turnId))
        assertEquals(GamePhase.GAMEPLAY, engine.phase)
        assertEquals(2, engine.players.size)
        assertFalse(engine.players.any { it.id == turnId })
        assertFalse(turnId in engine.turnOrder)
        // El turno pasa al que seguía después de él, no al primero.
        assertEquals(expectedNext, engine.currentTurnPlayerId)
    }

    @Test
    fun `si se sale otro jugador en el juego el turno no cambia`() {
        val engine = engineInGameplay()
        val turnId = engine.currentTurnPlayerId!!
        val otherId = players.first { it.id != turnId }.id

        assertEquals(PlayerLeftResult.CONTINUES, engine.removePlayer(otherId))
        assertEquals(GamePhase.GAMEPLAY, engine.phase)
        assertEquals(2, engine.players.size)
        assertEquals(turnId, engine.currentTurnPlayerId)
    }

    @Test
    fun `si alguien se sale eligiendo personajes se reinicia la eleccion`() {
        val engine = newEngine()
        // Alguien ya había elegido cuando otro se sale.
        assertTrue(engine.chooseSecret("p1", "c1"))

        assertEquals(
            PlayerLeftResult.ASSIGNMENT_RESTARTED,
            engine.removePlayer("p3")
        )
        assertEquals(GamePhase.CHARACTER_ASSIGNMENT, engine.phase)
        assertEquals(2, engine.players.size)
        assertNull(engine.currentTurnPlayerId)

        // Los secretos se limpiaron y nadie se elige a sí mismo
        // con las nuevas parejas.
        engine.players.forEach { player ->
            assertNull(engine.secretFor(player.id))
            val target = engine.targetFor(player.id)
            assertNotEquals(player.id, target)
            assertTrue(engine.players.any { it.id == target })
        }

        // Y la elección puede terminar con los que quedan.
        assignAll(engine, engine.players)
        assertEquals(GamePhase.GAMEPLAY, engine.phase)
        assertTrue(engine.currentTurnPlayerId!! in engine.turnOrder)
    }

    @Test
    fun `si queda un solo jugador la partida se acaba`() {
        val twoPlayers = players.take(2)
        val engine = newEngine(twoPlayers)
        assignAll(engine, twoPlayers)
        assertEquals(GamePhase.GAMEPLAY, engine.phase)

        assertEquals(PlayerLeftResult.GAME_ENDED, engine.removePlayer("p2"))
        assertEquals(GamePhase.GAME_OVER, engine.phase)
        assertEquals(1, engine.players.size)
        assertNull(engine.currentTurnPlayerId)
        assertNull(engine.winnerId)
    }

    @Test
    fun `quitar a un jugador que no esta no cambia nada`() {
        val engine = engineInGameplay()
        val turnId = engine.currentTurnPlayerId

        assertEquals(PlayerLeftResult.NOT_IN_GAME, engine.removePlayer("nadie"))
        assertEquals(players, engine.players)
        assertEquals(GamePhase.GAMEPLAY, engine.phase)
        assertEquals(turnId, engine.currentTurnPlayerId)
    }

    @Test
    fun `se puede repetir la partida sin reiniciar`() {
        val engine = engineInGameplay()
        val turnId = engine.currentTurnPlayerId!!
        assertEquals(
            GuessResult.CORRECT,
            engine.guess(turnId, engine.secretFor(turnId)!!)
        )
        engine.reset()
        assertEquals(GamePhase.CHARACTER_ASSIGNMENT, engine.phase)
        assertEquals(players, engine.players)
        assertNull(engine.winnerId)
        assertNull(engine.currentTurnPlayerId)
        assertNull(engine.secretFor("p1"))
    }

    @Test
    fun `la revancha puede ser con menos jugadores`() {
        val engine = engineInGameplay()
        val remaining = players.take(2)

        engine.reset(remaining)
        assertEquals(remaining, engine.players)
        assertEquals(remaining.map { it.id }, engine.turnOrder)
        assertEquals(GamePhase.CHARACTER_ASSIGNMENT, engine.phase)
        assertNull(engine.winnerId)
        assertNull(engine.currentTurnPlayerId)
        remaining.forEach { assertNull(engine.secretFor(it.id)) }

        // La nueva partida arranca bien con los que quedan.
        assignAll(engine, remaining)
        assertEquals(GamePhase.GAMEPLAY, engine.phase)
        assertTrue(engine.currentTurnPlayerId!! in remaining.map { it.id })
    }
}
