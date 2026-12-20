package com.jugador.adivinaquien.network

import android.util.Log
import com.jugador.adivinaquien.data.models.Player
import com.jugador.adivinaquien.network.protocol.Message
import com.jugador.adivinaquien.network.protocol.MessageFraming
import com.jugador.adivinaquien.network.protocol.PROTOCOL_VERSION
import com.jugador.adivinaquien.network.protocol.ROOM_PORT
import com.jugador.adivinaquien.network.protocol.roomPasswordMatches
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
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
class HostServer(
    val maxPlayers: Int = 6,
    // Contraseña opcional de la sala. Vacía = sin contraseña.
    val roomPassword: String = ""
) {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var serverSocket: ServerSocket? = null

    // Conexión de un cliente: su socket y su cola de envío.
    // Cada cliente tiene una sola corrutina escritora que saca
    // los mensajes de la cola y los escribe en orden, así dos
    // mensajes nunca se cruzan ni llegan al revés.
    private class ClientSession(
        val socket: Socket,
        val output: DataOutputStream
    ) {
        val queue = Channel<Message>(Channel.UNLIMITED)
    }

    // Conexiones abiertas, por identificador de jugador.
    private val clients = mutableMapOf<String, ClientSession>()

    // Se llama cuando un cliente manda un mensaje del juego.
    var onClientMessage: ((playerId: String, message: Message) -> Unit)? = null

    // Se llama cuando un cliente ya registrado se desconecta
    // (se salió, se le cayó la red o se le cerró la conexión).
    var onPlayerDisconnected: ((playerId: String, playerName: String) -> Unit)? = null

    // Con la sala cerrada ya no entra nadie más: quien intente
    // unirse recibe un aviso y se le cierra la conexión.
    @Volatile
    var roomOpen: Boolean = true

    @Volatile
    private var stopped = false

    private val _players = MutableStateFlow<List<Player>>(emptyList())
    val players: StateFlow<List<Player>> = _players

    fun updateRoomOpen(open: Boolean) {
        synchronized(clients) { roomOpen = open }
    }

    // Arranca el servidor y devuelve el puerto que quedó abierto.
    // El anfitrión se agrega como primer jugador.
    fun start(hostName: String): Int {
        // Puerto fijo para poder entrar solo con la IP; si está
        // ocupado, se usa uno libre y la pantalla del anfitrión
        // muestra el puerto que quedó.
        val socket = try {
            ServerSocket(ROOM_PORT)
        } catch (e: Exception) {
            ServerSocket(0)
        }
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
        stopped = true
        try {
            serverSocket?.close()
        } catch (e: Exception) {
            // Ya estaba cerrado.
        }
        // Cerrar los sockets de los clientes para que sus
        // corrutinas lectoras y escritoras terminen.
        val sessions = synchronized(clients) { clients.values.toList() }
        sessions.forEach { session ->
            session.queue.close()
            try {
                session.socket.close()
            } catch (e: Exception) {
                // Ya estaba cerrado.
            }
        }
        scope.cancel()
    }

    // Cierra la conexión de un cliente. Su limpieza y el aviso
    // de onPlayerDisconnected corren solos al cerrarse el socket.
    fun disconnectClient(playerId: String) {
        val session = synchronized(clients) { clients[playerId] } ?: return
        try {
            session.socket.close()
        } catch (e: Exception) {
            // Ya estaba cerrado.
        }
    }

    // Atiende a un cliente: espera su JoinRoom, lo agrega a la
    // sala y avisa a todos de la lista actualizada.
    private fun handleClient(socket: Socket) {
        var playerId: String? = null
        var playerName: String? = null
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

            if (!roomPasswordMatches(roomPassword, first.password)) {
                MessageFraming.write(
                    output,
                    Message.ErrorMessage(
                        "Contraseña incorrecta. Revisa la contraseña " +
                            "de la sala e inténtalo otra vez."
                    )
                )
                socket.close()
                return
            }

            // Registrar al cliente: revisar sala abierta y cupo,
            // distinguir el nombre si se repite y guardar la
            // sesión, todo junto para que dos entradas al mismo
            // tiempo no se pisen.
            val session = ClientSession(socket, output)
            var rejection: String? = null
            synchronized(clients) {
                when {
                    !roomOpen -> rejection =
                        "La partida ya empezó. Espera a que vuelvan a la sala."
                    _players.value.size >= maxPlayers -> rejection =
                        "La sala ya está completa ($maxPlayers jugadores)."
                    else -> {
                        val id = UUID.randomUUID().toString()
                        val name = uniqueName(first.playerName)
                        playerId = id
                        playerName = name
                        clients[id] = session
                        _players.value = _players.value +
                            Player(id = id, name = name, isHost = false)
                    }
                }
            }
            val reason = rejection
            if (reason != null) {
                MessageFraming.write(output, Message.ErrorMessage(reason))
                socket.close()
                return
            }
            val id = playerId ?: return

            // La escritora de este cliente: escribe en orden
            // todo lo que se encole para él.
            scope.launch {
                for (message in session.queue) {
                    try {
                        MessageFraming.write(session.output, message)
                    } catch (e: Exception) {
                        Log.e("AdivinaQuien", "No se pudo enviar a $id", e)
                        break
                    }
                }
                // Si la escritura falló, cerrar el socket para que
                // corra la limpieza y el aviso de desconexión.
                try {
                    socket.close()
                } catch (e: Exception) {
                    // Ya estaba cerrado.
                }
            }

            // RoomJoined va primero en su cola y PlayersUpdate
            // después: el orden se conserva.
            session.queue.trySend(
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
            val id = playerId
            if (id != null) {
                val name = playerName ?: ""
                synchronized(clients) {
                    clients.remove(id)?.queue?.close()
                    _players.value = _players.value.filter { it.id != id }
                }
                try {
                    socket.close()
                } catch (e: Exception) {
                    // Ya estaba cerrado.
                }
                // Si el servidor se está apagando no se avisa:
                // la sala entera se cerró, no salió un jugador.
                if (!stopped) {
                    broadcast(Message.PlayersUpdate(_players.value))
                    try {
                        onPlayerDisconnected?.invoke(id, name)
                    } catch (e: Exception) {
                        Log.e("AdivinaQuien", "Error al avisar desconexión", e)
                    }
                }
            } else {
                try {
                    socket.close()
                } catch (e: Exception) {
                    // Ya estaba cerrado.
                }
            }
        }
    }

    // Si el nombre ya está en la sala, lo distingue con un
    // número: "Erick", "Erick 2", "Erick 3"...
    // Se llama con el candado de clients puesto.
    private fun uniqueName(name: String): String {
        val taken = _players.value.map { it.name }.toSet()
        if (name !in taken) return name
        var number = 2
        while ("$name $number" in taken) number++
        return "$name $number"
    }

    // Manda un mensaje a un solo cliente: solo lo encola y su
    // escritora lo manda en orden. Devuelve false si ese
    // jugador ya no está conectado.
    fun sendTo(playerId: String, message: Message): Boolean {
        val session = synchronized(clients) { clients[playerId] }
            ?: return false
        return session.queue.trySend(message).isSuccess
    }

    // Manda un mensaje a todos los clientes conectados,
    // encolándolo en la cola de cada uno.
    fun broadcast(message: Message) {
        val sessions = synchronized(clients) { clients.values.toList() }
        sessions.forEach { it.queue.trySend(message) }
    }
}
