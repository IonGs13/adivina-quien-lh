package com.jugador.adivinaquien.ui.board

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jugador.adivinaquien.data.models.Character
import com.jugador.adivinaquien.game.GameEngine
import com.jugador.adivinaquien.game.GuessResult
import com.jugador.adivinaquien.ui.components.BotonPrincipal
import com.jugador.adivinaquien.ui.components.BotonSecundario
import com.jugador.adivinaquien.ui.components.AcentoTurno
import com.jugador.adivinaquien.ui.components.Dorado
import com.jugador.adivinaquien.ui.components.Esmeralda
import com.jugador.adivinaquien.ui.components.FondoJuego
import com.jugador.adivinaquien.ui.components.Insignia
import com.jugador.adivinaquien.ui.components.Morado
import com.jugador.adivinaquien.ui.components.Tarjeta
import com.jugador.adivinaquien.ui.components.TextoSuave
import com.jugador.adivinaquien.ui.theme.Temas

// Tableros de deducción y pantallas de ganador, en un teléfono y por WiFi.
// Se separaron de GameScreens.kt sin cambiar cómo se ven ni cómo funcionan.

// Una ronda de preguntas en el tablero: qué se preguntó,
// qué respondieron y cuántos personajes quedaban en pie.
internal data class RoundEntry(
    val round: Int,
    val question: String,
    val answer: String,
    val remainingCount: Int
)

