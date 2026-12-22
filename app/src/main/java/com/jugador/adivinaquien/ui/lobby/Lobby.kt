package com.jugador.adivinaquien.ui.lobby

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jugador.adivinaquien.data.models.Player
import com.jugador.adivinaquien.network.DiscoveredRoom
import com.jugador.adivinaquien.network.HostServer
import com.jugador.adivinaquien.network.NsdHelper
import com.jugador.adivinaquien.network.normalizeRoomCode
import com.jugador.adivinaquien.network.roomAddresses
import com.jugador.adivinaquien.network.protocol.ROOM_PORT
import com.jugador.adivinaquien.ui.theme.Temas
import com.jugador.adivinaquien.ui.components.BotonPrincipal
import com.jugador.adivinaquien.ui.components.BotonSecundario
import com.jugador.adivinaquien.ui.components.Dorado
import com.jugador.adivinaquien.ui.components.Esmeralda
import com.jugador.adivinaquien.ui.components.FondoJuego
import com.jugador.adivinaquien.ui.components.Insignia
import com.jugador.adivinaquien.ui.components.Morado
import com.jugador.adivinaquien.ui.components.Tarjeta
import com.jugador.adivinaquien.ui.components.TextoSuave

// Sala de espera por WiFi: crear sala, buscar salas y ver quién entró.
// Se separaron de GameScreens.kt sin cambiar cómo se ven ni cómo funcionan.

// Sala del anfitrión: anuncia la sala en la WiFi y muestra
// los jugadores que van entrando.
@Composable
internal fun HostLobbyScreen(
    onlineMode: Boolean = false,
    hostName: String,
    server: HostServer?,
    port: Int = 0,
    passwordSet: Boolean = false,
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
    val addresses = remember { roomAddresses() }
    val roomCode by (server?.roomCode
        ?: kotlinx.coroutines.flow.MutableStateFlow("")).collectAsState()
    val brokerError by (server?.brokerError
        ?: kotlinx.coroutines.flow.MutableStateFlow("")).collectAsState()
    val connectionInfo = buildString {
        if (onlineMode) {
            when {
                brokerError.isNotEmpty() -> append(brokerError)
                roomCode.isNotEmpty() -> {
                    append("Código de la sala: $roomCode\n")
                    append(
                        "Pásaselo a tu grupo por mensaje. Entran " +
                            "escribiendo el código, estén en la " +
                            "WiFi que estén."
                    )
                }
                else -> append("Creando tu código de sala…")
            }
            if (passwordSet) {
                append("\nLa sala tiene contraseña: compártela solo con tu grupo.")
            }
            return@buildString
        }
        if (addresses.vpnAddress != null) {
            append("Por VPN (otra red): ${addresses.vpnAddress}")
            if (port > 0) append("  ·  Puerto $port")
            append("\n")
        }
        if (addresses.wifiAddress != null) {
            append("Por WiFi (misma red): ${addresses.wifiAddress}")
            if (port > 0) append("  ·  Puerto $port")
            append("\n")
        }
        if (isEmpty()) {
            if (onlineMode) {
                append("No se ve tu IP de VPN. Activa la VPN ")
                append("(por ejemplo Tailscale) y vuelve a crear la sala.")
            } else {
                append("La sala se descubre sola en la WiFi. ")
                append("Activa tu VPN para ver tu IP y entrar desde otra red.")
            }
        } else {
            append(
                "Comparte tu IP y el puerto para que entren " +
                    "con \"Entrar por IP\"."
            )
        }
        if (passwordSet) {
            append("\nLa sala tiene contraseña: compártela solo con tu grupo.")
        }
    }
    LobbyContent(
        title = "Sala de $hostName",
        status = when {
            players.size < 2 ->
                "Esperando jugadores: ${players.size} en la sala " +
                    "(máximo $cupo). Con 2 ya pueden empezar."
            players.size < cupo ->
                "${players.size} jugadores en la sala (máximo $cupo). " +
                    "Ya pueden empezar con los que están."
            else -> "Sala completa: $cupo de $cupo. Ya pueden empezar."
        },
        players = players,
        badgeLabel = if (onlineMode) "Online" else "WiFi Local",
        connectionInfo = connectionInfo,
        onStart = if (players.size >= 2) onStart else null,
        onExit = onExit
    )
}

