package com.jugador.adivinaquien.data.models

import kotlinx.serialization.Serializable

// Un personaje que los jugadores pueden adivinar.
// imagePath es la ruta de su imagen dentro de assets,
// por ejemplo "categories/heroes/hero_solar.webp".
@Serializable
data class Character(
    val id: String,
    val name: String,
    val imagePath: String,
    val category: String,
    // Dirección de donde se descarga la imagen al compilar.
    val imageUrl: String? = null,
    // Punto focal de la foto para el recorte de la tarjeta:
    // 0.0 es arriba/izquierda y 1.0 abajo/derecha. Por defecto
    // se prioriza el rostro o sujeto principal, nunca un
    // recorte ciego centrado que corte cabezas.
    val focalX: Float = 0.5f,
    val focalY: Float = 0.30f
)

// Una categoría de personajes, por ejemplo Héroes o Películas.
// folder es la carpeta dentro de assets/categories donde
// viven su characters.json y sus imágenes.
@Serializable
data class Category(
    val id: String,
    val name: String,
    val folder: String
)

// Un jugador dentro de una sala.
@Serializable
data class Player(
    val id: String,
    val name: String,
    val isHost: Boolean
)

// Las etapas por las que pasa una partida.
@Serializable
enum class GamePhase {
    LOBBY,
    CATEGORY_SELECTION,
    CHARACTER_ASSIGNMENT,
    GAMEPLAY,
    GAME_OVER
}

// El estado general de la partida, tal como lo conoce el anfitrión.
// No guarda los personajes secretos: esos viven aparte y nunca
// se le envía a un jugador su propio personaje secreto.
@Serializable
data class GameState(
    val phase: GamePhase = GamePhase.LOBBY,
    val category: Category? = null,
    val players: List<Player> = emptyList(),
    val currentTurnPlayerId: String? = null,
    val winnerId: String? = null
)
