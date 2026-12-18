package com.jugador.adivinaquien.network

import android.util.Log
import com.jugador.adivinaquien.data.models.Player
import com.jugador.adivinaquien.network.protocol.Message
import com.jugador.adivinaquien.network.protocol.MessageFraming
import com.jugador.adivinaquien.network.protocol.PROTOCOL_VERSION
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID

// Servidor del anfitrión: acepta conexiones de otros teléfonos
// en la misma WiFi y mantiene la lista de jugadores de la sala.
class HostServer(val maxPlayers: Int = 6) {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var serverSocket: ServerSocket? = null

    // Conexiones abiertas, por identificador de jugador.
    private val clients = mutableMapOf<String, DataOutputStream>()

    // Se llama cuando un cliente manda un mensaje del juego.
    var onClientMessage: ((playerId: String, message: Message) -> Unit)? = null

    private val _players = MutableStateFlow<List<Player>>(emptyList())
    val players: StateFlow<List<Player>> = _players

    // Arranca el servidor y devuelve el puerto que quedó abierto.
    // El anfitrión se agrega como primer jugador.
    fun start(hostName: String): Int {
        val socket = ServerSocket(0)
        serverSocket = socket
        _players.value = listOf(
            Player(id = "host", name = hostName, isHost = true)
        )
        scope.launch {
            while (!socket.isClosed) {
                try {
                    val client = socket.accept()
                    launch { handleClient(client) }
                } catch (e: Exception) {
                    break
                }
            }
        }
        return socket.localPort
    }

    fun stop() {
        try {
            serverSocket?.close()
        } catch (e: Exception) {
            // Ya estaba cerrado.
        }
        scope.cancel()
    }

    // Atiende a un cliente: espera su JoinRoom, lo agrega a la
    // sala y avisa a todos de la lista actualizada.
    private fun handleClient(socket: Socket) {
        var playerId: String? = null
        try {
            val input = DataInputStream(socket.getInputStream())
            val output = DataOutputStream(socket.getOutputStream())

            val first = MessageFraming.read(input)
            if (first !is Message.JoinRoom) {
                socket.close()
                return
            }
            if (first.version != PROTOCOL_VERSION) {
                MessageFraming.write(
                    output,
                    Message.ErrorMessage(
                        "Tu aplicación está en una versión distinta. " +
                            "Actualízala para poder jugar."
                    )
                )
                socket.close()
                return
            }

            if (_players.value.size >= maxPlayers) {
                MessageFraming.write(
                    output,
                    Message.ErrorMessage(
                        "La sala ya está completa " +
                            "($maxPlayers jugadores)."
                    )
                )
                socket.close()
                return
            }
            val id = UUID.randomUUID().toString()
            playerId = id
            synchronized(clients) { clients[id] = output }
            Log.d("AdivinaQuien-Assign", "Sesión guardada para $id; " +
                "sesiones: ${synchronized(clients) { clients.size }}")
            val player = Player(id = id, name = first.playerName, isHost = false)
            _players.value = _players.value + player

            MessageFraming.write(
                output,
                Message.RoomJoined(playerId = id, players = _players.value)
            )
            broadcast(Message.PlayersUpdate(_players.value))

            // Queda escuchando los mensajes del juego de este cliente.
            while (true) {
                val message = MessageFraming.read(input) ?: break
                onClientMessage?.invoke(id, message)
            }
        } catch (e: Exception) {
            // El cliente se desconectó o hubo un error de red.
        } finally {
            playerId?.let { id ->
                synchronized(clients) { clients.remove(id) }
                _players.value = _players.value.filter { it.id != id }
                broadcast(Message.PlayersUpdate(_players.value))
            }
            try {
                socket.close()
            } catch (e: Exception) {
                // Ya estaba cerrado.
            }
        }
    }

    // Manda un mensaje a un solo cliente.
    fun sendTo(playerId: String, message: Message): Boolean {
        val output = synchronized(clients) { clients[playerId] }
        if (output == null) {
            Log.e("AdivinaQuien-Assign",
                "sendTo sin sesión para $playerId: $message")
            return false
        }
        Log.d("AdivinaQuien-Assign", "sendTo $playerId: $message")
        // La escritura va en el hilo de red: Android prohíbe
        // mandar datos por red desde el hilo principal, que es
        // desde donde se tocan los botones en pantalla.
        scope.launch {
            try {
                MessageFraming.write(output, message)
            } catch (e: Exception) {
                Log.e("AdivinaQuien-Assign",
                    "sendTo falló para $playerId", e)
            }
        }
        return true
    }

    // Manda un mensaje a todos los clientes conectados.
    fun broadcast(message: Message) {
        val outputs = synchronized(clients) { clients.values.toList() }
        Log.d("AdivinaQuien-Assign",
            "broadcast a ${outputs.size} clientes: $message")
        // Igual que sendTo: escribir desde el hilo de red.
        scope.launch {
            outputs.forEach { output ->
                try {
                    MessageFraming.write(output, message)
                } catch (e: Exception) {
                    // Ese cliente ya no está; se limpia al desconectarse.
                }
            }
        }
    }
}