// Busca salas en la WiFi y deja elegir una.
@Composable
internal fun JoinScreen(
    onlineMode: Boolean = false,
    onRoomSelected: (DiscoveredRoom, String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val nsd = remember { NsdHelper(context) }
    var rooms by remember { mutableStateOf<List<DiscoveredRoom>>(emptyList()) }
    var nsdError by remember { mutableStateOf("") }
    var manualIp by remember { mutableStateOf("") }
    var roomCode by remember { mutableStateOf("") }
    var manualPort by remember { mutableStateOf(ROOM_PORT.toString()) }
    var roomPassword by remember { mutableStateOf("") }
    var manualError by remember { mutableStateOf("") }

    DisposableEffect(onlineMode) {
        // En Online no se buscan salas WiFi: se entra por IP.
        if (!onlineMode) nsd.discoverRooms(
            onRoomFound = { room ->
                rooms = (rooms.filter {
                    it.serviceName != room.serviceName
                } + room)
            },
            onRoomLost = { serviceName ->
                rooms = rooms.filter { it.serviceName != serviceName }
            },
            onError = { error -> nsdError = error }
        )
        onDispose { nsd.stopDiscovery() }
    }

    FondoJuego {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Volver") }
                Spacer(modifier = Modifier.width(8.dp))
                Insignia(if (onlineMode) "Online" else "WiFi Local")
            }
            Spacer(modifier = Modifier.height(16.dp))
            if (!onlineMode) {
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
            if (nsdError.isNotEmpty()) {
                Text(nsdError, color = Dorado)
                Spacer(modifier = Modifier.height(12.dp))
            }
            if (rooms.isEmpty()) {
                Text(
                    "Buscando salas… Asegúrate de que el anfitrión " +
                        "ya creó su sala.",
                    color = TextoSuave
                )
            } else {
                rooms.forEach { room ->
                    Card(
                        onClick = { onRoomSelected(room, roomPassword.trim()) },
                        colors = CardDefaults.cardColors(containerColor = Tarjeta),
                        shape = RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Dorado.copy(alpha = 0.4f), RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 18.dp))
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
            Spacer(modifier = Modifier.height(28.dp))
            }
            Text(
                if (onlineMode) "Entrar con código" else "Entrar por IP",
                style = if (onlineMode) {
                    MaterialTheme.typography.headlineMedium
                } else {
                    MaterialTheme.typography.titleLarge
                },
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                if (onlineMode) {
                    "Escribe el código que te pasó el anfitrión, " +
                        "por ejemplo LH-4821. Funciona desde " +
                        "cualquier WiFi, sin VPN."
                } else {
                    "Para jugar desde otra red con VPN (por ejemplo " +
                        "Tailscale): escribe la IP que muestra la sala " +
                        "del anfitrión."
                },
                color = TextoSuave
            )
            Spacer(modifier = Modifier.height(16.dp))
            if (onlineMode) {
                OutlinedTextField(
                    value = roomCode,
                    onValueChange = { roomCode = it; manualError = "" },
                    label = { Text("Código de la sala") },
                    placeholder = { Text("LH-4821") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Dorado,
                        unfocusedBorderColor = TextoSuave.copy(alpha = 0.55f)
                    ),
                    shape = RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
            } else {
            OutlinedTextField(
                value = manualIp,
                onValueChange = { manualIp = it; manualError = "" },
                label = { Text("IP del anfitrión") },
                placeholder = { Text("100.x.x.x") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Dorado,
                    unfocusedBorderColor = TextoSuave.copy(alpha = 0.55f)
                ),
                shape = RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = manualPort,
                onValueChange = { manualPort = it; manualError = "" },
                label = { Text("Puerto") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Dorado,
                    unfocusedBorderColor = TextoSuave.copy(alpha = 0.55f)
                ),
                shape = RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            }
            OutlinedTextField(
                value = roomPassword,
                onValueChange = { roomPassword = it },
                label = { Text("Contraseña de la sala (si puso una)") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Dorado,
                    unfocusedBorderColor = TextoSuave.copy(alpha = 0.55f)
                ),
                shape = RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            if (manualError.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(manualError, color = Dorado)
            }
            Spacer(modifier = Modifier.height(16.dp))
            BotonPrincipal(
                if (onlineMode) "Entrar con código" else "Entrar por IP",
                color = Esmeralda
            ) {
                if (onlineMode) {
                    val code = normalizeRoomCode(roomCode)
                    if (code == null) {
                        manualError =
                            "Escribe el código completo, por " +
                                "ejemplo LH-4821."
                    } else {
                        onRoomSelected(
                            DiscoveredRoom(
                                serviceName = "broker",
                                hostName = code,
                                host = code,
                                port = 0
                            ),
                            roomPassword.trim()
                        )
                    }
                } else {
                    val ip = manualIp.trim()
                    val port = manualPort.trim().toIntOrNull()
                    when {
                        ip.isEmpty() ->
                            manualError = "Escribe la IP del anfitrión."
                        port == null || port !in 1..65535 ->
                            manualError = "El puerto debe ser un número " +
                                "entre 1 y 65535."
                        else -> onRoomSelected(
                            DiscoveredRoom(
                                serviceName = "ip-manual",
                                hostName = "por IP",
                                host = ip,
                                port = port
                            ),
                            roomPassword.trim()
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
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
internal fun LobbyContent(
    title: String,
    status: String,
    players: List<Player>,
    badgeLabel: String = "WiFi Local",
    connectionInfo: String = "",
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
                Insignia(badgeLabel)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 18.dp))
                    .background(Tarjeta)
                    .border(1.dp, Esmeralda.copy(alpha = 0.45f), RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 18.dp))
                    .padding(16.dp)
            ) {
                Text(
                    if (connectionInfo.isEmpty()) {
                        "Red local compartida"
                    } else {
                        "Cómo entrar a esta sala"
                    },
                    fontWeight = FontWeight.Bold,
                    color = Esmeralda
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    connectionInfo.ifEmpty {
                        "La sala se descubre sola en la WiFi, sin IP manual. " +
                            "Comparte el nombre de la sala con tus amigos."
                    },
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
                        .clip(RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 16.dp))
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
internal fun WaitingScreen(
    text: String,
    assignedSecret: String = "",
    assignedFor: String = ""
) {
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
                        .clip(RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 18.dp))
                        .background(Tarjeta)
                        .border(1.dp, Dorado.copy(alpha = 0.5f), RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 18.dp))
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
