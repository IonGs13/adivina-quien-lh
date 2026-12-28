package com.jugador.adivinaquien.ui

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jugador.adivinaquien.data.models.Category
import com.jugador.adivinaquien.data.models.GamePhase
import com.jugador.adivinaquien.data.models.Player
import com.jugador.adivinaquien.game.GameEngine
import com.jugador.adivinaquien.game.GuessResult
import com.jugador.adivinaquien.game.PlayerLeftResult
import com.jugador.adivinaquien.network.ClientConnection
import com.jugador.adivinaquien.network.HostServer
import com.jugador.adivinaquien.network.protocol.Message
import com.jugador.adivinaquien.network.protocol.TurnSeqTracker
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
import com.jugador.adivinaquien.ui.menu.MenuFlotante
import com.jugador.adivinaquien.ui.menu.OpcionPartida
import com.jugador.adivinaquien.ui.picker.CategoryScreen
import com.jugador.adivinaquien.ui.picker.PickerScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Vibración suave cuando te toca el turno.
private fun vibrateTurn(context: Context) {
    try {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(
                Context.VIBRATOR_MANAGER_SERVICE
            ) as VibratorManager
            manager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(
                VibrationEffect.createOneShot(
                    120, VibrationEffect.DEFAULT_AMPLITUDE
                )
            )
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(120)
        }
    } catch (e: Exception) {
        // Sin vibración no pasa nada.
    }
}

