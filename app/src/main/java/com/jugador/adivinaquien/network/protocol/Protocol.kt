package com.jugador.adivinaquien.network.protocol

// Versión que los teléfonos comparan al entrar a una sala para
// asegurarse de que todos tienen la misma versión de la aplicación.
// Sube solo cuando cambia el protocolo de mensajes (por
// ejemplo al agregar un campo nuevo), para que nadie juegue
// mezclando versiones que no se entienden. La 29 agregó el
// número de aviso de turno (turnSeq).
const val PROTOCOL_VERSION = 29

// Puerto fijo de la sala: así, para entrar por IP (por ejemplo
// con una VPN como Tailscale), basta escribir la IP del
// anfitrión. Si el puerto está ocupado, el anfitrión usa otro
// y su pantalla muestra el puerto que quedó.
const val ROOM_PORT = 39117

// Contraseña de sala: si el anfitrión no puso ninguna (vacía),
// entra cualquiera; si puso una, debe coincidir exacta.
fun roomPasswordMatches(expected: String, provided: String): Boolean =
    expected.isEmpty() || expected == provided
