package com.jugador.adivinaquien.network.protocol

import com.jugador.adivinaquien.data.models.Player
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.DataInputStream
import java.io.DataOutputStream

// Mensajes que se envían entre el anfitrión y los clientes.
// Van en JSON por la conexión TCP, con 4 bytes antes que
// indican el tamaño del mensaje.
@Serializable
sealed class Message {

    // Un cliente pide entrar a la sala.
    @Serializable
    @SerialName("join_room")
    data class JoinRoom(
        val playerName: String,
        val version: Int = 0,
        val password: String = ""
    ) : Message()

    // El anfitrión confirma la entrada y manda la lista de jugadores.
    @Serializable
    @SerialName("room_joined")
    data class RoomJoined(
        val playerId: String,
        val players: List<Player>
    ) : Message()

    // La lista de jugadores cambió: alguien entró o salió.
    @Serializable
    @SerialName("players_update")
    data class PlayersUpdate(val players: List<Player>) : Message()

    // El anfitrión empieza la partida: manda a cada jugador
    // la categoría elegida y a quién le elige el personaje.
    // Nunca se manda el personaje secreto de nadie.
    @Serializable
    @SerialName("assign_target")
    data class AssignTarget(
        val categoryId: String,
        val targetId: String,
        val targetName: String
    ) : Message()

    // El anfitrión empieza la partida y avisa a todos a la vez.
    // assignments dice a quién le elige cada jugador; no trae
    // ningún personaje secreto.
    @Serializable
    @SerialName("game_started")
    data class GameStarted(
        val categoryId: String,
        val assignments: Map<String, String>,
        val targetNames: Map<String, String>
    ) : Message()

    // Un cliente eligió el personaje secreto de su jugador asignado.
    @Serializable
    @SerialName("character_chosen")
    data class CharacterChosen(
        val characterId: String,
        val forPlayerId: String = ""
    ) : Message()

    // El cliente confirma que recibió su asignación y abrió la elección.
    @Serializable
    @SerialName("assign_ack")
    data object AssignAck : Message()

    // El anfitrión no aceptó la elección (ese personaje ya
    // es el secreto de otro jugador). Debe elegir otro.
    @Serializable
    @SerialName("character_rejected")
    data object CharacterRejected : Message()

    // Estado de cada jugador: en sala, eligiendo, ya eligió
    // o adivinando. No trae ningún personaje secreto.
    @Serializable
    @SerialName("status_update")
    data class StatusUpdate(val statuses: Map<String, String>) : Message()

    // Todos eligieron: empieza el juego. Trae de quién es el
    // primer turno (al azar) y el orden de los turnos.
    @Serializable
    @SerialName("gameplay_started")
    data class GameplayStarted(
        val currentTurnPlayerId: String = "",
        val turnOrder: List<String> = emptyList(),
        // Número creciente del aviso de turno: sirve para
        // ignorar avisos viejos que lleguen fuera de orden.
        val turnSeq: Long = 0
    ) : Message()

    // Un cliente intenta adivinar su personaje.
    @Serializable
    @SerialName("guess_character")
    data class GuessCharacter(val characterId: String) : Message()

    // Resultado de un intento fallido, solo para quien adivinó.
    // Como fallar pasa el turno, trae de quién es el turno ahora.
    @Serializable
    @SerialName("guess_wrong")
    data class GuessWrong(
        val characterId: String,
        val currentTurnPlayerId: String = "",
        val turnSeq: Long = 0
    ) : Message()

    // Un cliente termina su turno sin adivinar. El anfitrión
    // solo lo acepta si de verdad es su turno.
    @Serializable
    @SerialName("pass_turn")
    data object PassTurn : Message()

    // Un cliente avisa que se sale de la sala o de la partida.
    @Serializable
    @SerialName("leave_room")
    data object LeaveRoom : Message()

    // El turno cambió: el anfitrión avisa a todos de quién
    // es el turno ahora, el orden de turnos y quiénes siguen
    // en la partida.
    @Serializable
    @SerialName("turn_update")
    data class TurnUpdate(
        val currentTurnPlayerId: String,
        val turnOrder: List<String>,
        val players: List<Player>,
        val turnSeq: Long = 0
    ) : Message()

    // Un jugador se salió. Trae quién era, quiénes quedan y
    // un texto listo para mostrar, por ejemplo "Luis se salió,
    // la partida sigue con los demás".
    @Serializable
    @SerialName("player_left")
    data class PlayerLeft(
        val playerId: String,
        val playerName: String,
        val players: List<Player>,
        val text: String
    ) : Message()

    // La partida se acabó sin ganador, por ejemplo porque
    // quedaron menos de 2 jugadores. Trae el texto a mostrar.
    @Serializable
    @SerialName("game_ended")
    data class GameEnded(val text: String) : Message()

    // Alguien ganó. Recién aquí se revelan los secretos.
    @Serializable
    @SerialName("game_over")
    data class GameOver(
        val winnerId: String,
        val winnerName: String,
        val secrets: Map<String, String>
    ) : Message()

    // El anfitrión quiere jugar otra partida: todos a la sala.
    @Serializable
    @SerialName("return_to_lobby")
    data object ReturnToLobby : Message()

    // Algo salió mal.
    @Serializable
    @SerialName("error")
    data class ErrorMessage(val text: String) : Message()
}

// Lleva la cuenta de los avisos de turno. El anfitrión
// numera cada aviso (1, 2, 3...) y cada cliente recuerda el
// último número que aplicó: si llega un aviso con número
// menor o igual, es viejo (llegó fuera de orden) y se ignora.
// Así ningún teléfono se queda con el turno anterior.
class TurnSeqTracker {
    private var lastApplied: Long = 0

    // Siguiente número, para el anfitrión al mandar un aviso.
    fun next(): Long = ++lastApplied

    // true si el aviso es nuevo y debe aplicarse.
    fun shouldApply(seq: Long): Boolean {
        if (seq <= lastApplied) return false
        lastApplied = seq
        return true
    }

    // Al entrar a otra sala o empezar otra partida, la
    // cuenta vuelve a cero.
    fun reset() {
        lastApplied = 0
    }
}

// Convierte mensajes a texto JSON y de vuelta, y los escribe
// y lee de la conexión con su tamaño por delante.
object MessageFraming {

    private val json = Json {
        classDiscriminator = "type"
        ignoreUnknownKeys = true
    }

    // Mensaje a texto JSON y de vuelta, para el broker online
    // (por WebSocket van textos, sin tamaño por delante).
    fun encode(message: Message): String =
        json.encodeToString(Message.serializer(), message)

    fun decode(text: String): Message = try {
        json.decodeFromString(Message.serializer(), text)
    } catch (e: Exception) {
        Message.ErrorMessage(
            "Hay una versión distinta de la aplicación en la sala. " +
                "Actualicen todos a la misma versión."
        )
    }

    fun write(output: DataOutputStream, message: Message) {
        val bytes = encode(message).toByteArray(Charsets.UTF_8)
        synchronized(output) {
            output.writeInt(bytes.size)
            output.write(bytes)
            output.flush()
        }
    }

    // Devuelve null si la conexión se cerró.
    fun read(input: DataInputStream): Message? {
        val size = try {
            input.readInt()
        } catch (e: Exception) {
            return null
        }
        if (size <= 0 || size > 1_000_000) return null
        val bytes = ByteArray(size)
        input.readFully(bytes)
        return decode(String(bytes, Charsets.UTF_8))
    }
}
