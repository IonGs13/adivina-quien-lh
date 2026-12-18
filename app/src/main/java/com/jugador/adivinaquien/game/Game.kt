package com.jugador.adivinaquien.game

import com.jugador.adivinaquien.data.models.Character
import com.jugador.adivinaquien.data.models.GamePhase
import com.jugador.adivinaquien.data.models.Player
import kotlin.random.Random

// Resultado de un intento de adivinar.
enum class GuessResult {
    CORRECT,
    WRONG,
    NOT_PLAYING
}

// Motor puro del juego: solo reglas, sin red y sin pantalla.
// Lo usa el anfitrión, que es el único que conoce los
// personajes secretos de todos los jugadores.
class GameEngine(
    private val players: List<Player>,
    private val characters: List<Character>,
    private val random: Random = Random.Default
) {
    var phase: GamePhase = GamePhase.CHARACTER_ASSIGNMENT
        private set

    var winnerId: String? = null
        private set

    // A quién le elige el personaje secreto cada jugador.
    // Nadie se elige a sí mismo.
    private var assignmentTargets: Map<String, String> = buildAssignments()

    // Personaje secreto de cada jugador. Solo lo conoce el anfitrión:
    // nunca se le envía a un jugador su propio personaje secreto.
    private val secretCharacters = mutableMapOf<String, String>()

    // Descartados de cada jugador. Son privados: cada quien
    // solo ve los de su propio tablero.
    private val eliminatedCharacters = mutableMapOf<String, MutableSet<String>>()

    init {
        require(players.size >= 2) { "Se necesitan al menos 2 jugadores" }
        require(characters.size >= players.size) {
            "Se necesitan al menos tantos personajes como jugadores"
        }
    }

    // A qué jugador le toca elegirle el personaje a este jugador.
    fun targetFor(assignerId: String): String? = assignmentTargets[assignerId]

    // Un jugador elige el personaje secreto de su jugador asignado.
    // Devuelve false si la elección no es válida: personaje que no
    // existe, ya elegido para otro jugador o elección repetida.
    fun chooseSecret(assignerId: String, characterId: String): Boolean {
        if (phase != GamePhase.CHARACTER_ASSIGNMENT) return false
        val targetId = assignmentTargets[assignerId] ?: return false
        if (characters.none { it.id == characterId }) return false
        if (secretCharacters.containsKey(targetId)) return false
        // Se permiten personajes repetidos: si se rechazara uno,
        // quien elige sabría que ese personaje es el secreto de
        // otro jugador y podría adivinar el suyo sin jugar.

        secretCharacters[targetId] = characterId
        if (secretCharacters.size == players.size) {
            phase = GamePhase.GAMEPLAY
        }
        return true
    }

    // Marca o desmarca un personaje como descartado en el
    // tablero privado de un jugador.
    fun toggleEliminated(playerId: String, characterId: String) {
        if (phase != GamePhase.GAMEPLAY) return
        val eliminated = eliminatedCharacters.getOrPut(playerId) { mutableSetOf() }
        if (!eliminated.add(characterId)) {
            eliminated.remove(characterId)
        }
    }

    // Descartados actuales de un jugador.
    fun eliminatedFor(playerId: String): Set<String> =
        eliminatedCharacters[playerId]?.toSet() ?: emptySet()

    // Un jugador intenta adivinar su personaje secreto.
    // Si acierta, gana la partida. Si falla, no pasa nada:
    // puede seguir intentando. El personaje fallado queda
    // descartado en su tablero, porque ya sabe que no es ese.
    fun guess(playerId: String, characterId: String): GuessResult {
        if (phase != GamePhase.GAMEPLAY) return GuessResult.NOT_PLAYING
        val secretId = secretCharacters[playerId] ?: return GuessResult.NOT_PLAYING

        return if (characterId == secretId) {
            winnerId = playerId
            phase = GamePhase.GAME_OVER
            GuessResult.CORRECT
        } else {
            eliminatedCharacters.getOrPut(playerId) { mutableSetOf() }.add(characterId)
            GuessResult.WRONG
        }
    }

    // Personaje secreto de un jugador. Solo para el anfitrión
    // y para revelar los secretos cuando la partida termina.
    fun secretFor(playerId: String): String? = secretCharacters[playerId]

    // Prepara otra partida con los mismos jugadores y personajes,
    // sin reiniciar la aplicación.
    fun reset() {
        assignmentTargets = buildAssignments()
        secretCharacters.clear()
        eliminatedCharacters.clear()
        winnerId = null
        phase = GamePhase.CHARACTER_ASSIGNMENT
    }

    // Reparte los jugadores al azar de forma que nadie se
    // elija el personaje a sí mismo.
    private fun buildAssignments(): Map<String, String> {
        val ids = players.map { it.id }
        var shuffled = ids.shuffled(random)
        while (ids.indices.any { ids[it] == shuffled[it] }) {
            shuffled = ids.shuffled(random)
        }
        return ids.zip(shuffled).toMap()
    }
}
