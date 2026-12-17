package com.jugador.adivinaquien.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jugador.adivinaquien.data.CategoryRepository
import com.jugador.adivinaquien.data.models.Category
import com.jugador.adivinaquien.data.models.Character
import com.jugador.adivinaquien.data.models.Player
import com.jugador.adivinaquien.game.GameEngine
import com.jugador.adivinaquien.game.GuessResult
import com.jugador.adivinaquien.network.ClientConnection
import com.jugador.adivinaquien.network.DiscoveredRoom
import com.jugador.adivinaquien.network.HostServer
import com.jugador.adivinaquien.network.NsdHelper
import com.jugador.adivinaquien.network.protocol.Message
import kotlinx.coroutines.launch

// Pantallas de la aplicación. Por ahora se cambia de pantalla
// con estado, sin biblioteca de navegación.
private enum class Screen { HOME, CATEGORY, PICKER, BOARD, WINNER, LOBBY_HOST, JOIN, LOBBY_CLIENT, MP_CATEGORY, MP_PICKER, MP_WAITING, MP_BOARD, MP_WINNER }

// Jugadores de la partida de prueba en un solo teléfono.
// En la fase de red serán jugadores reales en otros teléfonos.
private val testPlayers = listOf(
    Player("tu", "Tú", isHost = true),
    Player("bot1", "Jugador 2", isHost = false),
    Player("bot2", "Jugador 3", isHost = false)
)

