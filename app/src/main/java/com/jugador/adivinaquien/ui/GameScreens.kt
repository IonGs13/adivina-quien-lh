package com.jugador.adivinaquien.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
private enum class Screen { HOME, CATEGORY, PICKER, BOARD, WINNER, LOBBY_HOST, JOIN, LOBBY_CLIENT }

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

    when (screen) {
        Screen.HOME -> HomeScreen(
            playerName = playerName,
            onPlayerNameChange = { playerName = it },
            onPlay = { screen = Screen.CATEGORY },
            onCreateRoom = { screen = Screen.LOBBY_HOST },
            onJoinRoom = { screen = Screen.JOIN }
        )

        Screen.LOBBY_HOST -> HostLobbyScreen(
            hostName = playerName.ifBlank { "Anfitrión" },
            onExit = { screen = Screen.HOME }
        )

        Screen.JOIN -> JoinScreen(
            onRoomSelected = { room ->
                val connection = ClientConnection()
                clientConnection = connection
                screen = Screen.LOBBY_CLIENT
                // La conexión se hace desde la pantalla de la sala.
                pendingRoom = room
            },
            onBack = { screen = Screen.HOME }
        )

        Screen.LOBBY_CLIENT -> ClientLobbyScreen(
            playerName = playerName.ifBlank { "Jugador" },
            room = pendingRoom,
            connection = clientConnection,
            players = lobbyPlayers,
            onPlayersChange = { lobbyPlayers = it },
            onExit = {
                clientConnection?.close()
                clientConnection = null
                lobbyPlayers = emptyList()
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
                // Tú eliges en la siguiente pantalla, y tu propio
                // personaje secreto queda oculto para ti.
                testPlayers.filter { !it.isHost }.forEach { bot ->
                    val options = characters.shuffled()
                    for (option in options) {
                        if (newEngine.chooseSecret(bot.id, option.id)) break
                    }
                }
                engine = newEngine
                screen = Screen.PICKER
            },
            onBack = { screen = Screen.HOME }
        )

        Screen.PICKER -> {
            val currentEngine = engine
            if (currentEngine != null) {
                val targetId = currentEngine.targetFor("tu")
                val targetName = testPlayers.firstOrNull { it.id == targetId }?.name ?: ""
                PickerScreen(
                    targetName = targetName,
                    characters = characters,
                    onCharacterSelected = { character ->
                        if (currentEngine.chooseSecret("tu", character.id)) {
                            screen = Screen.BOARD
                        }
                    }
                )
            }
        }

        Screen.BOARD -> {
            val currentEngine = engine
            if (currentEngine != null) {
                BoardScreen(
                    categoryName = category?.name ?: "",
                    characters = characters,
                    engine = currentEngine,
                    onWin = { screen = Screen.WINNER },
                    onExit = { screen = Screen.HOME }
                )
            }
        }

        Screen.WINNER -> {
            val currentEngine = engine
            val secretId = currentEngine?.secretFor("tu")
            val secretName = characters.firstOrNull { it.id == secretId }?.name ?: ""
            WinnerScreen(
                secretName = secretName,
                onPlayAgain = { screen = Screen.CATEGORY },
                onHome = { screen = Screen.HOME }
            )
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
private fun HostLobbyScreen(hostName: String, onExit: () -> Unit) {
    val context = LocalContext.current
    val server = remember { HostServer() }
    val nsd = remember { NsdHelper(context) }
    val players by server.players.collectAsState()

    DisposableEffect(Unit) {
        val port = server.start(hostName)
        nsd.registerRoom(hostName, port)
        onDispose {
            nsd.unregisterRoom()
            server.stop()
        }
    }

    LobbyContent(
        title = "Sala de $hostName",
        status = "Esperando jugadores en la misma WiFi…",
        players = players,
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
    onCharacterSelected: (Character) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Elige el personaje secreto de $targetName",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text("Tu propio personaje ya fue elegido por otro jugador y no lo conoces.")
        Spacer(modifier = Modifier.height(16.dp))
        CharacterGrid(
            characters = characters,
            eliminatedIds = emptySet(),
            onCharacterClick = onCharacterSelected
        )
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
                modifier = Modifier.alpha(if (eliminated) 0.35f else 1f),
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
