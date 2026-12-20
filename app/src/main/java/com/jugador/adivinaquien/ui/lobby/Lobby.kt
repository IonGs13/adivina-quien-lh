package com.jugador.adivinaquien.ui.lobby

import androidx.compose.foundation.background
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
        onStart = if (players.size >= 2) onStart else null,
        onExit = onExit
    )
}

// Busca salas en la WiFi y deja elegir una.
@Composable
internal fun JoinScreen(
    onRoomSelected: (DiscoveredRoom) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val nsd = remember { NsdHelper(context) }
    var rooms by remember { mutableStateOf<List<DiscoveredRoom>>(emptyList()) }
    var nsdError by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        nsd.discoverRooms(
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
internal fun LobbyContent(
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
