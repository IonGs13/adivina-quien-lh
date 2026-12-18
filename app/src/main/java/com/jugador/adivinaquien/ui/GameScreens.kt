package com.jugador.adivinaquien.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import android.util.Log
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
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
private enum class Screen { HOME, PLAYER_COUNT, CATEGORY, PICKER, BOARD, WINNER, LOBBY_HOST, JOIN, LOBBY_CLIENT, MP_CATEGORY, MP_PICKER, MP_WAITING, MP_BOARD, MP_WINNER }

// Jugadores de la partida de prueba en un solo teléfono.
// En la fase de red serán jugadores reales en otros teléfonos.
private val testPlayers = listOf(
    Player("tu", "Tú", isHost = true),
    Player("bot1", "Jugador 2", isHost = false),
    Player("bot2", "Jugador 3", isHost = false)
)


// Paleta del diseño: carbón azulado, dorado sutil, morado y esmeralda.
private val FondoA = Color(0xFF121622)
private val FondoB = Color(0xFF181E2E)
private val Tarjeta = Color(0xFF1E2638)
private val Dorado = Color(0xFFF5C451)
private val Morado = Color(0xFF8B5CF6)
private val Esmeralda = Color(0xFF10B981)
private val TextoSuave = Color(0xFFAEB8CC)

private data class RoundEntry(
    val round: Int,
    val question: String,
    val answer: String,
    val remainingCount: Int
)

@Composable
private fun FondoJuego(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(FondoA, FondoB)))
    ) { content() }
}

@Composable
private fun Insignia(texto: String, color: Color = Dorado) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(texto, color = color, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun BotonPrincipal(
    texto: String,
    enabled: Boolean = true,
    color: Color = Morado,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = Color.White,
            disabledContainerColor = Tarjeta,
            disabledContentColor = TextoSuave
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
    ) { Text(texto, fontWeight = FontWeight.Bold) }
}

@Composable
private fun BotonSecundario(
    texto: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
    ) { Text(texto) }
}