@Composable
fun AdivinaQuienApp() {
    val context = LocalContext.current
    val repository = remember { CategoryRepository(context) }
    val categories = remember { repository.loadCategories() }

    var screen by remember { mutableStateOf(Screen.HOME) }
    var category by remember { mutableStateOf<Category?>(null) }
    var characters by remember { mutableStateOf<List<Character>>(emptyList()) }
    var engine by remember { mutableStateOf<GameEngine?>(null) }
    var playerName by remember { mutableStateOf("") }
    var lobbyPlayers by remember { mutableStateOf<List<Player>>(emptyList()) }
    var clientConnection by remember { mutableStateOf<ClientConnection?>(null) }
    var pendingRoom by remember { mutableStateOf<DiscoveredRoom?>(null) }
    var hostServer by remember { mutableStateOf<HostServer?>(null) }
    val nsdHelper = remember { NsdHelper(context) }
    var mpEngine by remember { mutableStateOf<GameEngine?>(null) }
    var mpCategory by remember { mutableStateOf<Category?>(null) }
    var mpCharacters by remember { mutableStateOf<List<Character>>(emptyList()) }
    var mpTargetName by remember { mutableStateOf("") }
    var myPlayerId by remember { mutableStateOf("") }
    var isHostMp by remember { mutableStateOf(false) }
    var winnerName by remember { mutableStateOf("") }
    var winnerSecretName by remember { mutableStateOf("") }
    var mpMessage by remember { mutableStateOf("") }
    var lobbyStatus by remember { mutableStateOf("Conectando…") }
    var lastGameStarted by remember { mutableStateOf<Message.GameStarted?>(null) }
    var mpTargetId by remember { mutableStateOf("") }
    val assignAcked = remember { mutableStateListOf<String>() }
    val chosenIds = remember { mutableStateListOf<String>() }
    var diagCount by remember { mutableStateOf(0) }
    var diagLast by remember { mutableStateOf("ninguno") }
    var playerStatuses by remember {
        mutableStateOf<Map<String, String>>(emptyMap())
    }
    val appScope = rememberCoroutineScope()

    // Estado visible de cada jugador, sin revelar secretos.
    fun broadcastStatuses() {
        val players = hostServer?.players?.value ?: return
        val statuses = players.associate { player ->
            player.id to when {
                player.id in chosenIds -> "ya eligió · esperando"
                player.isHost || player.id in assignAcked ->
                    "eligiendo personaje"
                mpEngine != null -> "esperando asignación"
                else -> "en la sala"
            }
        }
        playerStatuses = statuses
        hostServer?.broadcast(Message.StatusUpdate(statuses))
    }

    fun statusLines(): String {
        val players = if (isHostMp) {
            hostServer?.players?.value ?: emptyList()
        } else {
            lobbyPlayers
        }
        if (players.isEmpty()) return ""
        return players.joinToString("\n") { player ->
            val state = playerStatuses[player.id] ?: "en la sala"
            "• ${player.name}: $state"
        }
    }

    // Cuando el motor del anfitrión entra en juego, avisa a todos.
    fun checkGameplayStarted() {
        val engine = mpEngine ?: return
        if (engine.phase == com.jugador.adivinaquien.data.models.GamePhase.GAMEPLAY) {
            val players = hostServer?.players?.value ?: emptyList()
            playerStatuses = players.associate { it.id to "adivinando" }
            hostServer?.broadcast(Message.StatusUpdate(playerStatuses))
            hostServer?.broadcast(Message.GameplayStarted)
            screen = Screen.MP_BOARD
        }
    }

    // El anfitrión anuncia el ganador y revela los secretos.
    fun announceWinner(winnerId: String) {
        val engine = mpEngine ?: return
        val players = hostServer?.players?.value ?: emptyList()
        val winner = players.firstOrNull { it.id == winnerId }
        val secrets = players.associate { it.id to (engine.secretFor(it.id) ?: "") }
        hostServer?.broadcast(
            Message.GameOver(
                winnerId = winnerId,
                winnerName = winner?.name ?: "",
                secrets = secrets
            )
        )
        winnerName = winner?.name ?: ""
        winnerSecretName = mpCharacters
            .firstOrNull { it.id == secrets[winnerId] }?.name ?: ""
        screen = Screen.MP_WINNER
    }

    when (screen) {
        Screen.HOME -> HomeScreen(
            playerName = playerName,
            onPlayerNameChange = { playerName = it },
            onPlay = { screen = Screen.CATEGORY },
            onCreateRoom = {
                val server = HostServer()
                val hostName = playerName.ifBlank { "Anfitrión" }
                val port = server.start(hostName)
                nsdHelper.registerRoom(hostName, port)
                hostServer = server
                screen = Screen.LOBBY_HOST
            },
            onJoinRoom = { screen = Screen.JOIN }
        )

        Screen.LOBBY_HOST -> HostLobbyScreen(
            hostName = playerName.ifBlank { "Anfitrión" },
            server = hostServer,
            onServerReady = { server ->
                isHostMp = true
                myPlayerId = "host"
                server.onClientMessage = { senderId, message ->
                    when (message) {
                        is Message.AssignAck -> {
                            if (senderId !in assignAcked) assignAcked.add(senderId)
                            broadcastStatuses()
                            Log.d("AdivinaQuien-Assign",
                                "Acuse de asignación de $senderId; " +
                                    "confirmados: ${assignAcked.size}")
                        }
                        is Message.CharacterChosen -> {
                            val engine = mpEngine
                            val expected = engine?.targetFor(senderId)
                            Log.d("AdivinaQuien-Assign",
                                "CharacterChosen de $senderId para " +
                                    "${message.forPlayerId} " +
                                    "(esperado: $expected)")
                            if (engine != null && expected != null &&
                                (message.forPlayerId.isEmpty() ||
                                    message.forPlayerId == expected)
                            ) {
                                val accepted = engine.chooseSecret(
                                    senderId, message.characterId
                                )
                                Log.d("AdivinaQuien-Assign",
                                    "Elección de $senderId aceptada: $accepted")
                                if (accepted) {
                                    if (senderId !in chosenIds) {
                                        chosenIds.add(senderId)
                                    }
                                    broadcastStatuses()
                                    checkGameplayStarted()
                                } else {
                                    server.sendTo(
                                        senderId, Message.CharacterRejected
                                    )
                                }
                            }
                        }
                        is Message.GuessCharacter -> {
                            val result = mpEngine?.guess(senderId, message.characterId)
                            if (result == GuessResult.CORRECT) {
                                announceWinner(senderId)
                            } else if (result == GuessResult.WRONG) {
                                server.sendTo(
                                    senderId,
                                    Message.GuessWrong(message.characterId)
                                )
                            }
                        }
                        else -> {}
                    }
                }
            },
            onStart = { screen = Screen.MP_CATEGORY },
            onExit = {
                nsdHelper.unregisterRoom()
                hostServer?.stop()
                hostServer = null
                screen = Screen.HOME
            }
        )

        Screen.CATEGORY -> CategoryScreen(
            categories = categories,
            onCategorySelected = { selected ->
                category = selected
                characters = repository.loadCharacters(selected)
                val newEngine = GameEngine(testPlayers, characters)
                // Los jugadores simulados eligen al azar.
                val options = characters.shuffled()
                newEngine.chooseSecret("bot1", options[0].id)
                newEngine.chooseSecret("bot2", options[1].id)
                engine = newEngine
                screen = Screen.PICKER
            },
            onBack = { screen = Screen.HOME }
        )

        Screen.PICKER -> {
            val currentEngine = engine
            val targetId = currentEngine?.targetFor("tu") ?: ""
            PickerScreen(
                targetName = testPlayers
                    .firstOrNull { it.id == targetId }?.name ?: "",
                characters = characters,
                onCharacterSelected = { character ->
                    if (currentEngine?.chooseSecret("tu", character.id) == true) {
                        screen = Screen.BOARD
                    }
                }
            )
        }

        Screen.BOARD -> {
            val currentEngine = engine
            if (currentEngine != null) {
                BoardScreen(
                    categoryName = category?.name ?: "",
                    characters = characters,
                    engine = currentEngine,
                    onWin = {
                        winnerSecretName = characters
                            .firstOrNull {
                                it.id == currentEngine.secretFor("tu")
                            }?.name ?: ""
                        screen = Screen.WINNER
                    },
                    onExit = { screen = Screen.HOME }
                )
            }
        }

        Screen.WINNER -> WinnerScreen(
            secretName = winnerSecretName,
            onPlayAgain = {
                val currentEngine = engine
                if (currentEngine != null) {
                    currentEngine.reset()
                    val options = characters.shuffled()
                    currentEngine.chooseSecret("bot1", options[0].id)
                    currentEngine.chooseSecret("bot2", options[1].id)
                    screen = Screen.PICKER
                } else {
                    screen = Screen.CATEGORY
                }
            },
            onHome = { screen = Screen.HOME }
        )

        Screen.JOIN -> JoinScreen(
            onRoomSelected = { room ->
                val connection = ClientConnection()
                clientConnection = connection
                pendingRoom = room
                lobbyStatus = "Conectando…"
                screen = Screen.LOBBY_CLIENT
                appScope.launch {
                    try {
                        connection.connect(
                            host = room.host,
                            port = room.port,
                            playerName = playerName.ifBlank { "Jugador" },
                            onMessage = { message ->
                                diagCount += 1
                                diagLast = when (message) {
                                    is Message.RoomJoined -> "entrada a la sala"
                                    is Message.PlayersUpdate -> "lista de jugadores"
                                    is Message.AssignTarget -> "asignación"
                                    is Message.GameStarted -> "inicio de partida"
                                    is Message.GameplayStarted -> "a adivinar"
                                    is Message.CharacterRejected -> "elección rechazada"
                                    is Message.StatusUpdate -> "estado de jugadores"
                                    is Message.GuessWrong -> "adivinanza fallida"
                                    is Message.GameOver -> "fin de la partida"
                                    is Message.ReturnToLobby -> "volver a la sala"
                                    is Message.ErrorMessage -> "error"
                                    else -> "otro"
                                }
                                when (message) {
                                    is Message.RoomJoined -> {
                                        myPlayerId = message.playerId
                                        lobbyPlayers = message.players
                                        lobbyStatus = "Ya estás en la sala. " +
                                            "Espera a que el anfitrión empiece."
                                    }
                                    is Message.PlayersUpdate ->
                                        lobbyPlayers = message.players
                                    is Message.ErrorMessage ->
                                        lobbyStatus = message.text
                                    is Message.GameStarted -> {
                                        Log.d("AdivinaQuien-Assign",
                                            "GameStarted recibido; yo soy " +
                                                "$myPlayerId, mi destino: " +
                                                "${message.assignments[myPlayerId]}")
                                        val cat = categories
                                            .firstOrNull { it.id == message.categoryId }
                                        if (cat != null &&
                                            screen == Screen.LOBBY_CLIENT
                                        ) {
                                            mpCategory = cat
                                            mpCharacters = repository.loadCharacters(cat)
                                            mpTargetId =
                                                message.assignments[myPlayerId] ?: ""
                                            mpTargetName =
                                                message.targetNames[myPlayerId] ?: ""
                                            isHostMp = false
                                            screen = Screen.MP_PICKER
                                            Log.d("AdivinaQuien-Assign",
                                                "Abriendo elección para " +
                                                    mpTargetName)
                                            connection.send(Message.AssignAck)
                                        } else if (cat == null) {
                                            lobbyStatus = "Llegó la asignación " +
                                                "pero no se encontró la " +
                                                "categoría ${message.categoryId}."
                                        }
                                    }
                                    is Message.AssignTarget -> {
                                        Log.d("AdivinaQuien-Assign",
                                            "AssignTarget recibido: destino " +
                                                "${message.targetId} " +
                                                "(${message.targetName})")
                                        val cat = categories
                                            .firstOrNull { it.id == message.categoryId }
                                        if (cat != null &&
                                            (screen == Screen.LOBBY_CLIENT ||
                                                screen == Screen.MP_PICKER)
                                        ) {
                                            mpCategory = cat
                                            mpCharacters = repository.loadCharacters(cat)
                                            mpTargetId = message.targetId
                                            mpTargetName = message.targetName
                                            isHostMp = false
                                            screen = Screen.MP_PICKER
                                            Log.d("AdivinaQuien-Assign",
                                                "Abriendo elección para " +
                                                    mpTargetName)
                                            connection.send(Message.AssignAck)
                                        } else if (cat == null) {
                                            lobbyStatus = "Llegó la asignación " +
                                                "pero no se encontró la " +
                                                "categoría ${message.categoryId}."
                                        }
                                    }
                                    is Message.StatusUpdate ->
                                        playerStatuses = message.statuses
                                    is Message.CharacterRejected -> {
                                        mpMessage = "Ese personaje ya fue " +
                                            "elegido para otro jugador. " +
                                            "Elige otro."
                                        screen = Screen.MP_PICKER
                                    }
                                    is Message.GameplayStarted ->
                                        screen = Screen.MP_BOARD
                                    is Message.GuessWrong -> {
                                        val name = mpCharacters
                                            .firstOrNull { it.id == message.characterId }
                                            ?.name ?: ""
                                        mpMessage = "No es $name. " +
                                            "No pasa nada, sigue intentando."
                                    }
                                    is Message.GameOver -> {
                                        winnerName = message.winnerName
                                        winnerSecretName = mpCharacters
                                            .firstOrNull {
                                                it.id == message.secrets[message.winnerId]
                                            }?.name ?: ""
                                        screen = Screen.MP_WINNER
                                    }
                                    is Message.ReturnToLobby ->
                                        screen = Screen.LOBBY_CLIENT
                                    else -> {}
                                }
                            },
                            onDisconnected = {
                                lobbyStatus = "Se cortó la conexión con la sala."
                            }
                        )
                    } catch (e: Exception) {
                        lobbyStatus = "No se pudo conectar a la sala."
                    }
                }
            },
            onBack = { screen = Screen.HOME }
        )

        Screen.LOBBY_CLIENT -> LobbyContent(
            title = "Sala de ${pendingRoom?.hostName ?: ""}",
            status = lobbyStatus +
                "\nEsperando a que el anfitrión elija la categoría…" +
                "\nMensajes recibidos: $diagCount · Último: $diagLast",
            players = lobbyPlayers,
            onExit = {
                clientConnection?.close()
                clientConnection = null
                lobbyPlayers = emptyList()
                screen = Screen.HOME
            }
        )

        Screen.MP_CATEGORY -> CategoryScreen(
            categories = categories,
            onCategorySelected = { selected ->
                val server = hostServer
                val players = server?.players?.value ?: emptyList()
                if (server != null && players.size >= 2) {
                    mpCategory = selected
                    mpCharacters = repository.loadCharacters(selected)
                    val engine = GameEngine(players, mpCharacters)
                    mpEngine = engine
                    // Se avisa a todos a la vez quién le elige a quién.
                    val assignments = players.associate {
                        it.id to (engine.targetFor(it.id) ?: "")
                    }
                    val targetNames = players.associate { player ->
                        val targetId = assignments[player.id] ?: ""
                        player.id to (players
                            .firstOrNull { it.id == targetId }?.name ?: "")
                    }
                    val started = Message.GameStarted(
                        selected.id, assignments, targetNames
                    )
                    lastGameStarted = started
                    assignAcked.clear()
                    chosenIds.clear()
                    Log.d("AdivinaQuien-Assign",
                        "Asignaciones generadas: $assignments")
                    players.filter { !it.isHost }.forEach { player ->
                        val targetId = assignments[player.id] ?: ""
                        val ok = server.sendTo(
                            player.id,
                            Message.AssignTarget(
                                categoryId = selected.id,
                                targetId = targetId,
                                targetName = targetNames[player.id] ?: ""
                            )
                        )
                        Log.d("AdivinaQuien-Assign",
                            "AssignTarget enviado a ${player.id} " +
                                "-> $targetId (ok=$ok)")
                    }
                    server.broadcast(started)
                    broadcastStatuses()
                    val clientIds = players.filter { !it.isHost }.map { it.id }
                    appScope.launch {
                        repeat(20) {
                            kotlinx.coroutines.delay(2000)
                            val missing = clientIds.filter { it !in assignAcked }
                            if (missing.isEmpty()) return@launch
                            Log.d("AdivinaQuien-Assign",
                                "Reenviando asignación a: $missing")
                            missing.forEach { id ->
                                server.sendTo(
                                    id,
                                    Message.AssignTarget(
                                        categoryId = selected.id,
                                        targetId = assignments[id] ?: "",
                                        targetName = targetNames[id] ?: ""
                                    )
                                )
                            }
                            server.broadcast(started)
                        }
                    }
                    val hostTargetId = engine.targetFor("host") ?: ""
                    mpTargetId = hostTargetId
                    mpTargetName = players
                        .firstOrNull { it.id == hostTargetId }?.name ?: ""
                    screen = Screen.MP_PICKER
                }
            },
            onBack = { screen = Screen.LOBBY_HOST }
        )

        Screen.MP_PICKER -> if (mpTargetName.isEmpty() || mpCharacters.isEmpty()) {
            WaitingScreen(text = "Preparando asignación…")
        } else PickerScreen(
            targetName = mpTargetName,
            characters = mpCharacters,
            message = listOf(mpMessage, statusLines())
                .filter { it.isNotEmpty() }
                .joinToString("\n\n"),
            onCharacterSelected = { character ->
                if (isHostMp) {
                    if (mpEngine?.chooseSecret("host", character.id) == true) {
                        if ("host" !in chosenIds) chosenIds.add("host")
                        broadcastStatuses()
                        screen = Screen.MP_WAITING
                        checkGameplayStarted()
                    }
                } else {
                    Log.d("AdivinaQuien-Assign",
                        "Enviando CharacterChosen para $mpTargetId")
                    mpMessage = ""
                    clientConnection?.send(
                        Message.CharacterChosen(character.id, mpTargetId)
                    )
                    screen = Screen.MP_WAITING
                }
            }
        )

        Screen.MP_WAITING -> WaitingScreen(
            text = "Esperando a que todos elijan su personaje…\n\n" +
                statusLines() +
                if (isHostMp) {
                    "\n\nConfirmaron su asignación: ${assignAcked.size}."
                } else {
                    ""
                },
            onResend = if (isHostMp) {
                {
                    lastGameStarted?.let { hostServer?.broadcast(it) }
                }
            } else {
                null
            }
        )

        Screen.MP_BOARD -> MpBoardScreen(
            categoryName = mpCategory?.name ?: "",
            characters = mpCharacters,
            message = mpMessage,
            onMessageChange = { mpMessage = it },
            onGuess = { character ->
                if (isHostMp) {
                    val result = mpEngine?.guess("host", character.id)
                    if (result == GuessResult.CORRECT) {
                        announceWinner("host")
                    } else if (result == GuessResult.WRONG) {
                        mpMessage = "No es ${character.name}. " +
                            "No pasa nada, sigue intentando."
                    }
                } else {
                    clientConnection?.send(Message.GuessCharacter(character.id))
                }
            }
        )

        Screen.MP_WINNER -> MpWinnerScreen(
            winnerName = winnerName,
            secretName = winnerSecretName,
            isHost = isHostMp,
            onPlayAgain = {
                hostServer?.broadcast(Message.ReturnToLobby)
                screen = Screen.LOBBY_HOST
            },
            onHome = {
                if (isHostMp) {
                    nsdHelper.unregisterRoom()
                    hostServer?.stop()
                    hostServer = null
                } else {
                    clientConnection?.close()
                    clientConnection = null
                }
                screen = Screen.HOME
            }
        )
    }
}

