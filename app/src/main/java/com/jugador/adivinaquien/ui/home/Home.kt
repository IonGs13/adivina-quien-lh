package com.jugador.adivinaquien.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jugador.adivinaquien.ui.components.BotonPelucheRedondo
import com.jugador.adivinaquien.ui.components.BotonPorcelanaRedondo
import com.jugador.adivinaquien.ui.components.BotonPrincipal
import com.jugador.adivinaquien.ui.components.BotonSecundario
import com.jugador.adivinaquien.ui.components.CampoNombrePeluche
import com.jugador.adivinaquien.ui.components.CampoTextoPorcelana
import com.jugador.adivinaquien.ui.components.Dorado
import com.jugador.adivinaquien.ui.components.Esmeralda
import com.jugador.adivinaquien.ui.components.FondoJuego
import com.jugador.adivinaquien.ui.components.Insignia
import com.jugador.adivinaquien.ui.components.Morado
import com.jugador.adivinaquien.ui.components.SelectorPeluche
import com.jugador.adivinaquien.ui.components.SelectorPorcelana
import com.jugador.adivinaquien.ui.components.Tarjeta
import com.jugador.adivinaquien.ui.components.TextoSuave
import com.jugador.adivinaquien.ui.components.rememberTexturaPelucheFoto
import com.jugador.adivinaquien.ui.components.superficiePelucheFoto
import com.jugador.adivinaquien.ui.theme.Temas

