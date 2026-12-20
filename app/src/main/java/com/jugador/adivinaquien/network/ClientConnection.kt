package com.jugador.adivinaquien.network

import com.jugador.adivinaquien.network.protocol.Message
import com.jugador.adivinaquien.network.protocol.MessageFraming
import com.jugador.adivinaquien.network.protocol.PROTOCOL_VERSION
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean

// Conexión del cliente con el teléfono anfitrión.
class ClientConnection {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var socket: Socket? = null

    // Cola de envío: una sola corrutina escritora saca los
    // mensajes y los escribe en orden, así dos mensajes nunca
    // se cruzan ni llegan al revés.
    private val queue = Channel<Message>(Channel.UNLIMITED)

    // true si el cierre fue porque nosotros llamamos close():
    // en ese caso no se avisa onDisconnected.
    @Volatile
    private var closedByUser = false

    // onDisconnected se avisa una sola vez.
    private val disconnectedNotified = AtomicBoolean(false)

    // Se conecta, pide entrar a la sala y queda escuchando
    // los mensajes del anfitrión.
    suspend fun connect(
        host: String,
        port: Int,
        playerName: String,
        password: String = "",
        onMessage: (Message) -> Unit,
        onDisconnected: () -> Unit
    ) {
        withContext(Dispatchers.IO) {
            val newSocket = Socket()
            try {
                newSocket.connect(InetSocketAddress(host, port), 5000)
                socket = newSocket
                val input = DataInputStream(newSocket.getInputStream())
                val output = DataOutputStream(newSocket.getOutputStream())

                // El JoinRoom se escribe directo, antes de arrancar
                // la escritora, para que siempre sea el primer
                // mensaje que recibe el anfitrión.
                MessageFraming.write(
                    output,
                    Message.JoinRoom(
                        playerName,
                        version = PROTOCOL_VERSION,
                        password = password
                    )
                )

                // La escritora: manda en orden lo que se encole.
                scope.launch {
                    for (message in queue) {
                        try {
                            MessageFraming.write(output, message)
                        } catch (e: Exception) {
                            break
                        }
                    }
                    // Si la escritura falló, cerrar el socket para
                    // que la lectora termine y avise la desconexión.
                    try {
                        newSocket.close()
                    } catch (e: Exception) {
                        // Ya estaba cerrado.
                    }
                }

                // La lectora: avisa cada mensaje en el hilo
                // principal, en el orden en que llegaron.
                scope.launch {
                    try {
                        while (true) {
                            val message = MessageFraming.read(input) ?: break
                            withContext(Dispatchers.Main) { onMessage(message) }
                        }
                    } catch (e: Exception) {
                        // Se cortó la conexión.
                    }
                    if (!closedByUser &&
                        disconnectedNotified.compareAndSet(false, true)
                    ) {
                        withContext(Dispatchers.Main) { onDisconnected() }
                    }
                }
            } catch (e: Exception) {
                try {
                    newSocket.close()
                } catch (ignored: Exception) {
                    // Ya estaba cerrado.
                }
                throw e
            }
        }
    }

    // Solo encola el mensaje; la escritora lo manda en orden.
    fun send(message: Message) {
        queue.trySend(message)
    }

    fun close() {
        closedByUser = true
        queue.close()
        try {
            socket?.close()
        } catch (e: Exception) {
            // Ya estaba cerrado.
        }
        scope.cancel()
    }
}
