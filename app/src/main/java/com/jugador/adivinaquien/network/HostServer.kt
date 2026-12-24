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
    val roomPassword: String = "",
    // true = sala Online por broker con código (sin WiFi ni
    // VPN). false = sala WiFi Local de siempre.
    val brokerMode: Boolean = false
) {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var serverSocket: ServerSocket? = null

    // Conexión de un cliente: cómo mandarle mensajes, cómo
    // cerrarla y su cola de envío. Cada cliente tiene una sola
    // corrutina escritora que saca los mensajes de la cola y
    // los manda en orden, así dos mensajes nunca se cruzan ni
    // llegan al revés. Sirve igual por WiFi (socket) que por
    // broker (WebSocket): solo cambia el transporte.
    private class ClientSession(
        val sendRaw: (Message) -> Boolean,
        val closeRaw: () -> Unit
    ) {
        val queue = Channel<Message>(Channel.UNLIMITED)
    }

    // En modo broker: la conexión con el servidor y el código
    // de la sala que se muestra para compartir.
    private var brokerSocket: BrokerSocket? = null
    private val _roomCode = MutableStateFlow("")
    val roomCode: StateFlow<String> = _roomCode
    private val _brokerError = MutableStateFlow("")
    val brokerError: StateFlow<String> = _brokerError
    // Id de conexión del broker -> id de jugador ya registrado.
    private val brokerPeers = mutableMapOf<String, String>()
    private var brokerAttempts = 0

    // Conexiones abiertas, por identificador de jugador.
    private val clients = mutableMapOf<String, ClientSession>()

    // Se llama cuando un cliente manda un mensaje del juego.
    var onClientMessage: ((playerId: String, message: Message) -> Unit)? = null

    // Se llama cuando un cliente ya registrado se desconecta
    // (se salió, se le cayó la red o se le cerró la conexión).
    var onPlayerDisconnected: ((playerId: String, playerName: String) -> Unit)? = null

    // Cola de eventos del juego: los mensajes de los clientes
    // y los avisos de desconexión se atienden de uno en uno
    // en el hilo principal, igual que las acciones del propio
    // anfitrión en su pantalla. Antes cada mensaje se atendía
    // en el hilo de red que lo recibía y dos mensajes podían
    // tocar el motor y la pantalla a la vez. Ojo: esto no
    // escribe en la red; los envíos siguen saliendo por la
    // cola escritora de cada cliente, en su hilo de red.
    private val gameEvents = Channel<() -> Unit>(Channel.UNLIMITED)

    init {
        scope.launch(Dispatchers.Main) {
            for (event in gameEvents) {
                try {
                    event()
                } catch (e: Exception) {
                    Log.e("AdivinaQuien", "Error al atender un evento", e)
                }
            }
        }
    }

    private fun enqueueGameEvent(event: () -> Unit) {
        gameEvents.trySend(event)
    }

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
        if (brokerMode) {
            _players.value = listOf(
                Player(id = "host", name = hostName, isHost = true)
            )
            connectBroker()
            return 0
        }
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
            session.closeRaw()
        }
        brokerSocket?.close()
        gameEvents.close()
        scope.cancel()
    }

    // Cierra la conexión de un cliente. Su limpieza y el aviso
    // de onPlayerDisconnected corren solos al cerrarse el socket.
    fun disconnectClient(playerId: String) {
        val session = synchronized(clients) { clients[playerId] } ?: return
        session.closeRaw()
    }

    // Atiende a un cliente WiFi: espera su JoinRoom, lo
    // registra y queda escuchando sus mensajes del juego.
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
            playerId = registerClient(
                first,
                sendRaw = { message ->
                    try {
                        MessageFraming.write(output, message)
                        true
                    } catch (e: Exception) {
                        false
                    }
                },
                closeRaw = {
                    try {
                        socket.close()
                    } catch (e: Exception) {
                        // Ya estaba cerrado.
                    }
                }
            )
            if (playerId == null) {
                socket.close()
                return
            }
            while (true) {
                val message = MessageFraming.read(input) ?: break
                enqueueGameEvent {
                    onClientMessage?.invoke(playerId, message)
                }
            }
        } catch (e: Exception) {
            // El cliente se desconectó o hubo un error de red.
        } finally {
            playerId?.let { unregisterClient(it) }
            try {
                socket.close()
            } catch (e: Exception) {
                // Ya estaba cerrado.
            }
        }
    }

    // Registra a un cliente que pidió entrar, venga por WiFi
    // o por broker: revisa versión, contraseña, sala abierta
    // y cupo; si todo bien lo agrega, le manda RoomJoined y
    // avisa a todos. Devuelve su id, o null si fue rechazado
    // (ya se le mandó el motivo).
    private fun registerClient(
        first: Message.JoinRoom,
        sendRaw: (Message) -> Boolean,
        closeRaw: () -> Unit
    ): String? {
        if (first.version != PROTOCOL_VERSION) {
            sendRaw(
                Message.ErrorMessage(
                    "Tu aplicación está en una versión distinta. " +
                        "Actualízala para poder jugar."
                )
            )
            return null
        }
        if (!roomPasswordMatches(roomPassword, first.password)) {
            sendRaw(
                Message.ErrorMessage(
                    "Contraseña incorrecta. Revisa la contraseña " +
                        "de la sala e inténtalo otra vez."
                )
            )
            return null
        }
        val session = ClientSession(sendRaw, closeRaw)
        var playerId: String? = null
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
                    clients[id] = session
                    _players.value = _players.value +
                        Player(id = id, name = name, isHost = false)
                }
            }
        }
        val reason = rejection
        if (reason != null) {
            sendRaw(Message.ErrorMessage(reason))
            return null
        }
        val id = playerId ?: return null

        // La escritora de este cliente: manda en orden todo
        // lo que se encole para él.
        scope.launch {
            for (message in session.queue) {
                if (!session.sendRaw(message)) {
                    Log.e("AdivinaQuien", "No se pudo enviar a $id")
                    break
                }
            }
            // Si el envío falló, cerrar para que corra la
            // limpieza y el aviso de desconexión.
            session.closeRaw()
        }

        // RoomJoined va primero en su cola y PlayersUpdate
        // después: el orden se conserva.
        session.queue.trySend(
            Message.RoomJoined(playerId = id, players = _players.value)
        )
        broadcast(Message.PlayersUpdate(_players.value))
        return id
    }

    // Quita a un jugador de la sala y avisa a los demás.
    private fun unregisterClient(playerId: String) {
        val name = synchronized(clients) {
            val player = _players.value.firstOrNull { it.id == playerId }
            clients.remove(playerId)?.queue?.close()
            _players.value = _players.value.filter { it.id != playerId }
            player?.name
        } ?: return
        // Si el servidor se está apagando no se avisa: la sala
        // entera se cerró, no salió un jugador.
        if (!stopped) {
            broadcast(Message.PlayersUpdate(_players.value))
            enqueueGameEvent {
                onPlayerDisconnected?.invoke(playerId, name)
            }
        }
    }

    // --- Sala Online por broker con código ---

    // Se conecta al broker reclamando un código de sala. Si
    // el código ya está en uso, prueba con otro solo.
    private fun connectBroker() {
        val code = newRoomCode()
        val socket = BrokerSocket("$BROKER_URL/room/$code?role=host")
        brokerSocket = socket
        scope.launch {
            try {
                socket.connect(
                    onText = { text ->
                        when (val event = parseBrokerEvent(text)) {
                            is BrokerEvent.Welcome -> {
                                brokerAttempts = 0
                                _brokerError.value = ""
                                _roomCode.value = code
                            }
                            is BrokerEvent.BrokerError -> {
                                if (event.code == "code_taken" &&
                                    brokerAttempts < 5 && !stopped
                                ) {
                                    brokerAttempts++
                                    socket.close()
                                    connectBroker()
                                } else {
                                    _brokerError.value = event.text
                                }
                            }
                            is BrokerEvent.GameData ->
                                handleBrokerMessage(event, socket)
                            is BrokerEvent.PeerLeft -> {
                                val id = synchronized(brokerPeers) {
                                    brokerPeers.remove(event.id)
                                }
                                if (id != null) unregisterClient(id)
                            }
                            else -> {}
                        }
                    },
                    onClosed = {
                        if (!stopped && _roomCode.value == code) {
                            _brokerError.value =
                                "Se cortó la conexión con el servidor " +
                                    "online. Cierra la sala y créala " +
                                    "otra vez."
                        }
                    }
                )
            } catch (e: Exception) {
                if (!stopped) {
                    _brokerError.value =
                        "No se pudo conectar al servidor online. " +
                            "Revisa tu internet e inténtalo otra vez."
                }
            }
        }
    }

    // Mensaje de un invitado que llegó por el broker: el
    // primero debe ser su JoinRoom; los demás son del juego.
    private fun handleBrokerMessage(
        event: BrokerEvent.GameData,
        socket: BrokerSocket
    ) {
        val message = MessageFraming.decode(event.data)
        val knownId = synchronized(brokerPeers) { brokerPeers[event.from] }
        if (knownId != null) {
            enqueueGameEvent {
                onClientMessage?.invoke(knownId, message)
            }
            return
        }
        if (message !is Message.JoinRoom) return
        val id = registerClient(
            message,
            sendRaw = { outgoing ->
                socket.sendText(
                    brokerEnvelope(
                        event.from,
                        MessageFraming.encode(outgoing)
                    )
                )
            },
            closeRaw = {
                // Pedir al broker que desconecte a ese invitado.
                socket.sendText(
                    "{\"broker\":\"kick\",\"to\":\"${event.from}\"}"
                )
                val playerId = synchronized(brokerPeers) {
                    brokerPeers.remove(event.from)
                }
                if (playerId != null) unregisterClient(playerId)
            }
        )
        if (id != null) {
            synchronized(brokerPeers) { brokerPeers[event.from] = id }
        } else {
            socket.sendText(
                "{\"broker\":\"kick\",\"to\":\"${event.from}\"}"
            )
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
