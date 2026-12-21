package com.jugador.adivinaquien.network

import com.jugador.adivinaquien.network.protocol.Message
import com.jugador.adivinaquien.network.protocol.MessageFraming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrokerTest {

    @Test
    fun `el codigo nuevo tiene forma LH y cuatro digitos`() {
        repeat(50) {
            val code = newRoomCode()
            assertTrue(code.matches(Regex("LH-\\d{4}")))
        }
    }

    @Test
    fun `el codigo se acepta como lo escriba el jugador`() {
        assertEquals("LH-4821", normalizeRoomCode("LH-4821"))
        assertEquals("LH-4821", normalizeRoomCode("lh-4821"))
        assertEquals("LH-4821", normalizeRoomCode("lh4821"))
        assertEquals("LH-4821", normalizeRoomCode("4821"))
        assertEquals("LH-0042", normalizeRoomCode(" 0042 "))
        assertNull(normalizeRoomCode("482"))
        assertNull(normalizeRoomCode("LH-48213"))
        assertNull(normalizeRoomCode("hola"))
        assertNull(normalizeRoomCode(""))
    }

    @Test
    fun `los avisos del broker se interpretan bien`() {
        assertEquals(
            BrokerEvent.Welcome("abc", "host"),
            parseBrokerEvent(
                """{"broker":"welcome","id":"abc","role":"host"}"""
            )
        )
        assertEquals(
            BrokerEvent.PeerJoined("g1"),
            parseBrokerEvent("""{"broker":"peer_joined","id":"g1"}""")
        )
        assertEquals(
            BrokerEvent.PeerLeft("g1"),
            parseBrokerEvent("""{"broker":"peer_left","id":"g1"}""")
        )
        assertEquals(
            BrokerEvent.HostLeft,
            parseBrokerEvent("""{"broker":"host_left"}""")
        )
        val error = parseBrokerEvent(
            """{"broker":"error","code":"room_not_found","text":"No existe"}"""
        ) as BrokerEvent.BrokerError
        assertEquals("room_not_found", error.code)
        assertNull(parseBrokerEvent("no es json"))
        assertNull(parseBrokerEvent("""{"broker":"otra_cosa"}"""))
    }

    @Test
    fun `el mensaje del juego va y vuelve por el sobre del broker`() {
        val message = Message.JoinRoom("Luis", version = 28, password = "x")
        val envelope = brokerEnvelope("host", MessageFraming.encode(message))
        // Así lo reenvía el broker al anfitrión.
        val forwarded = envelope.replaceFirst("\"to\"", "\"from\"")
        val event = parseBrokerEvent(forwarded) as BrokerEvent.GameData
        assertEquals("host", event.from)
        assertEquals(message, MessageFraming.decode(event.data))
    }
}