@Composable
fun AdivinaQuienApp() {
    val context = LocalContext.current
    val repository = remember { CategoryRepository(context) }
    val categories = remember { repository.loadCategories() }

    var screen by remember { mutableStateOf(Screen.HOME) }
    var category by remember { mutableStateOf<Category?>(null) }
    var characters by remember { mutableStateOf<List<Character>>(emptyList()) }
    var engine by remember { mutableStateOf<GameEngine?>(null) }
    val prefs = remember {
        context.getSharedPreferences("adivinaquien", android.content.Context.MODE_PRIVATE)
    }
    var playerName by remember {
        mutableStateOf(prefs.getString("nombre", "") ?: "")
    }
    var maxPlayers by remember { mutableStateOf(2) }
    var pendingLocalMode by remember { mutableStateOf(false) }
    var localPlayers by remember { mutableStateOf(testPlayers) }
    var lastGameOver by remember { mutableStateOf<Message.GameOver?>(null) }
    var returnToLobbyPending by remember { mutableStateOf(false) }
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
    var assignedCharacterName by remember { mutableStateOf("") }
    var revealLines by remember { mutableStateOf<List<String>>(emptyList()) }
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
        val over = Message.GameOver(
            winnerId = winnerId,
            winnerName = winner?.name ?: "",
            secrets = secrets
        )
        lastGameOver = over
        hostServer?.broadcast(over)
        // Reenviar el resultado por si a algún teléfono no le llegó.
        appScope.launch {
            repeat(15) {
                kotlinx.coroutines.delay(2000)
                if (screen != Screen.MP_WINNER) return@launch
                hostServer?.broadcast(over)
            }
        }
        winnerName = winner?.name ?: ""
        revealLines = players.map { player ->
            val secret = mpCharacters
                .firstOrNull { it.id == secrets[player.id] }?.name ?: "?"
            "${player.name}: $secret"
        }
        winnerSecretName = mpCharacters
            .firstOrNull { it.id == secrets[winnerId] }?.name ?: ""
        screen = Screen.MP_WINNER
    }

    when (screen) {
        Screen.HOME -> HomeScreen(
            playerName = playerName,
            onPlayerNameChange = {
                playerName = it
                prefs.edit().putString("nombre", it).apply()
            },
            onPlay = {
                pendingLocalMode = true
                screen = Screen.PLAYER_COUNT
            },
            onCreateRoom = {
                pendingLocalMode = false
                screen = Screen.PLAYER_COUNT
            },
            onJoinRoom = { screen = Screen.JOIN }
        )

        Screen.PLAYER_COUNT -> PlayerCountScreen(
            localMode = pendingLocalMode,
            maxPlayers = maxPlayers,
            onMaxPlayersChange = { maxPlayers = it },
            onContinue = {
                if (pendingLocalMode) {
                    localPlayers = listOf(
                        Player("tu", playerName.ifBlank { "Tú" }, isHost = true)
                    ) + (2..maxPlayers).map { number ->
                        Player("bot${number - 1}", "Jugador $number", isHost = false)
                    }
                    screen = Screen.CATEGORY
                } else {
                    val server = HostServer(maxPlayers = maxPlayers)
                    val hostName = playerName.ifBlank { "Anfitrión" }
                    val port = server.start(hostName)
                    nsdHelper.registerRoom(hostName, port)
                    hostServer = server
                    screen = Screen.LOBBY_HOST
                }
            },
            onBack = { screen = Screen.HOME }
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
                val newEngine = GameEngine(localPlayers, characters)
                // Los jugadores simulados eligen al azar.
                val options = characters.shuffled()
                localPlayers.filter { it.id != "tu" }
                    .forEachIndexed { index, bot ->
                        newEngine.chooseSecret(bot.id, options[index].id)
                    }
                engine = newEngine
                screen = Screen.PICKER
            },
            onBack = { screen = Screen.HOME }
        )

        Screen.PICKER -> {
            val currentEngine = engine
            val targetId = currentEngine?.targetFor("tu") ?: ""
            PickerScreen(
                targetName = localPlayers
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
                    localPlayers.filter { it.id != "tu" }
                        .forEachIndexed { index, bot ->
                            currentEngine.chooseSecret(bot.id, options[index].id)
                        }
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
                                        revealLines = lobbyPlayers.map { player ->
                                            val secret = mpCharacters
                                                .firstOrNull {
                                                    it.id == message.secrets[player.id]
                                                }?.name ?: "?"
                                            "${player.name}: $secret"
                                        }
                                        winnerSecretName = mpCharacters
                                            .firstOrNull {
                                                it.id == message.secrets[message.winnerId]
                                            }?.name ?: ""
                                        screen = Screen.MP_WINNER
                                    }
                                    is Message.ReturnToLobby -> {
                                        mpMessage = ""
                                        assignedCharacterName = ""
                                        lobbyStatus = "Ya estás en la sala. " +
                                            "Espera a que el anfitrión empiece."
                                        screen = Screen.LOBBY_CLIENT
                                    }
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
                    returnToLobbyPending = false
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
                        assignedCharacterName = character.name
                        if ("host" !in chosenIds) chosenIds.add("host")
                        broadcastStatuses()
                        screen = Screen.MP_WAITING
                        checkGameplayStarted()
                    }
                } else {
                    Log.d("AdivinaQuien-Assign",
                        "Enviando CharacterChosen para $mpTargetId")
                    mpMessage = ""
                    assignedCharacterName = character.name
                    clientConnection?.send(
                        Message.CharacterChosen(character.id, mpTargetId)
                    )
                    screen = Screen.MP_WAITING
                }
            }
        )

        Screen.MP_WAITING -> WaitingScreen(
            assignedSecret = assignedCharacterName,
            assignedFor = mpTargetName,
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
            revealLines = revealLines,
            categoryName = mpCategory?.name ?: "",
            isHost = isHostMp,
            onPlayAgain = {
                returnToLobbyPending = true
                hostServer?.broadcast(Message.ReturnToLobby)
                screen = Screen.LOBBY_HOST
                appScope.launch {
                    repeat(10) {
                        kotlinx.coroutines.delay(2000)
                        if (!returnToLobbyPending) return@launch
                        hostServer?.broadcast(Message.ReturnToLobby)
                    }
                }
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
private fun PlayerCountScreen(
    localMode: Boolean,
    maxPlayers: Int,
    onMaxPlayersChange: (Int) -> Unit,
    onContinue: () -> Unit,
    onBack: () -> Unit
) {
    FondoJuego {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Volver") }
                Spacer(modifier = Modifier.width(8.dp))
                Insignia(if (localMode) "En este teléfono" else "WiFi Local")
            }
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                "¿Cuántos van a jugar?",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                if (localMode) {
                    "Contándote a ti. Los demás jugadores serán " +
                        "simulados en este teléfono."
                } else {
                    "Contándote a ti como anfitrión. La sala se " +
                        "completa con esa cantidad de jugadores."
                },
                color = TextoSuave
            )
            Spacer(modifier = Modifier.height(28.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (2..6).forEach { count ->
                    val selected = maxPlayers == count
                    Button(
                        onClick = { onMaxPlayersChange(count) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected) Morado else Tarjeta,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                    ) {
                        Text(
                            "$count",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            BotonPrincipal(
                texto = if (localMode) {
                    "Jugar con $maxPlayers en este teléfono"
                } else {
                    "Crear sala para $maxPlayers"
                },
                color = Esmeralda
            ) { onContinue() }
            Spacer(modifier = Modifier.height(12.dp))
            BotonSecundario("Volver") { onBack() }
        }
    }
}

@Composable
private fun WaitingScreen(
    text: String,
    assignedSecret: String = "",
    assignedFor: String = "",
    onResend: (() -> Unit)? = null
) {
    LaunchedEffect(onResend) {
        val resend = onResend
        while (resend != null) {
            kotlinx.coroutines.delay(3000)
            resend()
        }
    }
    var peek by remember { mutableStateOf(false) }
    FondoJuego {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Insignia("Secreto enviado")
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = text,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium
            )
            if (assignedSecret.isNotEmpty()) {
                Spacer(modifier = Modifier.height(28.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Tarjeta)
                        .border(1.dp, Dorado.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    peek = true
                                    tryAwaitRelease()
                                    peek = false
                                }
                            )
                        }
                        .padding(18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (peek) {
                            "Asignaste a $assignedFor: $assignedSecret"
                        } else {
                            "Ver el secreto que asignaste (mantener pulsado)"
                        },
                        textAlign = TextAlign.Center,
                        color = if (peek) Dorado else TextoSuave
                    )
                }
            }
        }
    }
}