@Composable
fun AdivinaQuienApp(vm: AppViewModel = viewModel()) {
    val context = LocalContext.current
    val repository = vm.repository
    val categories = vm.categories
    val nsdHelper = vm.nsdHelper
    val prefs = vm.prefs

    var screen by vm.screen
    var category by vm.category
    var characters by vm.characters
    var engine by vm.engine
    var playerName by vm.playerName
    var maxPlayers by vm.maxPlayers
    var roomPassword by vm.roomPassword
    var hostPort by vm.hostPort
    var pendingLocalMode by vm.pendingLocalMode
    var onlineMode by vm.onlineMode
    var localPlayers by vm.localPlayers
    var lobbyPlayers by vm.lobbyPlayers
    var clientConnection by vm.clientConnection
    var pendingRoom by vm.pendingRoom
    var hostServer by vm.hostServer
    var mpEngine by vm.mpEngine
    var mpCategory by vm.mpCategory
    var mpCharacters by vm.mpCharacters
    var mpTargetName by vm.mpTargetName
    var mpTargetId by vm.mpTargetId
    var myPlayerId by vm.myPlayerId
    var isHostMp by vm.isHostMp
    var winnerName by vm.winnerName
    var winnerSecretName by vm.winnerSecretName
    var mpMessage by vm.mpMessage
    var lobbyStatus by vm.lobbyStatus
    var assignedCharacterName by vm.assignedCharacterName
    var revealLines by vm.revealLines
    var playerStatuses by vm.playerStatuses
    var currentTurnPlayerId by vm.currentTurnPlayerId
    var turnOrder by vm.turnOrder
    var endedMessage by vm.endedMessage
    val assignAcked = vm.assignAcked
    // Acciones de la partida que el tablero registra para
    // el menú de las rayitas; vacío fuera de partida.
    var opcionesPartida by remember {
        mutableStateOf<List<OpcionPartida>>(emptyList())
    }
    val chosenIds = vm.chosenIds
    val appScope = rememberCoroutineScope()

    var confirmExit by remember { mutableStateOf(false) }

    // Cuenta de los avisos de turno: el anfitrión numera cada
    // aviso y el cliente ignora los que lleguen viejos.
    val turnSeq = remember { TurnSeqTracker() }

    fun currentPlayers(): List<Player> =
        if (isHostMp) hostServer?.players?.value ?: emptyList()
        else lobbyPlayers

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
        val players = currentPlayers()
        if (players.isEmpty()) return ""
        return players.joinToString("\n") { player ->
            val state = playerStatuses[player.id] ?: "en la sala"
            "• ${player.name}: $state"
        }
    }

    fun broadcastTurn(vibrate: Boolean = true) {
        val engineNow = mpEngine ?: return
        currentTurnPlayerId = engineNow.currentTurnPlayerId ?: ""
        turnOrder = engineNow.turnOrder
        hostServer?.broadcast(
            Message.TurnUpdate(
                currentTurnPlayerId = currentTurnPlayerId,
                turnOrder = turnOrder,
                players = hostServer?.players?.value ?: emptyList(),
                turnSeq = turnSeq.next()
            )
        )
        if (vibrate && currentTurnPlayerId == myPlayerId) {
            vibrateTurn(context)
        }
    }

    fun checkGameplayStarted() {
        val engineNow = mpEngine ?: return
        if (engineNow.phase == GamePhase.GAMEPLAY) {
            val players = hostServer?.players?.value ?: emptyList()
            playerStatuses = players.associate { it.id to "adivinando" }
            hostServer?.broadcast(Message.StatusUpdate(playerStatuses))
            currentTurnPlayerId = engineNow.currentTurnPlayerId ?: ""
            turnOrder = engineNow.turnOrder
            hostServer?.broadcast(
                Message.GameplayStarted(
                    currentTurnPlayerId = currentTurnPlayerId,
                    turnOrder = turnOrder,
                    turnSeq = turnSeq.next()
                )
            )
            if (currentTurnPlayerId == myPlayerId) vibrateTurn(context)
            screen = Screen.MP_BOARD
        }
    }

    fun announceWinner(winnerId: String) {
        val engineNow = mpEngine ?: return
        val players = hostServer?.players?.value ?: emptyList()
        val winner = players.firstOrNull { it.id == winnerId }
        val secrets = players.associate {
            it.id to (engineNow.secretFor(it.id) ?: "")
        }
        val over = Message.GameOver(
            winnerId = winnerId,
            winnerName = winner?.name ?: "",
            secrets = secrets
        )
        hostServer?.updateRoomOpen(true)
        hostServer?.broadcast(over)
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

    // Manda a todos la asignación de elección (inicio o reinicio).
    fun sendAssignments(selected: Category) {
        val server = hostServer ?: return
        val engineNow = mpEngine ?: return
        val players = server.players.value
        val assignments = players.associate {
            it.id to (engineNow.targetFor(it.id) ?: "")
        }
        val targetNames = players.associate { player ->
            val targetId = assignments[player.id] ?: ""
            player.id to (players
                .firstOrNull { it.id == targetId }?.name ?: "")
        }
        assignAcked.clear()
        chosenIds.clear()
        assignedCharacterName = ""
        players.filter { !it.isHost }.forEach { player ->
            server.sendTo(
                player.id,
                Message.AssignTarget(
                    categoryId = selected.id,
                    targetId = assignments[player.id] ?: "",
                    targetName = targetNames[player.id] ?: ""
                )
            )
        }
        server.broadcast(
            Message.GameStarted(selected.id, assignments, targetNames)
        )
        broadcastStatuses()
        val hostTargetId = engineNow.targetFor("host") ?: ""
        mpTargetId = hostTargetId
        mpTargetName = players
            .firstOrNull { it.id == hostTargetId }?.name ?: ""
        screen = Screen.MP_PICKER
    }

    fun endGameWithMessage(text: String, notifyClients: Boolean) {
        if (notifyClients) {
            hostServer?.broadcast(Message.GameEnded(text))
        }
        hostServer?.updateRoomOpen(true)
        endedMessage = text
        screen = Screen.MP_MESSAGE
    }

    // Un cliente se desconectó o salió: la partida sigue con
    // los que quedan, según la fase en la que iba.
    fun handlePlayerLeft(playerId: String, playerNameLeft: String) {
        val players = hostServer?.players?.value ?: emptyList()
        lobbyPlayers = players
        val inGame = screen == Screen.MP_PICKER ||
            screen == Screen.MP_WAITING || screen == Screen.MP_BOARD
        if (!inGame || mpEngine == null) {
            hostServer?.broadcast(Message.PlayersUpdate(players))
            return
        }
        val result = mpEngine?.removePlayer(playerId)
            ?: PlayerLeftResult.NOT_IN_GAME
        when (result) {
            PlayerLeftResult.GAME_ENDED -> endGameWithMessage(
                "$playerNameLeft salió y ya no queda nadie " +
                    "con quien jugar. La partida terminó.",
                notifyClients = true
            )
            PlayerLeftResult.ASSIGNMENT_RESTARTED -> {
                hostServer?.broadcast(
                    Message.PlayerLeft(
                        playerId, playerNameLeft, players,
                        "$playerNameLeft salió. La elección " +
                            "empieza otra vez para todos."
                    )
                )
                mpMessage = "$playerNameLeft salió. " +
                    "La elección empieza otra vez."
                mpCategory?.let { sendAssignments(it) }
            }
            PlayerLeftResult.CONTINUES -> {
                hostServer?.broadcast(
                    Message.PlayerLeft(
                        playerId, playerNameLeft, players,
                        "$playerNameLeft salió de la partida."
                    )
                )
                mpMessage = "$playerNameLeft salió de la partida."
                broadcastTurn()
            }
            PlayerLeftResult.NOT_IN_GAME ->
                hostServer?.broadcast(Message.PlayersUpdate(players))
        }
    }

    fun exitToHome() {
        if (isHostMp) {
            hostServer?.broadcast(
                Message.GameEnded("El anfitrión cerró la sala.")
            )
            nsdHelper.unregisterRoom()
            hostServer?.stop()
            hostServer = null
        } else {
            clientConnection?.send(Message.LeaveRoom)
            clientConnection?.close()
            clientConnection = null
        }
        isHostMp = false
        mpEngine = null
        lobbyPlayers = emptyList()
        mpMessage = ""
        screen = Screen.HOME
    }

    // "Atrás" en sala o partida pide confirmación.
    val inRoomOrGame = screen in listOf(
        Screen.LOBBY_HOST, Screen.LOBBY_CLIENT, Screen.MP_CATEGORY,
        Screen.MP_PICKER, Screen.MP_WAITING, Screen.MP_BOARD,
        Screen.BOARD, Screen.PICKER
    )
    BackHandler(enabled = inRoomOrGame) { confirmExit = true }
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("¿Salir?") },
            text = {
                Text(
                    "Si sales, dejas la sala o la partida. " +
                        "Los demás seguirán sin ti."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmExit = false
                    exitToHome()
                }) { Text("Salir") }
            },
            dismissButton = {
                TextButton(onClick = { confirmExit = false }) {
                    Text("Quedarme")
                }
            }
        )
    }

    // Mientras el anfitrión está en el tablero, repite el
    // aviso de turno cada pocos segundos: si a un teléfono se
    // le cruzó un aviso, se corrige solo sin esperar al
    // siguiente cambio de turno.
    LaunchedEffect(isHostMp, screen) {
        if (isHostMp && screen == Screen.MP_BOARD) {
            while (true) {
                delay(3000)
                if (mpEngine?.phase == GamePhase.GAMEPLAY) {
                    broadcastTurn(vibrate = false)
                }
            }
        }
    }

    // Pantalla encendida durante la partida.
    val keepScreenOn = screen == Screen.MP_BOARD ||
        screen == Screen.BOARD || screen == Screen.MP_PICKER ||
        screen == Screen.MP_WAITING
    DisposableEffect(keepScreenOn) {
        val window = (context as? Activity)?.window
        if (keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    when (screen) {
        Screen.HOME -> HomeScreen(
            playerName = playerName,
            onPlayerNameChange = {
                playerName = it
                prefs.edit().putString("nombre", it).apply()
            },
            onlineMode = onlineMode,
            onOnlineModeChange = { onlineMode = it },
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
            onlineMode = onlineMode,
            maxPlayers = maxPlayers,
            onMaxPlayersChange = { maxPlayers = it },
            roomPassword = roomPassword,
            onRoomPasswordChange = { roomPassword = it },
            onContinue = {
                if (pendingLocalMode) {
                    localPlayers = listOf(
                        Player("tu", playerName.ifBlank { "Tú" }, isHost = true)
                    ) + (2..maxPlayers).map { number ->
                        Player("bot${number - 1}", "Jugador $number", isHost = false)
                    }
                    screen = Screen.CATEGORY
                } else {
                    val server = HostServer(
                        maxPlayers = maxPlayers,
                        roomPassword = roomPassword.trim(),
                        brokerMode = onlineMode
                    )
                    val hostName = playerName.ifBlank { "Anfitrión" }
                    val port = server.start(hostName)
                    hostPort = port
                    if (!onlineMode) {
                        nsdHelper.registerRoom(hostName, port) { error ->
                            lobbyStatus = error
                        }
                    }
                    hostServer = server
                    isHostMp = true
                    myPlayerId = "host"
                    lobbyPlayers = server.players.value
                    server.onPlayerDisconnected = { id, name ->
                        handlePlayerLeft(id, name)
                    }
                    server.onClientMessage = { senderId, message ->
                        when (message) {
                            is Message.AssignAck -> {
                                if (senderId !in assignAcked) {
                                    assignAcked.add(senderId)
                                }
                                broadcastStatuses()
                            }
                            is Message.CharacterChosen -> {
                                val engineNow = mpEngine
                                val expected = engineNow?.targetFor(senderId)
                                if (engineNow != null && expected != null &&
                                    (message.forPlayerId.isEmpty() ||
                                        message.forPlayerId == expected)
                                ) {
                                    val accepted = engineNow.chooseSecret(
                                        senderId, message.characterId
                                    )
                                    if (accepted) {
                                        if (senderId !in chosenIds) {
                                            chosenIds.add(senderId)
                                        }
                                        broadcastStatuses()
                                        checkGameplayStarted()
                                    } else {
                                        server.sendTo(
                                            senderId,
                                            Message.CharacterRejected
                                        )
                                    }
                                }
                            }
                            is Message.GuessCharacter -> {
                                val result = mpEngine?.guess(
                                    senderId, message.characterId
                                )
                                when (result) {
                                    GuessResult.CORRECT ->
                                        announceWinner(senderId)
                                    GuessResult.WRONG -> {
                                        server.sendTo(
                                            senderId,
                                            Message.GuessWrong(
                                                message.characterId,
                                                mpEngine?.currentTurnPlayerId
                                                    ?: "",
                                                turnSeq.next()
                                            )
                                        )
                                        broadcastTurn()
                                    }
                                    else -> {}
                                }
                            }
                            is Message.PassTurn -> {
                                if (mpEngine?.passTurn(senderId) == true) {
                                    broadcastTurn()
                                }
                            }
                            is Message.LeaveRoom ->
                                server.disconnectClient(senderId)
                            else -> {}
                        }
                    }
                    screen = Screen.LOBBY_HOST
                }
            },
            onBack = { screen = Screen.HOME }
        )

        Screen.LOBBY_HOST -> HostLobbyScreen(
            onlineMode = onlineMode,
            hostName = playerName.ifBlank { "Anfitrión" },
            server = hostServer,
            port = hostPort,
            passwordSet = roomPassword.isNotBlank(),
            onServerReady = { },
            onStart = { screen = Screen.MP_CATEGORY },
            onExit = { exitToHome() }
        )

        Screen.CATEGORY -> CategoryScreen(
            categories = categories,
            onCategorySelected = { selected ->
                category = selected
                characters = repository.loadCharacters(selected)
                val newEngine = GameEngine(
                    localPlayers, characters, enforceTurns = false
                )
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
                    onExit = { screen = Screen.HOME },
                    onRegistrarAcciones = { opcionesPartida = it }
                )
            }
        }

        Screen.WINNER -> WinnerScreen(
            secretName = winnerSecretName,
            onPlayAgain = {
                val currentEngine = engine
                if (currentEngine != null) {
                    currentEngine.reset(localPlayers)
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
            onlineMode = onlineMode,
            onRoomSelected = { room, password ->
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
                            password = password,
                            brokerCode = if (onlineMode) room.host else "",
                            onMessage = { message ->
                                when (message) {
                                    is Message.RoomJoined -> {
                                        turnSeq.reset()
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
                                        val cat = categories
                                            .firstOrNull {
                                                it.id == message.categoryId
                                            }
                                        if (cat != null) {
                                            mpCategory = cat
                                            mpCharacters =
                                                repository.loadCharacters(cat)
                                            mpTargetId =
                                                message.assignments[myPlayerId]
                                                    ?: ""
                                            mpTargetName =
                                                message.targetNames[myPlayerId]
                                                    ?: ""
                                            isHostMp = false
                                            mpMessage = ""
                                            screen = Screen.MP_PICKER
                                            connection.send(Message.AssignAck)
                                        }
                                    }
                                    is Message.AssignTarget -> {
                                        val cat = categories
                                            .firstOrNull {
                                                it.id == message.categoryId
                                            }
                                        if (cat != null) {
                                            mpCategory = cat
                                            mpCharacters =
                                                repository.loadCharacters(cat)
                                            mpTargetId = message.targetId
                                            mpTargetName = message.targetName
                                            isHostMp = false
                                            screen = Screen.MP_PICKER
                                            connection.send(Message.AssignAck)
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
                                    is Message.GameplayStarted -> {
                                        if (turnSeq.shouldApply(
                                                message.turnSeq
                                            )
                                        ) {
                                            currentTurnPlayerId =
                                                message.currentTurnPlayerId
                                            turnOrder = message.turnOrder
                                            if (currentTurnPlayerId ==
                                                myPlayerId
                                            ) {
                                                vibrateTurn(context)
                                            }
                                            screen = Screen.MP_BOARD
                                        }
                                    }
                                    is Message.TurnUpdate -> {
                                        // Aviso viejo (llegó fuera de
                                        // orden): se ignora para no
                                        // quedarse con el turno
                                        // anterior.
                                        if (turnSeq.shouldApply(
                                                message.turnSeq
                                            )
                                        ) {
                                            val wasMine =
                                                currentTurnPlayerId ==
                                                    myPlayerId
                                            currentTurnPlayerId =
                                                message.currentTurnPlayerId
                                            turnOrder = message.turnOrder
                                            if (message.players
                                                    .isNotEmpty()
                                            ) {
                                                lobbyPlayers =
                                                    message.players
                                            }
                                            if (!wasMine &&
                                                currentTurnPlayerId ==
                                                myPlayerId
                                            ) {
                                                vibrateTurn(context)
                                            }
                                        }
                                    }
                                    is Message.PlayerLeft -> {
                                        lobbyPlayers = message.players
                                        mpMessage = message.text
                                    }
                                    is Message.GuessWrong -> {
                                        val name = mpCharacters
                                            .firstOrNull {
                                                it.id == message.characterId
                                            }?.name ?: ""
                                        if (message.currentTurnPlayerId
                                                .isNotEmpty() &&
                                            turnSeq.shouldApply(
                                                message.turnSeq
                                            )
                                        ) {
                                            currentTurnPlayerId =
                                                message.currentTurnPlayerId
                                        }
                                        mpMessage = "No es $name. " +
                                            "El turno pasa al siguiente."
                                    }
                                    is Message.GameOver -> {
                                        winnerName = message.winnerName
                                        revealLines = lobbyPlayers.map { player ->
                                            val secret = mpCharacters
                                                .firstOrNull {
                                                    it.id ==
                                                        message.secrets[player.id]
                                                }?.name ?: "?"
                                            "${player.name}: $secret"
                                        }
                                        winnerSecretName = mpCharacters
                                            .firstOrNull {
                                                it.id ==
                                                    message.secrets[message.winnerId]
                                            }?.name ?: ""
                                        screen = Screen.MP_WINNER
                                    }
                                    is Message.GameEnded -> {
                                        endedMessage = message.text
                                        screen = Screen.MP_MESSAGE
                                    }
                                    is Message.ReturnToLobby -> {
                                        turnSeq.reset()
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
                                if (screen == Screen.MP_PICKER ||
                                    screen == Screen.MP_WAITING ||
                                    screen == Screen.MP_BOARD
                                ) {
                                    endedMessage = "El anfitrión salió y " +
                                        "la partida terminó."
                                    screen = Screen.MP_MESSAGE
                                } else if (screen == Screen.LOBBY_CLIENT) {
                                    lobbyStatus = "Se cortó la conexión " +
                                        "con la sala."
                                }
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
            status = lobbyStatus,
            players = lobbyPlayers,
            badgeLabel = if (onlineMode) "Online" else "WiFi Local",
            onExit = { exitToHome() }
        )

        Screen.MP_CATEGORY -> CategoryScreen(
            categories = categories,
            onCategorySelected = { selected ->
                val server = hostServer
                val players = server?.players?.value ?: emptyList()
                if (server != null && players.size >= 2) {
                    mpCategory = selected
                    mpCharacters = repository.loadCharacters(selected)
                    mpEngine = GameEngine(players, mpCharacters)
                    server.updateRoomOpen(false)
                    mpMessage = ""
                    sendAssignments(selected)
                }
            },
            onBack = { screen = Screen.LOBBY_HOST }
        )

        Screen.MP_PICKER -> if (mpTargetName.isEmpty() ||
            mpCharacters.isEmpty()
        ) {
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
                statusLines()
        )

        Screen.MP_BOARD -> {
            val players = currentPlayers()
            val turnName = players
                .firstOrNull { it.id == currentTurnPlayerId }?.name ?: ""
            MpBoardScreen(
                categoryName = mpCategory?.name ?: "",
                characters = mpCharacters,
                playerNames = players.map { it.name },
                message = mpMessage,
                onMessageChange = { mpMessage = it },
                onlineMode = onlineMode,
                turnPlayerName = turnName,
                isMyTurn = currentTurnPlayerId == myPlayerId,
                onPassTurn = {
                    if (isHostMp) {
                        if (mpEngine?.passTurn("host") == true) {
                            broadcastTurn()
                        }
                    } else {
                        clientConnection?.send(Message.PassTurn)
                    }
                },
                onGuess = { character ->
                    if (isHostMp) {
                        val result = mpEngine?.guess("host", character.id)
                        when (result) {
                            GuessResult.CORRECT -> announceWinner("host")
                            GuessResult.WRONG -> {
                                mpMessage = "No es ${character.name}. " +
                                    "El turno pasa al siguiente."
                                broadcastTurn()
                            }
                            GuessResult.NOT_YOUR_TURN ->
                                mpMessage = "Espera tu turno para adivinar."
                            else -> {}
                        }
                    } else {
                        clientConnection?.send(
                            Message.GuessCharacter(character.id)
                        )
                    }
                },
                onExit = { exitToHome() },
                onRegistrarAcciones = { opcionesPartida = it }
            )
        }

        Screen.MP_WINNER -> MpWinnerScreen(
            winnerName = winnerName,
            secretName = winnerSecretName,
            revealLines = revealLines,
            categoryName = mpCategory?.name ?: "",
            isHost = isHostMp,
            onPlayAgain = {
                // Revancha con los que sigan en la sala.
                mpEngine = null
                mpMessage = ""
                hostServer?.updateRoomOpen(true)
                hostServer?.broadcast(Message.ReturnToLobby)
                lobbyPlayers = hostServer?.players?.value ?: emptyList()
                screen = Screen.LOBBY_HOST
            },
            onHome = { exitToHome() }
        )

        Screen.MP_MESSAGE -> LobbyContent(
            title = "Partida terminada",
            status = endedMessage,
            players = currentPlayers(),
            badgeLabel = if (onlineMode) "Online" else "WiFi Local",
            onExit = { exitToHome() }
        )
    }
    MenuFlotante(
        prefs,
        opcionesPartida,
        prototipoPlushFoto = screen == Screen.HOME
    )
    }
}