// Tablero de deducción: descartes privados, rondas con pistas
// e historial local. La adivinanza la valida el anfitrión.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MpBoardScreen(
    categoryName: String,
    characters: List<Character>,
    playerNames: List<String> = emptyList(),
    message: String,
    onMessageChange: (String) -> Unit,
    onGuess: (Character) -> Unit,
    onExit: (() -> Unit)? = null,
    // Turnos (multijugador). Con los valores por defecto el
    // tablero se comporta como siempre, para el modo local.
    onlineMode: Boolean = false,
    turnPlayerName: String = "",
    isMyTurn: Boolean = true,
    onPassTurn: (() -> Unit)? = null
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
    var confirmExit by remember { mutableStateOf(false) }
    var clueText by remember { mutableStateOf("") }
    var clueAnswer by remember { mutableStateOf("Sí") }
    val remaining = characters.size - eliminatedIds.size

    LaunchedEffect(isMyTurn) {
        if (!isMyTurn) {
            guessMode = false
            guessCandidate = null
        }
    }

    FondoJuego {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 12.dp))
                        .background(Morado),
                    contentAlignment = Alignment.Center
                ) { Text("🎭", style = MaterialTheme.typography.titleLarge) }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Adivina Quién",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Insignia("$categoryName · Ronda $roundNumber", TextoSuave)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Insignia(
                if (playerNames.isEmpty()) {
                    "📱 Este teléfono"
                } else {
                    if (onlineMode) {
                        "🌐 Online · ${playerNames.size} Jugadores " +
                            "(${playerNames.joinToString(", ")})"
                    } else {
                        "📶 WiFi Local · ${playerNames.size} Jugadores " +
                            "(${playerNames.joinToString(", ")})"
                    }
                },
                Esmeralda
            )
            if (turnPlayerName.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Insignia(
                    if (isMyTurn) "¡Tu turno!" else "Turno de $turnPlayerName",
                    if (isMyTurn) AcentoTurno else Dorado
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 14.dp))
                        .background(Tarjeta)
                        .border(1.dp, Dorado.copy(alpha = 0.35f), RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        "Quedan:",
                        color = TextoSuave,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "🔍 $remaining / ${characters.size}",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 14.dp))
                        .background(Tarjeta)
                        .border(1.dp, Dorado.copy(alpha = 0.35f), RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        "Mi personaje asignado:",
                        color = TextoSuave,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "👁 Oculto",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
            if (message.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = Dorado,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Box(modifier = Modifier.weight(1f)) {
                CharacterGrid(
                    characters = characters,
                    eliminatedIds = eliminatedIds,
                    suspectIds = suspectIds,
                    onCharacterClick = { character ->
                        // Sin turno, tocar no descarta ni adivina;
                        // solo la pulsación larga (sospechoso) vale.
                        if (!isMyTurn) {
                            // Nada: hay que esperar el turno.
                        } else if (guessMode) {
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
            Spacer(modifier = Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 20.dp))
                    .background(Tarjeta)
                    .border(1.dp, Dorado.copy(alpha = 0.35f), RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 20.dp))
                    .padding(14.dp)
            ) {
                BotonPrincipal(
                    texto = if (guessMode) {
                        "Cancelar adivinanza"
                    } else {
                        "🎯 ¡Ya sé quién soy! Adivinar"
                    },
                    enabled = isMyTurn,
                    color = if (guessMode) TextoSuave.copy(alpha = 0.55f) else Morado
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
                if (!isMyTurn) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        "Espera tu turno: por ahora solo puedes marcar " +
                            "sospechosos manteniendo pulsado un personaje. " +
                            "Podrás descartar y adivinar cuando te toque.",
                        color = TextoSuave,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (isMyTurn && onPassTurn != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    BotonPrincipal(
                        texto = "Ya pregunté · Pasar turno",
                        color = AcentoTurno
                    ) {
                        guessMode = false
                        onPassTurn?.invoke()
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showClue = true },
                        shape = RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            "💬 Preguntar en voz alta",
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (eliminatedIds.isEmpty()) {
                                // Nada que reiniciar.
                            } else {
                                confirmReset = true
                            }
                        },
                        shape = RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            "🔄 Reiniciar descartes",
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    OutlinedButton(
                        onClick = { showHistory = true },
                        shape = RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            "🕐 Historial / Rondas",
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    if (isMyTurn) {
                        "Toca un personaje para descartar · Mantén pulsado " +
                            "para marcar sospechoso · Pregunta a tus amigos " +
                            "para adivinar tu personaje asignado"
                    } else {
                        "Mantén pulsado un personaje para marcarlo " +
                            "sospechoso mientras esperas tu turno"
                    },
                    color = TextoSuave,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                if (onExit != null) {
                    TextButton(
                        onClick = { confirmExit = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Salir de la partida", color = TextoSuave)
                    }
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
                            shape = RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 14.dp),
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

    if (confirmExit && onExit != null) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("¿Salir de la partida?") },
            text = {
                Text(
                    "Si sales, dejas esta partida. Tu tablero y tus " +
                        "descartes se pierden."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmExit = false
                    onExit?.invoke()
                }) { Text("Salir") }
            },
            dismissButton = {
                TextButton(onClick = { confirmExit = false }) {
                    Text("Seguir jugando")
                }
            }
        )
    }

    guessCandidate?.let { candidate ->
        AlertDialog(
            onDismissRequest = { guessCandidate = null },
            title = { Text("¿Eres ${candidate.name}?") },
            text = {
                Text(
                    if (turnPlayerName.isNotEmpty()) {
                        "Si aciertas, ganas la partida. Si fallas, ese " +
                            "personaje queda descartado y el turno pasa " +
                            "al siguiente jugador."
                    } else {
                        "Si aciertas, ganas la partida. Si fallas, no pasa " +
                            "nada: ese personaje queda descartado y puedes " +
                            "seguir intentando."
                    }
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
internal fun MpWinnerScreen(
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
            Insignia("Fin de la partida", AcentoTurno)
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
                        .clip(RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 18.dp))
                        .background(Tarjeta)
                        .border(1.dp, Dorado.copy(alpha = 0.45f), RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 18.dp))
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
                BotonPrincipal("Revancha rápida", color = AcentoTurno) { onPlayAgain() }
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

// Tablero de un solo teléfono: reutiliza el tablero de deducción.
@Composable
internal fun BoardScreen(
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
                GuessResult.NOT_PLAYING,
                GuessResult.NOT_YOUR_TURN -> {
                    message = "La partida no está en juego."
                }
            }
        },
        onExit = onExit,
        // Modo local, un solo teléfono: siempre es tu turno y
        // no hay botón de pasar turno.
        isMyTurn = true,
        onPassTurn = null
    )
}

@Composable
internal fun WinnerScreen(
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
            Insignia("Fin de la partida", AcentoTurno)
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
            BotonPrincipal("Revancha rápida", color = AcentoTurno) { onPlayAgain() }
            Spacer(modifier = Modifier.height(12.dp))
            BotonSecundario("Volver al inicio") { onHome() }
        }
    }
}

// Cuadrícula 4 x 5: imagen arriba y nombre abajo, con respaldo
// si falta la imagen, aspa al descartar y borde al sospechar.
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CharacterGrid(
    characters: List<Character>,
    eliminatedIds: Set<String>,
    selectedId: String? = null,
    suspectIds: Set<String> = emptySet(),
    onCharacterClick: (Character) -> Unit,
    onCharacterLongClick: (Character) -> Unit = {}
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(Temas.actual.gridColumns),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(characters) { character ->
            val eliminated = character.id in eliminatedIds
            val suspect = character.id in suspectIds
            Card(
                colors = CardDefaults.cardColors(containerColor = Tarjeta),
                shape = RoundedCornerShape(Temas.actual.cardRadiusDp.dp),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = if (Temas.actual.esPeluche) {
                        8.dp
                    } else {
                        1.dp
                    }
                ),
                modifier = Modifier
                    .combinedClickable(
                        onClick = { onCharacterClick(character) },
                        onLongClick = { onCharacterLongClick(character) }
                    )
                    .then(
                        when {
                            character.id == selectedId -> Modifier.border(
                                3.dp, Dorado, RoundedCornerShape(Temas.actual.cardRadiusDp.dp)
                            )
                            suspect -> Modifier.border(
                                2.dp, Esmeralda, RoundedCornerShape(Temas.actual.cardRadiusDp.dp)
                            )
                            eliminated -> Modifier.border(
                                1.dp,
                                TextoSuave.copy(alpha = 0.45f),
                                RoundedCornerShape(Temas.actual.cardRadiusDp.dp)
                            )
                            else -> Modifier.border(
                                Temas.actual.cardBorderWidthDp.dp,
                                Dorado.copy(
                                    alpha = if (Temas.actual.cardBorderWidthDp > 1) {
                                        1f
                                    } else {
                                        0.55f
                                    }
                                ),
                                RoundedCornerShape(Temas.actual.cardRadiusDp.dp)
                            )
                        }
                    )
            ) {
                Box {
                    Box(modifier = Modifier.alpha(if (eliminated) Temas.actual.eliminatedAlpha else 1f)) {
                        CharacterImage(character)
                    }
                    // Degradado oscuro abajo para que el nombre se lea
                    // encima de cualquier foto.
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.45f to Color.Transparent,
                                        0.72f to Color.Black.copy(alpha = 0.45f),
                                        1f to Color.Black.copy(alpha = 0.88f)
                                    )
                                )
                            )
                    )
                    if (Temas.actual.esPeluche) {
                        // Costura punteada de peluche, por
                        // dentro del borde de la tarjeta.
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .drawBehind {
                                    val inset = 5.dp.toPx()
                                    drawRoundRect(
                                        color = Color.White
                                            .copy(alpha = 0.75f),
                                        topLeft = Offset(inset, inset),
                                        size = androidx.compose.ui
                                            .geometry.Size(
                                                size.width - inset * 2,
                                                size.height - inset * 2
                                            ),
                                        cornerRadius = CornerRadius(
                                            (Temas.actual.cardRadiusDp - 4)
                                                .dp.toPx()
                                        ),
                                        style = Stroke(
                                            width = 2.dp.toPx(),
                                            pathEffect = PathEffect
                                                .dashPathEffect(
                                                    floatArrayOf(
                                                        7.dp.toPx(),
                                                        5.dp.toPx()
                                                    )
                                                )
                                        )
                                    )
                                }
                        )
                    }
                    Text(
                        text = character.name,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall.copy(
                            // Nombres largos un poco más chicos para
                            // que quepan en dos líneas sin cortarse.
                            fontSize = if (character.name.length > 16) {
                                10.sp
                            } else {
                                11.sp
                            },
                            lineHeight = 12.sp,
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.9f),
                                offset = Offset(0f, 1f),
                                blurRadius = 3f
                            )
                        ),
                        fontWeight = FontWeight.Bold,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = if (eliminated) {
                                TextoSuave
                            } else if (Temas.actual.esClaro) {
                                // Sobre el degradado oscuro de la
                                // tarjeta el nombre va en blanco.
                                Color.White
                            } else {
                                Temas.actual.secondary
                            },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 5.dp)
                    )
                    if (eliminated) {
                        Text(
                            "✕",
                            color = Color(0xFFFF6B6B),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.displayMedium,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
            }
        }
    }
}

