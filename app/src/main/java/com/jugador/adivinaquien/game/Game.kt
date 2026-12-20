package com.jugador.adivinaquien.game

import com.jugador.adivinaquien.data.models.Character
import com.jugador.adivinaquien.data.models.GamePhase
import com.jugador.adivinaquien.data.models.Player
import kotlin.random.Random

// Resultado de un intento de adivinar.
enum class GuessResult {
    CORRECT,
    WRONG,

    // No es el turno de ese jugador: no puede adivinar todavía.
    NOT_YOUR_TURN,

    // La partida no está en la etapa de adivinar.
    NOT_PLAYING
}

// Qué pasó con la partida cuando un jugador se salió.
enum class PlayerLeftResult {
    // La partida sigue con los que quedan.
    CONTINUES,

    // Se salió mientras elegían personajes: se reinicia la
    // elección para todos los que quedan.
    ASSIGNMENT_RESTARTED,

    // Quedaron menos de 2 jugadores (o la partida ya había
    // terminado): la partida se acaba.
    GAME_ENDED,

    // Ese jugador no estaba en la partida: no cambió nada.
    NOT_IN_GAME
}

// Motor puro del juego: solo reglas, sin red y sin pantalla.
// Lo usa el anfitrión, que es el único que conoce los
// personajes secretos de todos los jugadores.
//
// Con enforceTurns en true (partida en red) solo puede
// adivinar y descartar quien tiene el turno; fallar o pasar
// el turno se lo da al siguiente. Con enforceTurns en false
// (un solo teléfono) no hay turnos: siempre se puede jugar.
class GameEngine(
    players: List<Player>,
    private val characters: List<Character>,
    private val random: Random = Random.Default,
    private val enforceTurns: Boolean = true
) {
    var phase: GamePhase = GamePhase.CHARACTER_ASSIGNMENT
        private set

    var winnerId: String? = null
        private set

    // Jugadores que siguen en la partida. Cambia si alguien
    // se sale o si la revancha se juega con menos jugadores.
    var players: List<Player>
        private set

    // Orden en el que se pasan los turnos: el orden en el que
    // entraron los jugadores. Si alguien se sale, sale también
    // de este orden y los demás conservan su lugar.
    var turnOrder: List<String>
        private set

    // De quién es el turno ahora. Es null mientras eligen
    // personajes, cuando la partida termina y en el modo de
    // un solo teléfono, donde no hay turnos.
    var currentTurnPlayerId: String? = null
        private set

    init {
        require(players.size >= 2) { "Se necesitan al menos 2 jugadores" }
        require(characters.size >= players.size) {
            "Se necesitan al menos tantos personajes como jugadores"
        }
        this.players = players
        turnOrder = players.map { it.id }
    }

    // A quién le elige el personaje secreto cada jugador.
    // Nadie se elige a sí mismo.
    private var assignmentTargets: Map<String, String> = buildAssignments()

    // Personaje secreto de cada jugador. Solo lo conoce el anfitrión:
    // nunca se le envía a un jugador su propio personaje secreto.
    private val secretCharacters = mutableMapOf<String, String>()

    // Descartados de cada jugador. Son privados: cada quien
    // solo ve los de su propio tablero.
    private val eliminatedCharacters = mutableMapOf<String, MutableSet<String>>()

    // A qué jugador le toca elegirle el personaje a este jugador.
    fun targetFor(assignerId: String): String? = assignmentTargets[assignerId]

    // Un jugador elige el personaje secreto de su jugador asignado.
    // Devuelve false si la elección no es válida: personaje que no
    // existe o elección repetida.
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
            // El primer turno es al azar entre todos.
            currentTurnPlayerId =
                if (enforceTurns) turnOrder.random(random) else null
        }
        return true
    }

    // ¿Es el turno de este jugador? En un solo teléfono no
    // hay turnos, así que siempre devuelve true.
    fun isTurnOf(playerId: String): Boolean =
        !enforceTurns || playerId == currentTurnPlayerId

    // El jugador de turno termina su turno sin adivinar y
    // se lo pasa al siguiente. Solo funciona si de verdad
    // es su turno y la partida está en la etapa de adivinar.
    fun passTurn(playerId: String): Boolean {
        if (!enforceTurns) return false
        if (phase != GamePhase.GAMEPLAY) return false
        if (!isTurnOf(playerId)) return false
        advanceTurn()
        return true
    }

    // Marca o desmarca un personaje como descartado en el
    // tablero privado de un jugador. Solo puede hacerlo en
    // su turno. Devuelve false si no se pudo.
    fun toggleEliminated(playerId: String, characterId: String): Boolean {
        if (phase != GamePhase.GAMEPLAY) return false
        if (players.none { it.id == playerId }) return false
        if (!isTurnOf(playerId)) return false
        val eliminated = eliminatedCharacters.getOrPut(playerId) { mutableSetOf() }
        if (!eliminated.add(characterId)) {
            eliminated.remove(characterId)
        }
        return true
    }

    // Descartados actuales de un jugador.
    fun eliminatedFor(playerId: String): Set<String> =
        eliminatedCharacters[playerId]?.toSet() ?: emptySet()

    // Un jugador intenta adivinar su personaje secreto, solo
    // en su turno. Si acierta, gana la partida. Si falla, el
    // personaje fallado queda descartado en su tablero,
    // porque ya sabe que no es ese, y el turno pasa al
    // siguiente jugador.
    fun guess(playerId: String, characterId: String): GuessResult {
        if (phase != GamePhase.GAMEPLAY) return GuessResult.NOT_PLAYING
        val secretId = secretCharacters[playerId] ?: return GuessResult.NOT_PLAYING
        if (!isTurnOf(playerId)) return GuessResult.NOT_YOUR_TURN

        return if (characterId == secretId) {
            winnerId = playerId
            phase = GamePhase.GAME_OVER
            currentTurnPlayerId = null
            GuessResult.CORRECT
        } else {
            eliminatedCharacters.getOrPut(playerId) { mutableSetOf() }.add(characterId)
            advanceTurn()
            GuessResult.WRONG
        }
    }

    // Personaje secreto de un jugador. Solo para el anfitrión
    // y para revelar los secretos cuando la partida termina.
    fun secretFor(playerId: String): String? = secretCharacters[playerId]

    // Un jugador se salió de la partida. La partida sigue
    // con los que quedan, salvo que queden menos de 2.
    fun removePlayer(playerId: String): PlayerLeftResult {
        if (players.none { it.id == playerId }) {
            return PlayerLeftResult.NOT_IN_GAME
        }

        // Antes de quitarlo, anotar quién sigue después de él
        // en el orden de turnos, por si era su turno: el turno
        // pasa a ese siguiente, no al primero de la lista.
        val nextAfterLeaving = nextInOrderAfter(playerId)
        val wasTheirTurn = playerId == currentTurnPlayerId

        players = players.filter { it.id != playerId }
        turnOrder = turnOrder.filter { it != playerId }
        secretCharacters.remove(playerId)
        eliminatedCharacters.remove(playerId)
        assignmentTargets = assignmentTargets.filterKeys { it != playerId }
            .filterValues { it != playerId }

        if (players.size < 2) {
            phase = GamePhase.GAME_OVER
            currentTurnPlayerId = null
            return PlayerLeftResult.GAME_ENDED
        }

        return when (phase) {
            GamePhase.CHARACTER_ASSIGNMENT -> {
                // Como el que se salió ya no está, las parejas
                // de elección ya no sirven: se reparten de
                // nuevo y todos eligen otra vez desde cero.
                assignmentTargets = buildAssignments()
                secretCharacters.clear()
                eliminatedCharacters.clear()
                currentTurnPlayerId = null
                PlayerLeftResult.ASSIGNMENT_RESTARTED
            }

            GamePhase.GAMEPLAY -> {
                if (wasTheirTurn) {
                    currentTurnPlayerId = nextAfterLeaving
                        ?.takeIf { id -> players.any { it.id == id } }
                        ?: turnOrder.firstOrNull()
                }
                PlayerLeftResult.CONTINUES
            }

            // La partida ya había terminado: no hay nada que seguir.
            else -> PlayerLeftResult.GAME_ENDED
        }
    }

    // Prepara otra partida con los mismos personajes, sin
    // reiniciar la aplicación. Por defecto juegan los mismos
    // jugadores que siguen en la partida, pero la revancha
    // puede ser con menos si alguien ya se fue.
    fun reset(newPlayers: List<Player> = players) {
        require(newPlayers.size >= 2) { "Se necesitan al menos 2 jugadores" }
        require(characters.size >= newPlayers.size) {
            "Se necesitan al menos tantos personajes como jugadores"
        }
        players = newPlayers
        turnOrder = newPlayers.map { it.id }
        assignmentTargets = buildAssignments()
        secretCharacters.clear()
        eliminatedCharacters.clear()
        winnerId = null
        currentTurnPlayerId = null
        phase = GamePhase.CHARACTER_ASSIGNMENT
    }

    // Da el turno al siguiente jugador en el orden. Sin
    // turnos (un solo teléfono) no hace nada.
    private fun advanceTurn() {
        if (!enforceTurns) return
        val current = currentTurnPlayerId
        currentTurnPlayerId = if (current == null) {
            turnOrder.firstOrNull()
        } else {
            nextInOrderAfter(current) ?: turnOrder.firstOrNull()
        }
    }

    // El jugador que sigue después de este en el orden de
    // turnos, dando la vuelta al final de la lista.
    private fun nextInOrderAfter(playerId: String): String? {
        if (turnOrder.isEmpty()) return null
        val index = turnOrder.indexOf(playerId)
        if (index < 0) return null
        return turnOrder[(index + 1) % turnOrder.size]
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
