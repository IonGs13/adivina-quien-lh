package com.jugador.adivinaquien.network

import com.jugador.adivinaquien.data.models.Player
import com.jugador.adivinaquien.network.protocol.Message
import com.jugador.adivinaquien.network.protocol.MessageFraming
import com.jugador.adivinaquien.network.protocol.PROTOCOL_VERSION
import com.jugador.adivinaquien.network.protocol.TurnSeqTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import com.jugador.adivinaquien.network.protocol.roomPasswordMatches
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

class ProtocolTest {

    private val players = listOf(
        Player("host", "Ana", isHost = true),
        Player("p2", "Luis", isHost = false),
        Player("p3", "Marta", isHost = false)
    )

    // Escribe el mensaje como iría por la conexión y lo lee
    // de vuelta, igual que hacen el anfitrión y los clientes.
    private fun roundTrip(message: Message): Message? {
        val bytes = ByteArrayOutputStream()
        MessageFraming.write(DataOutputStream(bytes), message)
        return MessageFraming.read(
            DataInputStream(ByteArrayInputStream(bytes.toByteArray()))
        )
    }

    @Test
    fun `los mensajes van y vuelven por JSON sin cambiar`() {
        val messages = listOf<Message>(
            Message.JoinRoom("Luis", version = PROTOCOL_VERSION),
            Message.RoomJoined("p2", players),
            Message.PlayersUpdate(players),
            Message.AssignTarget("heroes", "p3", "Marta"),
            Message.GameStarted(
                categoryId = "heroes",
                assignments = mapOf("host" to "p2", "p2" to "p3", "p3" to "host"),
                targetNames = mapOf("host" to "Ana", "p2" to "Luis", "p3" to "Marta")
            ),
            Message.CharacterChosen("c1", forPlayerId = "p3"),
            Message.AssignAck,
            Message.CharacterRejected,
            Message.StatusUpdate(mapOf("host" to "listo", "p2" to "eligiendo")),
            Message.GameplayStarted(
                currentTurnPlayerId = "p2",
                turnOrder = listOf("host", "p2", "p3"),
                turnSeq = 7
            ),
            Message.GuessCharacter("c4"),
            Message.GuessWrong("c4", currentTurnPlayerId = "p3", turnSeq = 8),
            Message.PassTurn,
            Message.LeaveRoom,
            Message.TurnUpdate(
                currentTurnPlayerId = "p3",
                turnOrder = listOf("host", "p2", "p3"),
                players = players,
                turnSeq = 9
            ),
            Message.PlayerLeft(
                playerId = "p3",
                playerName = "Marta",
                players = players.take(2),
                text = "Marta se salió, la partida sigue con los demás"
            ),
            Message.GameEnded("La partida se acabó porque quedó un solo jugador"),
            Message.GameOver(
                winnerId = "p2",
                winnerName = "Luis",
                secrets = mapOf("host" to "c1", "p2" to "c2", "p3" to "c3")
            ),
            Message.ReturnToLobby,
            Message.ErrorMessage("Algo salió mal")
        )

        messages.forEach { message ->
            assertEquals(message, roundTrip(message))
        }
    }

    @Test
    fun `gameplay started y guess wrong aceptan valores por defecto`() {
        assertEquals(Message.GameplayStarted(), roundTrip(Message.GameplayStarted()))
        assertEquals(
            Message.GuessWrong("c4"),
            roundTrip(Message.GuessWrong("c4"))
        )
    }

    @Test
    fun `la version del protocolo es la 29`() {
        assertEquals(29, PROTOCOL_VERSION)
    }

    @Test
    fun `un aviso de turno viejo se ignora`() {
        val tracker = TurnSeqTracker()
        // Avisos en orden: se aplican.
        assertTrue(tracker.shouldApply(1))
        assertTrue(tracker.shouldApply(2))
        assertTrue(tracker.shouldApply(3))
        // Un aviso viejo que llega tarde no pisa al nuevo.
        assertFalse(tracker.shouldApply(2))
        assertFalse(tracker.shouldApply(3))
        assertFalse(tracker.shouldApply(1))
        // El siguiente aviso nuevo sí se aplica.
        assertTrue(tracker.shouldApply(4))
    }

    @Test
    fun `el anfitrion numera los avisos en orden creciente`() {
        val host = TurnSeqTracker()
        assertEquals(1L, host.next())
        assertEquals(2L, host.next())
        assertEquals(3L, host.next())
    }

    @Test
    fun `al reiniciar la cuenta se aceptan avisos desde el uno`() {
        val tracker = TurnSeqTracker()
        assertTrue(tracker.shouldApply(10))
        tracker.reset()
        assertTrue(tracker.shouldApply(1))
    }

    @Test
    fun `sin contrasena en la sala entra cualquiera`() {
        assertTrue(roomPasswordMatches("", ""))
        assertTrue(roomPasswordMatches("", "lo que sea"))
    }

    @Test
    fun `con contrasena solo entra quien la escribe bien`() {
        assertTrue(roomPasswordMatches("secreta", "secreta"))
        assertFalse(roomPasswordMatches("secreta", "otra"))
        assertFalse(roomPasswordMatches("secreta", ""))
        assertFalse(roomPasswordMatches("secreta", "Secreta"))
    }

    @Test
    fun `join room lleva la contrasena por el JSON`() {
        val received = roundTrip(
            Message.JoinRoom(
                "Luis",
                version = PROTOCOL_VERSION,
                password = "secreta"
            )
        ) as Message.JoinRoom
        assertEquals("secreta", received.password)
    }

    @Test
    fun `la ip de tailscale se reconoce como vpn`() {
        assertTrue(isVpnAddress("100.64.0.1"))
        assertTrue(isVpnAddress("100.127.255.254"))
        assertFalse(isVpnAddress("100.63.0.1"))
        assertFalse(isVpnAddress("100.128.0.1"))
        assertFalse(isVpnAddress("192.168.1.20"))
        assertFalse(isVpnAddress("no-es-ip"))
    }

    @Test
    fun `una version distinta se detecta al entrar a la sala`() {
        // Así lo revisa el anfitrión: si la versión del que
        // entra no es la suya, no lo deja pasar.
        val received = roundTrip(
            Message.JoinRoom("Luis", version = PROTOCOL_VERSION + 1)
        ) as Message.JoinRoom
        assertNotEquals(PROTOCOL_VERSION, received.version)

        val sameVersion = roundTrip(
            Message.JoinRoom("Luis", version = PROTOCOL_VERSION)
        ) as Message.JoinRoom
        assertEquals(PROTOCOL_VERSION, sameVersion.version)
    }

    @Test
    fun `un mensaje de tipo desconocido devuelve error`() {
        // Como lo mandaría una versión distinta de la aplicación:
        // un tipo de mensaje que esta versión no conoce.
        val json = """{"type":"mensaje_del_futuro","dato":1}"""
        val bytes = ByteArrayOutputStream()
        val output = DataOutputStream(bytes)
        val jsonBytes = json.toByteArray(Charsets.UTF_8)
        output.writeInt(jsonBytes.size)
        output.write(jsonBytes)
        output.flush()

        val received = MessageFraming.read(
            DataInputStream(ByteArrayInputStream(bytes.toByteArray()))
        )
        assertTrue(received is Message.ErrorMessage)
    }
}