// Tablero de deducción: descartes privados, rondas con pistas
// e historial local. La adivinanza la valida el anfitrión.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MpBoardScreen(
    categoryName: String,
    characters: List<Character>,
    message: String,
    onMessageChange: (String) -> Unit,
    onGuess: (Character) -> Unit,
    onExit: (() -> Unit)? = null
) {
    var eliminatedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var suspectIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var guessCandidate by remember { mutableStateOf<Character?>(null) }
    var guessMode by remember { mutableStateOf(false) }
    var roundNumber by remember { mutableStateOf(1) }
    var history by remember { mutableStateOf<List<RoundEntry>>(emptyList()) }
    var showClue by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var clueText by remember { mutableStateOf("") }
    var clueAnswer by remember { mutableStateOf("Sí") }
    val remaining = characters.size - eliminatedIds.size
    val shownMessage = message.ifBlank {
        "Toca un personaje para descartarlo. Mantén pulsado para marcar sospechoso."
    }

    FondoJuego {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Adivina Quién",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "$categoryName · Ronda $roundNumber",
                        color = TextoSuave,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Insignia("WiFi Local")
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Insignia("Quedan: $remaining / ${characters.size}", Esmeralda)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Mi personaje: oculto",
                    color = TextoSuave,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                shownMessage,
                style = MaterialTheme.typography.bodySmall,
                color = TextoSuave,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                CharacterGrid(
                    characters = characters,
                    eliminatedIds = eliminatedIds,
                    suspectIds = suspectIds,
                    onCharacterClick = { character ->
                        if (guessMode) {
                            guessCandidate = character
                        } else {
                            eliminatedIds = if (character.id in eliminatedIds) {
                                eliminatedIds - character.id
                            } else {
                                eliminatedIds + character.id
                            }
                        }
                    },
                    onCharacterLongClick = { character ->
                        suspectIds = if (character.id in suspectIds) {
                            suspectIds - character.id
                        } else {
                            suspectIds + character.id
                        }
                    }
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            BotonPrincipal(
                texto = if (guessMode) {
                    "Cancelar adivinanza"
                } else {
                    "¡Ya sé quién soy! Adivinar"
                },
                color = if (guessMode) Tarjeta else Esmeralda
            ) {
                guessMode = !guessMode
                onMessageChange(
                    if (guessMode) {
                        "Toca el personaje que crees que eres tú."
                    } else {
                        ""
                    }
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { showClue = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("Registrar pista", maxLines = 1) }
                OutlinedButton(
                    onClick = {
                        if (eliminatedIds.isEmpty()) {
                            // Nada que reiniciar.
                        } else {
                            confirmReset = true
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("Reiniciar descartes", maxLines = 1) }
                OutlinedButton(
                    onClick = { showHistory = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("Historial", maxLines = 1) }
            }
            if (onExit != null) {
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(onClick = onExit, modifier = Modifier.fillMaxWidth()) {
                    Text("Salir de la partida", color = TextoSuave)
                }
            }
        }
    }

    if (showClue) {
        ModalBottomSheet(onDismissRequest = { showClue = false }) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    "Ronda $roundNumber · Registrar pista",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = clueText,
                    onValueChange = { clueText = it },
                    label = { Text("Pregunta en voz alta") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Sí", "No", "Duda").forEach { answer ->
                        val selected = clueAnswer == answer
                        Button(
                            onClick = { clueAnswer = answer },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selected) Morado else Tarjeta,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text(answer) }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                BotonPrincipal("Guardar pista y avanzar ronda", color = Esmeralda) {
                    history = history + RoundEntry(
                        round = roundNumber,
                        question = clueText.ifBlank { "Pregunta en voz alta" },
                        answer = clueAnswer,
                        remainingCount = remaining
                    )
                    roundNumber += 1
                    clueText = ""
                    showClue = false
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showHistory) {
        AlertDialog(
            onDismissRequest = { showHistory = false },
            title = { Text("Historial / Rondas") },
            text = {
                if (history.isEmpty()) {
                    Text("Todavía no registras pistas en esta partida.")
                } else {
                    Column {
                        history.reversed().forEach { entry ->
                            Text(
                                "Ronda ${entry.round}: ${entry.question}",
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Respuesta: ${entry.answer} · " +
                                    "Quedaban ${entry.remainingCount}",
                                color = TextoSuave
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistory = false }) { Text("Cerrar") }
            }
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("¿Reiniciar descartes?") },
            text = {
                Text(
                    "Se limpian solo los descartes de tu tablero. " +
                        "El historial de rondas se conserva."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    eliminatedIds = emptySet()
                    history = history + RoundEntry(
                        round = roundNumber,
                        question = "Tablero reiniciado",
                        answer = "—",
                        remainingCount = characters.size
                    )
                    confirmReset = false
                }) { Text("Reiniciar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Cancelar") }
            }
        )
    }

    guessCandidate?.let { candidate ->
        AlertDialog(
            onDismissRequest = { guessCandidate = null },
            title = { Text("¿Eres ${candidate.name}?") },
            text = {
                Text(
                    "Si aciertas, ganas la partida. Si fallas, no pasa " +
                        "nada: ese personaje queda descartado y puedes " +
                        "seguir intentando."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    guessMode = false
                    guessCandidate = null
                    eliminatedIds = eliminatedIds + candidate.id
                    onGuess(candidate)
                }) { Text("Confirmar adivinanza") }
            },
            dismissButton = {
                TextButton(onClick = { guessCandidate = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun MpWinnerScreen(
    winnerName: String,
    secretName: String,
    revealLines: List<String> = emptyList(),
    categoryName: String = "",
    isHost: Boolean,
    onPlayAgain: () -> Unit,
    onHome: () -> Unit
) {
    FondoJuego {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Insignia("Fin de la partida")
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "¡$winnerName ha ganado!",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Su personaje secreto era $secretName.",
                textAlign = TextAlign.Center,
                color = TextoSuave
            )
            if (categoryName.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Categoría: $categoryName",
                    color = TextoSuave,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (revealLines.isNotEmpty()) {
                Spacer(modifier = Modifier.height(20.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Tarjeta)
                        .border(1.dp, Dorado.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        "Personajes secretos",
                        fontWeight = FontWeight.Bold,
                        color = Dorado
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    revealLines.forEach { line ->
                        Text(line)
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
            Spacer(modifier = Modifier.height(28.dp))
            if (isHost) {
                BotonPrincipal("Revancha rápida", color = Esmeralda) { onPlayAgain() }
                Spacer(modifier = Modifier.height(12.dp))
            } else {
                Text(
                    text = "Espera a que el anfitrión decida si juegan otra vez.",
                    textAlign = TextAlign.Center,
                    color = TextoSuave
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
            BotonSecundario("Salir a la sala") { onHome() }
        }
    }
}

@Composable
private fun HomeScreen(
    playerName: String,
    onPlayerNameChange: (String) -> Unit,
    maxPlayers: Int = 2,
    onMaxPlayersChange: (Int) -> Unit = {},
    onPlay: () -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit
) {
    val nameOk = playerName.isNotBlank()
    FondoJuego {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(28.dp))
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(Morado.copy(alpha = 0.2f))
                    .border(2.dp, Dorado, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("?", style = MaterialTheme.typography.headlineLarge, color = Dorado, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                "Adivina Quién",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Deducción social en tu teléfono",
                color = TextoSuave,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Tarjeta)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Morado)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) { Text("WiFi Local", fontWeight = FontWeight.Bold, color = Color.White) }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) { Text("Online · Próximamente", color = TextoSuave, maxLines = 1) }
            }
            Spacer(modifier = Modifier.height(20.dp))
            OutlinedTextField(
                value = playerName,
                onValueChange = onPlayerNameChange,
                label = { Text("Tu nombre") },
                singleLine = true,
                isError = !nameOk,
                supportingText = {
                    if (!nameOk) Text("Escribe tu nombre para jugar en sala")
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Dorado,
                    unfocusedBorderColor = Color(0xFF3A4560)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.weight(1f))
            BotonPrincipal("Crear sala", enabled = nameOk) {
                onCreateRoom()
            }
            Spacer(modifier = Modifier.height(12.dp))
            BotonSecundario("Unirse a una sala", enabled = nameOk) { onJoinRoom() }
            Spacer(modifier = Modifier.height(12.dp))
            BotonSecundario("Jugar en este teléfono") { onPlay() }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "Para jugar con otros teléfonos, todos deben estar " +
                    "conectados a la misma red WiFi.",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall,
                color = TextoSuave
            )
        }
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

    val cupo = server?.maxPlayers ?: 2
    LobbyContent(
        title = "Sala de $hostName",
        status = if (players.size < cupo) {
            "Esperando jugadores: ${players.size} de $cupo en la sala…"
        } else {
            "Sala completa: $cupo de $cupo. Ya pueden empezar."
        },
        players = players,
        onStart = if (players.size >= cupo) onStart else null,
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

    FondoJuego {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Volver") }
                Spacer(modifier = Modifier.width(8.dp))
                Insignia("WiFi Local")
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "Salas en tu WiFi",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Descubrimiento automático, sin escribir direcciones.",
                color = TextoSuave
            )
            Spacer(modifier = Modifier.height(20.dp))
            if (rooms.isEmpty()) {
                Text(
                    "Buscando salas… Asegúrate de que el anfitrión " +
                        "ya creó su sala.",
                    color = TextoSuave
                )
            } else {
                rooms.forEach { room ->
                    Card(
                        onClick = { onRoomSelected(room) },
                        colors = CardDefaults.cardColors(containerColor = Tarjeta),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Dorado.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Avatar(room.hostName)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Sala de ${room.hostName}",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text("Toca para unirte", color = TextoSuave)
                            }
                            Text("›", color = Dorado, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            BotonSecundario("Volver") { onBack() }
        }
    }
}

@Composable
private fun Avatar(name: String) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Morado.copy(alpha = 0.25f))
            .border(1.dp, Dorado.copy(alpha = 0.6f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.take(1).uppercase().ifBlank { "?" },
            color = Dorado,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun LobbyContent(
    title: String,
    status: String,
    players: List<Player>,
    onStart: (() -> Unit)? = null,
    onExit: () -> Unit
) {
    FondoJuego {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Insignia("WiFi Local")
            }
            Spacer(modifier = Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Tarjeta)
                    .border(1.dp, Esmeralda.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                    .padding(16.dp)
            ) {
                Text("Red local compartida", fontWeight = FontWeight.Bold, color = Esmeralda)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "La sala se descubre sola en la WiFi, sin IP manual. " +
                        "Comparte el nombre de la sala con tus amigos.",
                    color = TextoSuave,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(status, color = TextoSuave)
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                "Jugadores (${players.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))
            players.forEach { player ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Tarjeta)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Avatar(player.name)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            player.name,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (player.isHost) "Anfitrión" else "Jugador",
                            color = TextoSuave,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Insignia("Listo", Esmeralda)
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
            Spacer(modifier = Modifier.weight(1f))
            if (onStart != null) {
                BotonPrincipal("Iniciar asignación", color = Esmeralda) { onStart() }
                Spacer(modifier = Modifier.height(12.dp))
            }
            BotonSecundario("Cerrar sala") { onExit() }
        }
    }
}

@Composable
private fun CategoryScreen(
    categories: List<Category>,
    onCategorySelected: (Category) -> Unit,
    onBack: () -> Unit
) {
    var selected by remember { mutableStateOf<Category?>(null) }
    val icons = mapOf(
        "celebrities" to "★",
        "heroes" to "◆",
        "anime" to "✿",
        "movies_series" to "▶",
        "food" to "●",
        "animated" to "☺"
    )
    FondoJuego {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Volver") }
                Spacer(modifier = Modifier.width(8.dp))
                Insignia("Todos verán la misma categoría", Esmeralda)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                "Elige una categoría",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(16.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(categories) { category ->
                    val isSelected = selected?.id == category.id
                    Card(
                        onClick = { selected = category },
                        colors = CardDefaults.cardColors(containerColor = Tarjeta),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.border(
                            if (isSelected) 3.dp else 1.dp,
                            if (isSelected) Dorado else Color(0xFF3A4560),
                            RoundedCornerShape(20.dp)
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                icons[category.id] ?: "◆",
                                color = Dorado,
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                category.name,
                                fontWeight = FontWeight.Bold,
                                minLines = 2,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text("20 personajes", color = TextoSuave)
                        }
                    }
                }
                items(listOf("Videojuegos", "Historia")) { name ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = Tarjeta.copy(alpha = 0.55f)
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.border(
                            1.dp, Color(0xFF3A4560), RoundedCornerShape(20.dp)
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Insignia("Próximo")
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(name, fontWeight = FontWeight.Bold, color = TextoSuave)
                            Text("En preparación", color = TextoSuave)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            BotonPrincipal(
                texto = selected?.let { "Confirmar categoría: ${it.name}" }
                    ?: "Elige una categoría",
                enabled = selected != null,
                color = Esmeralda
            ) { selected?.let(onCategorySelected) }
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
    FondoJuego {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Morado.copy(alpha = 0.18f))
                    .border(1.dp, Dorado.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                    .padding(14.dp)
            ) {
                Text(
                    "Eliges para: $targetName",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Toca un personaje y confirma; nadie sabrá qué elegiste.",
                    color = TextoSuave,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (message.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextoSuave
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Box(modifier = Modifier.weight(1f)) {
                CharacterGrid(
                    characters = characters,
                    eliminatedIds = emptySet(),
                    selectedId = selected?.id,
                    onCharacterClick = { selected = it }
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            BotonPrincipal(
                texto = if (selected == null) {
                    "Elige un personaje"
                } else {
                    "Confirmar: ${selected?.name}"
                },
                enabled = selected != null,
                color = Esmeralda
            ) { selected?.let(onCharacterSelected) }
        }
    }
}

// Tablero de un solo teléfono: reutiliza el tablero de deducción.
@Composable
private fun BoardScreen(
    categoryName: String,
    characters: List<Character>,
    engine: GameEngine,
    onWin: () -> Unit,
    onExit: () -> Unit
) {
    var message by remember { mutableStateOf("") }
    MpBoardScreen(
        categoryName = categoryName,
        characters = characters,
        message = message,
        onMessageChange = { message = it },
        onGuess = { character ->
            when (engine.guess("tu", character.id)) {
                GuessResult.CORRECT -> onWin()
                GuessResult.WRONG -> {
                    message = "No es ${character.name}. " +
                        "No pasa nada, sigue intentando."
                }
                GuessResult.NOT_PLAYING -> {
                    message = "La partida no está en juego."
                }
            }
        },
        onExit = onExit
    )
}

@Composable
private fun WinnerScreen(
    secretName: String,
    onPlayAgain: () -> Unit,
    onHome: () -> Unit
) {
    FondoJuego {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Insignia("Fin de la partida")
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                "¡Ganaste!",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                "Tu personaje secreto era $secretName.",
                textAlign = TextAlign.Center,
                color = TextoSuave
            )
            Spacer(modifier = Modifier.height(32.dp))
            BotonPrincipal("Revancha rápida", color = Esmeralda) { onPlayAgain() }
            Spacer(modifier = Modifier.height(12.dp))
            BotonSecundario("Volver al inicio") { onHome() }
        }
    }
}

// Cuadrícula 4 x 5: imagen arriba y nombre abajo, con respaldo
// si falta la imagen, aspa al descartar y borde al sospechar.
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CharacterGrid(
    characters: List<Character>,
    eliminatedIds: Set<String>,
    selectedId: String? = null,
    suspectIds: Set<String> = emptySet(),
    onCharacterClick: (Character) -> Unit,
    onCharacterLongClick: (Character) -> Unit = {}
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(characters) { character ->
            val eliminated = character.id in eliminatedIds
            val suspect = character.id in suspectIds
            Card(
                colors = CardDefaults.cardColors(containerColor = Tarjeta),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .combinedClickable(
                        onClick = { onCharacterClick(character) },
                        onLongClick = { onCharacterLongClick(character) }
                    )
                    .then(
                        when {
                            character.id == selectedId -> Modifier.border(
                                3.dp, Dorado, RoundedCornerShape(16.dp)
                            )
                            suspect -> Modifier.border(
                                2.dp, Esmeralda, RoundedCornerShape(16.dp)
                            )
                            else -> Modifier.border(
                                1.dp,
                                Color(0xFF3A4560),
                                RoundedCornerShape(16.dp)
                            )
                        }
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box {
                        Box(modifier = Modifier.alpha(if (eliminated) 0.35f else 1f)) {
                            CharacterImage(character)
                        }
                        if (eliminated) {
                            Text(
                                "✕",
                                color = Color(0xFFFF6B6B),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.headlineMedium,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = character.name,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = if (eliminated) TextoSuave else Color.White
                    )
                }
            }
        }
    }
}

// Imagen del personaje desde assets. Si falta, tarjeta de
// respaldo con la inicial y el nombre centrado.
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
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.85f)
                .background(Color(0xFF121622), RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(colorFor(character.id).copy(alpha = 0.35f))
                .border(1.dp, Dorado.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = character.name.take(1),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    "Sin imagen",
                    color = TextoSuave,
                    style = MaterialTheme.typography.labelSmall
                )
            }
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
