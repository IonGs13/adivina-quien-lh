package com.jugador.adivinaquien.network

import android.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.OutputStream
import java.net.Socket
import java.net.URI
import java.security.SecureRandom
import javax.net.ssl.SSLSocketFactory

// ============================================================
// Broker online con código de sala.
//
// ESTA ES LA ÚNICA DIRECCIÓN QUE HAY QUE CAMBIAR al desplegar
// el servidor en Cloudflare (ver broker/README.md en el repo):
// se pone la dirección que dé Cloudflare, con wss:// al inicio,
// por ejemplo "wss://adivina-quien-broker.jony.workers.dev".
// ============================================================
const val BROKER_URL =
    "wss://adivina-quien-broker.TU-CUENTA.workers.dev"

// Código de sala nuevo, por ejemplo "LH-4821".
fun newRoomCode(): String {
    val number = SecureRandom().nextInt(10000)
    return "LH-" + number.toString().padStart(4, '0')
}

// Deja el código como lo espera el broker: mayúsculas y con
// guión. Acepta "4821", "lh4821" o "LH-4821". Devuelve null
// si no se parece a un código válido.
fun normalizeRoomCode(raw: String): String? {
    val digits = raw.trim().uppercase()
        .removePrefix("LH")
        .removePrefix("-")
        .trim()
    if (digits.length != 4 || !digits.all { it.isDigit() }) return null
    return "LH-$digits"
}

// Mensaje del broker ya interpretado. El broker solo pasa
// mensajes: no conoce el juego ni guarda partidas.
sealed class BrokerEvent {
    // El broker aceptó la conexión y dio un id.
    data class Welcome(val id: String, val role: String) : BrokerEvent()

    // Al anfitrión: un invitado entró a la sala.
    data class PeerJoined(val id: String) : BrokerEvent()

    // Al anfitrión: un invitado se desconectó.
    data class PeerLeft(val id: String) : BrokerEvent()

    // Al invitado: el anfitrión se desconectó, la sala cerró.
    data object HostLeft : BrokerEvent()

    // Algo salió mal: código en uso, sala inexistente, etc.
    data class BrokerError(val code: String, val text: String) : BrokerEvent()

    // Mensaje del juego que viene de otro teléfono. data es el
    // mensaje del juego en texto JSON, tal cual lo mandó.
    data class GameData(val from: String, val data: String) : BrokerEvent()
}

private val brokerJson = Json { ignoreUnknownKeys = true }

// Arma el sobre para mandar un mensaje del juego por el broker.
fun brokerEnvelope(to: String, data: String): String =
    buildJsonObject {
        put("to", to)
        put("data", data)
    }.toString()

// Interpreta un texto que llegó del broker.
fun parseBrokerEvent(text: String): BrokerEvent? {
    val obj = try {
        brokerJson.parseToJsonElement(text) as? JsonObject
    } catch (e: Exception) {
        null
    } ?: return null
    fun field(name: String): String =
        obj[name]?.jsonPrimitive?.content ?: ""
    return when (val kind = field("broker")) {
        "welcome" -> BrokerEvent.Welcome(field("id"), field("role"))
        "peer_joined" -> BrokerEvent.PeerJoined(field("id"))
        "peer_left" -> BrokerEvent.PeerLeft(field("id"))
        "host_left" -> BrokerEvent.HostLeft
        "error" -> BrokerEvent.BrokerError(field("code"), field("text"))
        "" -> {
            val data = field("data")
            if (data.isEmpty()) null
            else BrokerEvent.GameData(field("from"), data)
        }
        else -> null
    }
}

// Cliente WebSocket mínimo, sin bibliotecas nuevas: abre la
// conexión protegida (wss), hace el saludo y manda/recibe
// textos. Alcanza para los mensajes JSON del juego.
class BrokerSocket(private val url: String) {

    private var socket: Socket? = null
    private var output: OutputStream? = null
    private val random = SecureRandom()

    @Volatile
    private var closed = false