@Composable
internal fun HomeScreen(
    playerName: String,
    onPlayerNameChange: (String) -> Unit,
    maxPlayers: Int = 2,
    onMaxPlayersChange: (Int) -> Unit = {},
    onlineMode: Boolean = false,
    onOnlineModeChange: (Boolean) -> Unit = {},
    onPlay: () -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit
) {
    val nameOk = playerName.isNotBlank()
    val esPeluche = Temas.actual.esPeluche
    val esSansTill = Temas.actual.esSansTill
    // Prototipo 4.1: texturas de peluche como imagen, solo
    // en esta pantalla de inicio y solo con el tema Plush.
    val texturaRosaFoto = rememberTexturaPelucheFoto(
        if (esPeluche) "rosa" else null
    )
    val texturaRosaClaroFoto = rememberTexturaPelucheFoto(
        if (esPeluche) "rosa_claro" else null
    )

    FondoJuego(prototipoPlushFoto = esPeluche) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.weight(1f))

            // Logo circular
            when {
                esSansTill -> {
                    BotonPorcelanaRedondo(
                        texto = "?",
                        tamanoDp = 76,
                        fontSizeSp = 34
                    )
                }
                esPeluche -> {
                    BotonPelucheRedondo(
                        texto = "?",
                        texturaFoto = "cian",
                        colorBase = Color(0xFF28E0E0),
                        tamanoDp = 78,
                        fontSizeSp = 34,
                        colorTexto = Color(0xFF1B7070)
                    )
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(
                                if (Temas.actual.esMorana) {
                                    Brush.radialGradient(
                                        listOf(
                                            Color(0xFFF5F0FF),
                                            Color(0xFFC4B5FD),
                                            Color(0xFF8B5CF6)
                                        )
                                    )
                                } else {
                                    Brush.radialGradient(
                                        listOf(
                                            Morado.copy(alpha = 0.2f),
                                            Morado.copy(alpha = 0.2f)
                                        )
                                    )
                                }
                            )
                            .border(2.dp, Dorado, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "?",
                            style = MaterialTheme.typography.headlineLarge,
                            color = if (Temas.actual.esMorana) {
                                Color(0xFF2E1065)
                            } else {
                                Dorado
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Título
            Text(
                "Adivina Quién",
                style = MaterialTheme.typography.headlineLarge.copy(
                    shadow = if (esPeluche) {
                        Shadow(
                            color = Color(0xFF9B4F96),
                            offset = Offset(1.5f, 2.5f),
                            blurRadius = 2f
                        )
                    } else {
                        null
                    }
                ),
                color = when {
                    esSansTill -> Color(0xFF6B4F2A)
                    esPeluche -> Color(0xFF3F0069)
                    else -> MaterialTheme.colorScheme.onBackground
                },
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Subtítulo
            Text(
                "Deducción social en tu teléfono",
                color = when {
                    esSansTill -> Color(0xFF7A6448)
                    esPeluche -> Color(0xFF06166B)
                    else -> TextoSuave
                },
                fontWeight = if (esPeluche) FontWeight.SemiBold else FontWeight.Normal,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Selector WiFi Local / Online
            when {
                esSansTill -> {
                    SelectorPorcelana(
                        izquierda = "WiFi Local",
                        derecha = "Online",
                        esIzquierda = !onlineMode,
                        onIzquierda = { onOnlineModeChange(false) },
                        onDerecha = { onOnlineModeChange(true) }
                    )
                }
                esPeluche -> {
                    SelectorPeluche(
                        foto = true,
                        izquierda = "WiFi Local",
                        derecha = "Online",
                        esIzquierda = !onlineMode,
                        colorActivo = Color(0xFF00FFFF),
                        colorInactivo = Color(0xFFFF8AF1),
                        onIzquierda = { onOnlineModeChange(false) },
                        onDerecha = { onOnlineModeChange(true) }
                    )
                }
                else -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(
                                RoundedCornerShape(
                                    if (Temas.actual.buttonRadiusDp == 0) 0.dp else 16.dp
                                )
                            )
                            .background(Tarjeta)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(
                                    RoundedCornerShape(
                                        if (Temas.actual.buttonRadiusDp == 0) 0.dp else 13.dp
                                    )
                                )
                                .background(if (!onlineMode) Morado else Color.Transparent)
                                .clickable { onOnlineModeChange(false) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "WiFi Local",
                                fontWeight = if (!onlineMode) FontWeight.Bold else FontWeight.Normal,
                                color = if (!onlineMode) Color.White else TextoSuave,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(
                                    RoundedCornerShape(
                                        if (Temas.actual.buttonRadiusDp == 0) 0.dp else 13.dp
                                    )
                                )
                                .background(if (onlineMode) Morado else Color.Transparent)
                                .clickable { onOnlineModeChange(true) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Online",
                                fontWeight = if (onlineMode) FontWeight.Bold else FontWeight.Normal,
                                color = if (onlineMode) Color.White else TextoSuave,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Campo Tu nombre
            when {
                esSansTill -> {
                    CampoTextoPorcelana(
                        valor = playerName,
                        etiqueta = "Tu nombre",
                        isError = !nameOk,
                        supportingText = if (!nameOk) {
                            { Text("Escribe tu nombre para jugar en sala") }
                        } else null,
                        onValueChange = onPlayerNameChange
                    )
                }
                esPeluche -> {
                    CampoNombrePeluche(
                        foto = true,
                        valor = playerName,
                        etiqueta = "Tu nombre",
                        onValueChange = onPlayerNameChange
                    )
                    if (!nameOk) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Escribe tu nombre para jugar en sala",
                            color = Color(0xFF06166B),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                else -> {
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
                            unfocusedBorderColor = TextoSuave.copy(alpha = 0.55f)
                        ),
                        shape = RoundedCornerShape(
                            if (Temas.actual.buttonRadiusDp == 0) 0.dp else 16.dp
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Crear sala
            BotonPrincipal(
                texto = "Crear sala",
                enabled = nameOk,
                color = if (esPeluche) Color(0xFF00FFFF) else Morado,
                texturaFoto = if (esPeluche) "cian" else null
            ) {
                onCreateRoom()
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Unirse a una sala
            if (esPeluche) {
                OutlinedButton(
                    onClick = onJoinRoom,
                    enabled = nameOk,
                    shape = RoundedCornerShape(26.dp),
                    border = null,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color(0xFF3F0069)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .superficiePelucheFoto(
                            textura = if (nameOk) texturaRosaFoto else null,
                            colorBase = Color(0xFFFF8AF1),
                            radioDp = 26,
                            elevacion = if (nameOk) 8.dp else 2.dp
                        )
                ) {
                    Text("Unirse a una sala", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            } else {
                BotonSecundario("Unirse a una sala", enabled = nameOk) { onJoinRoom() }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Jugar en este teléfono
            if (esPeluche) {
                OutlinedButton(
                    onClick = onPlay,
                    shape = RoundedCornerShape(26.dp),
                    border = null,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color(0xFF3F0069)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .superficiePelucheFoto(
                            textura = texturaRosaClaroFoto,
                            colorBase = Color(0xFFFFC4FB),
                            radioDp = 26,
                            elevacion = 8.dp
                        )
                ) {
                    Text("Jugar en este teléfono", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            } else {
                BotonSecundario("Jugar en este teléfono") { onPlay() }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                if (onlineMode) {
                    "Para jugar de lejos con código de sala, " +
                        "desde cualquier WiFi. Sin VPN."
                } else {
                    "Para jugar con otros teléfonos, todos deben estar " +
                        "conectados a la misma red WiFi."
                },
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    esSansTill -> Color(0xFF6B5335)
                    esPeluche -> Color(0xFF06166B)
                    else -> TextoSuave
                }
            )

            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
internal fun PlayerCountScreen(
    localMode: Boolean,
    onlineMode: Boolean = false,
    maxPlayers: Int,
    onMaxPlayersChange: (Int) -> Unit,
    roomPassword: String = "",
    onRoomPasswordChange: (String) -> Unit = {},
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
                Insignia(
                    when {
                        localMode -> "En este teléfono"
                        onlineMode -> "Online"
                        else -> "WiFi Local"
                    }
                )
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
                } else if (onlineMode) {
                    "Contándote a ti como anfitrión. Al crear la sala " +
                        "verás un código para compartir con tu grupo."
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
                        shape = RoundedCornerShape(
                            if (Temas.actual.buttonRadiusDp == 0) 0.dp else 16.dp
                        ),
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
            if (!localMode) {
                Spacer(modifier = Modifier.height(24.dp))
                OutlinedTextField(
                    value = roomPassword,
                    onValueChange = onRoomPasswordChange,
                    label = { Text("Contraseña de la sala (opcional)") },
                    singleLine = true,
                    supportingText = {
                        Text(
                            "Si pones una, quien entre debe escribirla. " +
                                "Déjala vacía para entrar sin contraseña."
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Dorado,
                        unfocusedBorderColor = TextoSuave.copy(alpha = 0.55f)
                    ),
                    shape = RoundedCornerShape(
                        if (Temas.actual.buttonRadiusDp == 0) 0.dp else 16.dp
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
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
