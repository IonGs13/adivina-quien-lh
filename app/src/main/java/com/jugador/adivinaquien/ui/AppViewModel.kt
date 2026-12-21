package com.jugador.adivinaquien.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import com.jugador.adivinaquien.data.CategoryRepository
import com.jugador.adivinaquien.data.models.Category
import com.jugador.adivinaquien.data.models.Character
import com.jugador.adivinaquien.data.models.Player
import com.jugador.adivinaquien.game.GameEngine
import com.jugador.adivinaquien.network.ClientConnection
import com.jugador.adivinaquien.network.DiscoveredRoom
import com.jugador.adivinaquien.network.HostServer
import com.jugador.adivinaquien.network.NsdHelper
import com.jugador.adivinaquien.network.protocol.Message

// Pantallas de la aplicación. Se cambia de pantalla con
// estado, sin biblioteca de navegación.
enum class Screen {
    HOME, PLAYER_COUNT, CATEGORY, PICKER, BOARD, WINNER,
    LOBBY_HOST, JOIN, LOBBY_CLIENT, MP_CATEGORY, MP_PICKER,
    MP_WAITING, MP_BOARD, MP_WINNER, MP_MESSAGE
}

// Todo el estado de la aplicación vive en el ViewModel:
// girar el teléfono o recrear la pantalla ya no pierde
// la sala, la conexión ni la partida.
class AppViewModel(application: Application) : AndroidViewModel(application) {

    val repository = CategoryRepository(application)
    val categories: List<Category> = repository.loadCategories()
    val nsdHelper = NsdHelper(application)
    val prefs = application.getSharedPreferences(
        "adivinaquien", Context.MODE_PRIVATE
    )

    val screen = mutableStateOf(Screen.HOME)
    val category = mutableStateOf<Category?>(null)
    val characters = mutableStateOf<List<Character>>(emptyList())
    val engine = mutableStateOf<GameEngine?>(null)
    val playerName = mutableStateOf(prefs.getString("nombre", "") ?: "")
    val maxPlayers = mutableStateOf(2)
    // Contraseña opcional al crear la sala (vacía = sin contraseña)
    // y puerto que quedó abierto, para mostrarlo en la sala.
    val roomPassword = mutableStateOf("")
    val hostPort = mutableStateOf(0)
    val pendingLocalMode = mutableStateOf(false)
    // Modo elegido en la pestaña principal: false = WiFi Local,
    // true = Online (broker con código de sala). Se conserva en sala y partida
    // para que las etiquetas digan el modo correcto.
    val onlineMode = mutableStateOf(false)
    val localPlayers = mutableStateOf<List<Player>>(emptyList())
    val lobbyPlayers = mutableStateOf<List<Player>>(emptyList())
    val clientConnection = mutableStateOf<ClientConnection?>(null)
    val pendingRoom = mutableStateOf<DiscoveredRoom?>(null)
    val hostServer = mutableStateOf<HostServer?>(null)
    val mpEngine = mutableStateOf<GameEngine?>(null)
    val mpCategory = mutableStateOf<Category?>(null)
    val mpCharacters = mutableStateOf<List<Character>>(emptyList())
    val mpTargetName = mutableStateOf("")
    val mpTargetId = mutableStateOf("")
    val myPlayerId = mutableStateOf("")
    val isHostMp = mutableStateOf(false)
    val winnerName = mutableStateOf("")
    val winnerSecretName = mutableStateOf("")
    val mpMessage = mutableStateOf("")
    val lobbyStatus = mutableStateOf("Conectando…")
    val assignedCharacterName = mutableStateOf("")
    val revealLines = mutableStateOf<List<String>>(emptyList())
    val playerStatuses = mutableStateOf<Map<String, String>>(emptyMap())
    val currentTurnPlayerId = mutableStateOf("")
    val turnOrder = mutableStateOf<List<String>>(emptyList())
    val endedMessage = mutableStateOf("")

    val assignAcked = mutableStateListOf<String>()
    val chosenIds = mutableStateListOf<String>()

    override fun onCleared() {
        // Cierre limpio: nada de servidor, conexión ni anuncio
        // NSD colgados cuando la aplicación se cierra de verdad.
        nsdHelper.unregisterRoom()
        nsdHelper.stopDiscovery()
        hostServer.value?.stop()
        clientConnection.value?.close()
        super.onCleared()
    }
}
