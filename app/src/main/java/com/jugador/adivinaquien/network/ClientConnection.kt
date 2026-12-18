package com.jugador.adivinaquien.network

import com.jugador.adivinaquien.network.protocol.Message
import com.jugador.adivinaquien.network.protocol.MessageFraming
import com.jugador.adivinaquien.network.protocol.PROTOCOL_VERSION
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket

// Conexión del cliente con el teléfono anfitrión.
class ClientConnection {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var socket: Socket? = null
    private var output: DataOutputStream? = null

    // Se conecta, pide entrar a la sala y queda escuchando
    // los mensajes del anfitrión.
    suspend fun connect(
        host: String,
        port: Int,
        playerName: String,
        onMessage: (Message) -> Unit,
        onDisconnected: () -> Unit
    ) {
        withContext(Dispatchers.IO) {
            val newSocket = Socket()
            newSocket.connect(InetSocketAddress(host, port), 5000)
            socket = newSocket
            val input = DataInputStream(newSocket.getInputStream())
            val out = DataOutputStream(newSocket.getOutputStream())
            output = out

            MessageFraming.write(out, Message.JoinRoom(playerName, version = PROTOCOL_VERSION))

            scope.launch {
                try {
                    while (true) {
                        val message = MessageFraming.read(input) ?: break
                        withContext(Dispatchers.Main) { onMessage(message) }
                    }
                } catch (e: Exception) {
                    // Se cortó la conexión.
                }
                withContext(Dispatchers.Main) { onDisconnected() }
            }
        }
    }

    fun send(message: Message) {
        scope.launch {
            output?.let { MessageFraming.write(it, message) }
        }
    }

    fun close() {
        try {
            socket?.close()
        } catch (e: Exception) {
            // Ya estaba cerrado.
        }
        scope.cancel()
    }
}
