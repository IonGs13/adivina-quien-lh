package com.jugador.adivinaquien.network.protocol

// Versión que los teléfonos comparan al entrar a una sala para
// asegurarse de que todos tienen la misma versión de la aplicación.
// Debe coincidir con versionCode en app/build.gradle.kts: al publicar
// una versión nueva se actualizan los dos números a la vez.
const val PROTOCOL_VERSION = 24