    // Conecta y queda escuchando en el hilo que lo llame:
    // onText por cada texto recibido y onClosed al terminar.
    // Lanza excepción si no se pudo conectar.
    fun connect(onText: (String) -> Unit, onClosed: () -> Unit) {
        val uri = URI(url)
        val secure = uri.scheme == "wss"
        val port = when {
            uri.port > 0 -> uri.port
            secure -> 443
            else -> 80
        }
        val newSocket = if (secure) {
            SSLSocketFactory.getDefault().createSocket(uri.host, port)
        } else {
            Socket(uri.host, port)
        }
        socket = newSocket
        newSocket.soTimeout = 15000
        val input = DataInputStream(BufferedInputStream(newSocket.getInputStream()))
        val out = newSocket.getOutputStream()
        output = out

        // Saludo WebSocket.
        val keyBytes = ByteArray(16).also { random.nextBytes(it) }
        val key = Base64.encodeToString(keyBytes, Base64.NO_WRAP)
        val path = buildString {
            append(uri.rawPath.ifEmpty { "/" })
            if (!uri.rawQuery.isNullOrEmpty()) append("?").append(uri.rawQuery)
        }
        val handshake = buildString {
            append("GET $path HTTP/1.1\r\n")
            append("Host: ${uri.host}\r\n")
            append("Upgrade: websocket\r\n")
            append("Connection: Upgrade\r\n")
            append("Sec-WebSocket-Key: $key\r\n")
            append("Sec-WebSocket-Version: 13\r\n")
            append("\r\n")
        }
        out.write(handshake.toByteArray(Charsets.UTF_8))
        out.flush()

        // La respuesta debe ser 101 (cambio de protocolo).
        val statusLine = readLine(input)
        if (statusLine == null || !statusLine.contains(" 101")) {
            close()
            throw IllegalStateException(
                "El broker no aceptó la conexión: $statusLine"
            )
        }
        // Saltar el resto de encabezados.
        while (true) {
            val line = readLine(input) ?: break
            if (line.isEmpty()) break
        }
        newSocket.soTimeout = 0

        // Escuchar marcos hasta que se cierre.
        try {
            var fragments = StringBuilder()
            while (!closed) {
                val first = input.read()
                if (first < 0) break
                val second = input.read()
                if (second < 0) break
                val fin = first and 0x80 != 0
                val opcode = first and 0x0F
                var length = (second and 0x7F).toLong()
                if (length == 126L) {
                    length = input.readUnsignedShort().toLong()
                } else if (length == 127L) {
                    length = input.readLong()
                }
                if (length < 0 || length > 1_000_000) break
                val payload = ByteArray(length.toInt())
                input.readFully(payload)
                when (opcode) {
                    1, 2 -> { // texto o binario
                        fragments.append(String(payload, Charsets.UTF_8))
                        if (fin) {
                            onText(fragments.toString())
                            fragments = StringBuilder()
                        }
                    }
                    0 -> { // continuación
                        fragments.append(String(payload, Charsets.UTF_8))
                        if (fin) {
                            onText(fragments.toString())
                            fragments = StringBuilder()
                        }
                    }
                    9 -> sendFrame(0xA, payload) // ping -> pong
                    8 -> break // cierre
                }
            }
        } catch (e: Exception) {
            // Se cortó la conexión.
        } finally {
            close()
            onClosed()
        }
    }

    // Manda un texto. Devuelve false si ya no hay conexión.
    fun sendText(text: String): Boolean {
        if (closed) return false
        return try {
            sendFrame(1, text.toByteArray(Charsets.UTF_8))
            true
        } catch (e: Exception) {
            false
        }
    }

    fun close() {
        closed = true
        try {
            socket?.close()
        } catch (e: Exception) {
            // Ya estaba cerrado.
        }
    }

    // Marco del cliente: siempre enmascarado, como pide el
    // protocolo WebSocket.
    @Synchronized
    private fun sendFrame(opcode: Int, payload: ByteArray) {
        val out = output ?: throw IllegalStateException("Sin conexión")
        val mask = ByteArray(4).also { random.nextBytes(it) }
        val header = mutableListOf<Byte>()
        header.add((0x80 or opcode).toByte())
        when {
            payload.size < 126 ->
                header.add((0x80 or payload.size).toByte())
            payload.size <= 0xFFFF -> {
                header.add((0x80 or 126).toByte())
                header.add((payload.size shr 8).toByte())
                header.add(payload.size.toByte())
            }
            else -> {
                header.add((0x80 or 127).toByte())
                for (shift in 56 downTo 0 step 8) {
                    header.add((payload.size.toLong() shr shift).toByte())
                }
            }
        }
        out.write(header.toByteArray())
        out.write(mask)
        val masked = ByteArray(payload.size) { i ->
            (payload[i].toInt() xor mask[i % 4].toInt()).toByte()
        }
        out.write(masked)
        out.flush()
    }

    private fun readLine(input: DataInputStream): String? {
        val line = StringBuilder()
        while (true) {
            val byte = input.read()
            if (byte < 0) return if (line.isEmpty()) null else line.toString()
            if (byte == '\n'.code) {
                return line.toString().trimEnd('\r')
            }
            line.append(byte.toChar())
        }
    }
}