@Composable
private fun WaitingScreen(text: String, onResend: (() -> Unit)? = null) {
    // Reenvía el aviso de inicio por si a algún teléfono no le llegó.
    LaunchedEffect(onResend) {
        val resend = onResend
        while (resend != null) {
            kotlinx.coroutines.delay(3000)
            resend()
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = text, textAlign = TextAlign.Center)
    }
}

// Tablero multijugador: descartes privados en este teléfono
// y la adivinanza la valida el anfitrión.
@Composable
private fun MpBoardScreen(
    categoryName: String,
    characters: List<Character>,
    message: String,
    onMessageChange: (String) -> Unit,
    onGuess: (Character) -> Unit
) {
    var eliminatedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var guessMode by remember { mutableStateOf(false) }
    val shownMessage = message.ifBlank {
        "Toca un personaje para descartarlo de tu tablero."
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Tu tablero · $categoryName",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Es tu turno: pregunta en voz alta, descarta " +
                "personajes y adivina quién eres."
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(shownMessage)
        Spacer(modifier = Modifier.height(16.dp))
        Box(modifier = Modifier.weight(1f)) {
            CharacterGrid(
                characters = characters,
                eliminatedIds = eliminatedIds,
                onCharacterClick = { character ->
                    if (guessMode) {
                        guessMode = false
                        onGuess(character)
                        eliminatedIds = eliminatedIds + character.id
                    } else {
                        eliminatedIds = if (character.id in eliminatedIds) {
                            eliminatedIds - character.id
                        } else {
                            eliminatedIds + character.id
                        }
                    }
                }
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = {
                guessMode = !guessMode
                onMessageChange(
                    if (guessMode) {
                        "Toca el personaje que crees que eres tú."
                    } else {
                        "Toca un personaje para descartarlo de tu tablero."
                    }
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (guessMode) "Cancelar adivinanza" else "¡Ya sé quién soy! Adivinar")
        }
    }
}

@Composable
private fun MpWinnerScreen(
    winnerName: String,
    secretName: String,
    isHost: Boolean,
    onPlayAgain: () -> Unit,
    onHome: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "¡$winnerName ganó!",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Su personaje secreto era $secretName.",
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(32.dp))
        if (isHost) {
            Button(onClick = onPlayAgain, modifier = Modifier.fillMaxWidth()) {
                Text("Jugar otra vez")
            }
            Spacer(modifier = Modifier.height(12.dp))
        } else {
            Text(
                text = "Espera a que el anfitrión decida si juegan otra vez.",
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
        OutlinedButton(onClick = onHome, modifier = Modifier.fillMaxWidth()) {
            Text("Salir")
        }
    }
}

@Composable
private fun HomeScreen(
    playerName: String,
    onPlayerNameChange: (String) -> Unit,
    onPlay: () -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Adivina Quién",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Adivina tu personaje secreto antes que los demás.",
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        OutlinedTextField(
            value = playerName,
            onValueChange = onPlayerNameChange,
            label = { Text("Tu nombre") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onCreateRoom, modifier = Modifier.fillMaxWidth()) {
            Text("Crear sala")
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(onClick = onJoinRoom, modifier = Modifier.fillMaxWidth()) {
            Text("Unirse a una sala")
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(onClick = onPlay, modifier = Modifier.fillMaxWidth()) {
            Text("Jugar en este teléfono")
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Para jugar con otros teléfonos, todos deben estar " +
                "conectados a la misma red WiFi.",
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

// Sala del anfitrión: anuncia la sala en la WiFi y muestra
// los jugadores que van entrando.
@Composable
private fun HostLobbyScreen(
    hostName: String,
    server: HostServer?,
    onServerReady: (HostServer) -> Unit,
    onStart: () -> Unit,
    onExit: () -> Unit
) {
    LaunchedEffect(server) {
        if (server != null) onServerReady(server)
    }
    val players by (server?.players
        ?: kotlinx.coroutines.flow.MutableStateFlow(emptyList())).collectAsState()

    LobbyContent(
        title = "Sala de $hostName",
        status = if (players.size < 2) {
            "Esperando jugadores en la misma WiFi…"
        } else {
            "Ya pueden empezar la partida."
        },
        players = players,
        onStart = if (players.size >= 2) onStart else null,
        onExit = onExit
    )
}

// Busca salas en la WiFi y deja elegir una.
@Composable
private fun JoinScreen(
    onRoomSelected: (DiscoveredRoom) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val nsd = remember { NsdHelper(context) }
    var rooms by remember { mutableStateOf<List<DiscoveredRoom>>(emptyList()) }

    DisposableEffect(Unit) {
        nsd.discoverRooms { room ->
            rooms = (rooms.filter { it.serviceName != room.serviceName } + room)
        }
        onDispose { nsd.stopDiscovery() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Salas en tu WiFi",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(16.dp))
        if (rooms.isEmpty()) {
            Text("Buscando salas… Asegúrate de que el anfitrión ya creó su sala.")
        } else {
            rooms.forEach { room ->
                Button(
                    onClick = { onRoomSelected(room) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Sala de ${room.hostName}")
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("Volver")
        }
    }
}

// Sala vista por un cliente: se conecta y muestra los jugadores.
@Composable
private fun ClientLobbyScreen(
    playerName: String,
    room: DiscoveredRoom?,
    connection: ClientConnection?,
    players: List<Player>,
    onPlayersChange: (List<Player>) -> Unit,
    onGameMessage: (Message) -> Unit,
    onExit: () -> Unit
) {
    var status by remember { mutableStateOf("Conectando…") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(room) {
        if (room != null && connection != null) {
            scope.launch {
                try {
                    connection.connect(
                        host = room.host,
                        port = room.port,
                        playerName = playerName,
                        onMessage = { message ->
                            when (message) {
                                is Message.RoomJoined -> {
                                    onPlayersChange(message.players)
                                    status = "Ya estás en la sala. " +
                                        "Espera a que el anfitrión empiece."
                                }
                                is Message.PlayersUpdate ->
                                    onPlayersChange(message.players)
                                is Message.ErrorMessage -> status = message.text
                                else -> {}
                            }
                            onGameMessage(message)
                            when (message) {
                                else -> {}
                            }
                        },
                        onDisconnected = {
                            status = "Se cortó la conexión con la sala."
                        }
                    )
                } catch (e: Exception) {
                    status = "No se pudo conectar a la sala."
                }
            }
        }
    }

    LobbyContent(
        title = "Sala de ${room?.hostName ?: ""}",
        status = status,
        players = players,
        onExit = onExit
    )
}

@Composable
private fun LobbyContent(
    title: String,
    status: String,
    players: List<Player>,
    onStart: (() -> Unit)? = null,
    onExit: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(status)
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Jugadores (${players.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(12.dp))
        players.forEach { player ->
            Text(
                text = if (player.isHost) "${player.name} (anfitrión)" else player.name,
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        Spacer(modifier = Modifier.weight(1f))
        if (onStart != null) {
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) {
                Text("Empezar partida")
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
        OutlinedButton(onClick = onExit, modifier = Modifier.fillMaxWidth()) {
            Text("Salir de la sala")
        }
    }
}

@Composable
private fun CategoryScreen(
    categories: List<Category>,
    onCategorySelected: (Category) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Elige una categoría",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(24.dp))
        categories.forEach { category ->
            Button(
                onClick = { onCategorySelected(category) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(category.name)
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("Volver")
        }
    }
}

@Composable
private fun PickerScreen(
    targetName: String,
    characters: List<Character>,
    message: String = "",
    onCharacterSelected: (Character) -> Unit
) {
    var selected by remember { mutableStateOf<Character?>(null) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Es tu turno: elige un personaje para $targetName",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            if (message.isNotEmpty()) message
            else "Toca un personaje y luego confirma tu elección."
        )
        Spacer(modifier = Modifier.height(16.dp))
        Box(modifier = Modifier.weight(1f)) {
            CharacterGrid(
                characters = characters,
                eliminatedIds = emptySet(),
                selectedId = selected?.id,
                onCharacterClick = { selected = it }
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = { selected?.let(onCharacterSelected) },
            enabled = selected != null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (selected == null) "Elige un personaje"
                else "Confirmar: ${selected?.name}"
            )
        }
    }
}

@Composable
private fun BoardScreen(
    categoryName: String,
    characters: List<Character>,
    engine: GameEngine,
    onWin: () -> Unit,
    onExit: () -> Unit
) {
    var eliminatedIds by remember { mutableStateOf(engine.eliminatedFor("tu")) }
    var guessMode by remember { mutableStateOf(false) }
    var message by remember {
        mutableStateOf("Toca un personaje para descartarlo de tu tablero.")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Tu tablero · $categoryName",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(message)
        Spacer(modifier = Modifier.height(16.dp))
        Box(modifier = Modifier.weight(1f)) {
            CharacterGrid(
                characters = characters,
                eliminatedIds = eliminatedIds,
                onCharacterClick = { character ->
                    if (guessMode) {
                        when (engine.guess("tu", character.id)) {
                            GuessResult.CORRECT -> onWin()
                            GuessResult.WRONG -> {
                                eliminatedIds = engine.eliminatedFor("tu")
                                guessMode = false
                                message = "No es ${character.name}. " +
                                    "No pasa nada, sigue intentando."
                            }
                            GuessResult.NOT_PLAYING -> {
                                message = "La partida no está en juego."
                            }
                        }
                    } else {
                        engine.toggleEliminated("tu", character.id)
                        eliminatedIds = engine.eliminatedFor("tu")
                    }
                }
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = {
                guessMode = !guessMode
                message = if (guessMode) {
                    "Toca el personaje que crees que eres tú."
                } else {
                    "Toca un personaje para descartarlo de tu tablero."
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (guessMode) "Cancelar adivinanza" else "¡Ya sé quién soy! Adivinar")
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(onClick = onExit, modifier = Modifier.fillMaxWidth()) {
            Text("Salir de la partida")
        }
    }
}

@Composable
private fun WinnerScreen(
    secretName: String,
    onPlayAgain: () -> Unit,
    onHome: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "¡Ganaste!",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Tu personaje secreto era $secretName.",
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(onClick = onPlayAgain, modifier = Modifier.fillMaxWidth()) {
            Text("Jugar otra vez")
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(onClick = onHome, modifier = Modifier.fillMaxWidth()) {
            Text("Volver al inicio")
        }
    }
}

// Cuadrícula de 4 x 5: imagen arriba y nombre abajo.
// Si la imagen todavía no existe en assets, se muestra
// la inicial del personaje en un círculo de color.
@Composable
private fun CharacterGrid(
    characters: List<Character>,
    eliminatedIds: Set<String>,
    selectedId: String? = null,
    onCharacterClick: (Character) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(characters) { character ->
            val eliminated = character.id in eliminatedIds
            Card(
                onClick = { onCharacterClick(character) },
                modifier = Modifier
                    .alpha(if (eliminated) 0.35f else 1f)
                    .then(
                        if (character.id == selectedId) {
                            Modifier.border(
                                3.dp,
                                MaterialTheme.colorScheme.primary,
                                CardDefaults.shape
                            )
                        } else {
                            Modifier
                        }
                    ),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CharacterImage(character)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = character.name,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                        minLines = 2,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

// Imagen del personaje desde assets. Sin bibliotecas extra:
// se lee el archivo directamente.
@Composable
private fun CharacterImage(character: Character) {
    val context = LocalContext.current
    val bitmap = remember(character.imagePath) {
        try {
            context.assets.open(character.imagePath).use { input ->
                BitmapFactory.decodeStream(input)
            }
        } catch (e: Exception) {
            null
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = character.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(colorFor(character.id), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = character.name.take(1),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineMedium
            )
        }
    }
}

// Un color fijo para cada personaje, según su identificador.
private fun colorFor(id: String): Color {
    val colors = listOf(
        Color(0xFFEF5350), Color(0xFFAB47BC), Color(0xFF5C6BC0),
        Color(0xFF29B6F6), Color(0xFF26A69A), Color(0xFF9CCC65),
        Color(0xFFFFCA28), Color(0xFFFF7043), Color(0xFF8D6E63),
        Color(0xFF78909C), Color(0xFFEC407A), Color(0xFF7E57C2)
    )
    return colors[kotlin.math.abs(id.hashCode()) % colors.size]
}
