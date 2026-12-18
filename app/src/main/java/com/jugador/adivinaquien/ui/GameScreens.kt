package com.jugador.adivinaquien.ui

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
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
import com.jugador.adivinaquien.ui.board.BoardScreen
import com.jugador.adivinaquien.ui.board.MpBoardScreen
import com.jugador.adivinaquien.ui.board.MpWinnerScreen
import com.jugador.adivinaquien.ui.board.WinnerScreen
import com.jugador.adivinaquien.ui.home.HomeScreen
import com.jugador.adivinaquien.ui.home.PlayerCountScreen
import com.jugador.adivinaquien.ui.lobby.HostLobbyScreen
import com.jugador.adivinaquien.ui.lobby.JoinScreen
import com.jugador.adivinaquien.ui.lobby.LobbyContent
import com.jugador.adivinaquien.ui.lobby.WaitingScreen
import com.jugador.adivinaquien.ui.picker.CategoryScreen
import com.jugador.adivinaquien.ui.picker.PickerScreen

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
            playerNames = lobbyPlayers.map { it.name },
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