// Caché de imágenes compartida por todas las tarjetas: cada
// personaje se decodifica una sola vez, reducido a unos 240 px,
// en vez de decodificar la imagen completa en cada tarjeta.
private object CacheImagenesPersonaje {
    // Un octavo de la memoria disponible, en KB.
    private val cache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            value.byteCount / 1024
    }

    fun obtener(context: Context, imagePath: String): Bitmap? {
        cache.get(imagePath)?.let { return it }
        val bitmap = decodificarReducida(context, imagePath) ?: return null
        cache.put(imagePath, bitmap)
        return bitmap
    }

    // Decodifica reducido hacia ~240 px: primero solo se leen las
    // medidas (inJustDecodeBounds) y luego se decodifica con
    // inSampleSize, sin cargar nunca la imagen completa.
    private fun decodificarReducida(
        context: Context,
        imagePath: String
    ): Bitmap? {
        val assets = context.applicationContext.assets
        return try {
            // La imagen va dentro de la app como texto base64
            // (.webp.b64), igual que las fuentes: se decodifica
            // aquí, sin red. Ver IMAGENES.md.
            val bytes = Base64.decode(
                assets.open(imagePath).bufferedReader().use { it.readText() },
                Base64.DEFAULT
            )
            val medidas = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, medidas)
            if (medidas.outWidth <= 0 || medidas.outHeight <= 0) {
                return null
            }
            var inSampleSize = 1
            while (medidas.outWidth / (inSampleSize * 2) >= 240 &&
                medidas.outHeight / (inSampleSize * 2) >= 240
            ) {
                inSampleSize *= 2
            }
            val opciones = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opciones)
        } catch (e: Exception) {
            null
        }
    }
}

// Imagen del personaje desde assets. Si falta, tarjeta de
// respaldo con la inicial y el nombre centrado.
@Composable
private fun CharacterImage(character: Character) {
    val context = LocalContext.current
    val bitmap = remember(character.imagePath) {
        CacheImagenesPersonaje.obtener(context, character.imagePath)
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = character.name,
            contentScale = ContentScale.Crop,
            // Recorte focal: la ventana se mueve hacia el rostro
            // o sujeto principal guardado en el catálogo.
            alignment = BiasAlignment(
                horizontalBias = character.focalX * 2f - 1f,
                verticalBias = character.focalY * 2f - 1f
            ),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.82f)
                .clip(RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 14.dp))
        )
    } else {
        // Respaldo sin imagen: mismo tamaño y radio que la foto,
        // borde punteado dorado e icono de la categoría. El
        // nombre lo sigue mostrando la tarjeta encima, abajo.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.82f)
                .clip(RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 14.dp))
                .background(colorFor(character.id).copy(alpha = 0.30f))
                .drawBehind {
                    drawRoundRect(
                        color = Dorado.copy(alpha = 0.65f),
                        cornerRadius = CornerRadius(14.dp.toPx()),
                        style = Stroke(
                            width = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(10f, 8f)
                            )
                        )
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = iconoCategoria(character.category),
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Sin imagen",
                    color = TextoSuave,
                    style = MaterialTheme.typography.labelSmall
                )
                // Aire abajo para que el nombre de la tarjeta
                // no tape el icono.
                Spacer(modifier = Modifier.height(22.dp))
            }
        }
    }
}

// Icono de cada categoría para la tarjeta de respaldo.
private fun iconoCategoria(category: String): String = when (category) {
    "celebrities" -> "⭐"
    "heroes" -> "🦸"
    "anime" -> "🌸"
    "movies" -> "🎬"
    "series" -> "📺"
    "movie_characters" -> "🍿"
    "series_characters" -> "🛋️"
    "food" -> "🍽️"
    "animated" -> "🧸"
    "brands" -> "🏷️"
    "animals" -> "🐾"
    "history" -> "🏛️"
    "videogames" -> "🎮"
    "game_characters" -> "🕹️"
    else -> "🎭"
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
