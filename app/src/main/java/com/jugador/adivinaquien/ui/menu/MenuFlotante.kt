package com.jugador.adivinaquien.ui.menu

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jugador.adivinaquien.ui.components.rememberTexturaPelucheFoto
import com.jugador.adivinaquien.ui.components.superficiePelucheFoto
import com.jugador.adivinaquien.ui.theme.TemaApp
import com.jugador.adivinaquien.ui.theme.Temas

private enum class Apartado { NINGUNO, COMO_JUGAR, AJUSTES, INFORMACION }

// Una acción de la partida que vive en el menú de las
// rayitas (antes era un botón abajo del tablero).
data class OpcionPartida(val texto: String, val accion: () -> Unit)

// Botón de menú arriba a la derecha, en todas las pantallas.
// Despliega hacia abajo: las acciones de la partida (si hay
// partida en curso), Cómo jugar, Ajustes e Información.
@Composable
fun MenuFlotante(
    prefs: SharedPreferences,
    opcionesPartida: List<OpcionPartida> = emptyList(),
    // Prototipo 4.1: botón con textura de peluche como
    // imagen, solo en la pantalla de inicio con Plush.
    prototipoPlushFoto: Boolean = false
) {
    var abierto by remember { mutableStateOf(false) }
    var apartado by remember { mutableStateOf(Apartado.NINGUNO) }
    val tema = Temas.actual
    val texturaMenuFoto = rememberTexturaPelucheFoto(
        if (prototipoPlushFoto && tema.esPeluche) "rosa" else null
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        if (abierto) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { abierto = false }
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(44.dp)
                    .then(
                        if (texturaMenuFoto != null) {
                            Modifier.superficiePelucheFoto(
                                textura = texturaMenuFoto,
                                colorBase = tema.surface,
                                radioDp = 22,
                                elevacion = 6.dp
                            )
                        } else {
                            Modifier
                                .clip(RoundedCornerShape(tema.buttonRadiusDp.dp))
                                .background(tema.surface)
                                .border(
                                    1.dp, tema.border.copy(alpha = 0.6f),
                                    RoundedCornerShape(tema.buttonRadiusDp.dp)
                                )
                        }
                    )
                    .clickable { abierto = !abierto },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "☰",
                    color = tema.secondary,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            if (abierto) {
                // Recuadro del menú con el mismo formato que
                // las tarjetas del tema: mismas esquinas,
                // borde y fondo. Antes era el menú de fábrica
                // de Material, que cambiaba de color y letra
                // pero no de forma.
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 52.dp)
                        .width(if (opcionesPartida.isEmpty()) 210.dp else 248.dp)
                        .clip(
                            RoundedCornerShape(tema.cardRadiusDp.dp)
                        )
                        .background(tema.surface)
                        .border(
                            tema.cardBorderWidthDp.dp,
                            tema.border.copy(alpha = 0.6f),
                            RoundedCornerShape(tema.cardRadiusDp.dp)
                        )
                        .padding(vertical = 6.dp)
                ) {
                    // Acciones de la partida en curso, con el
                    // mismo formato de opción del menú.
                    opcionesPartida.forEach { opcion ->
                        OpcionMenu(opcion.texto) {
                            abierto = false
                            opcion.accion()
                        }
                    }
                    if (opcionesPartida.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .height(1.dp)
                                .background(tema.border.copy(alpha = 0.35f))
                        )
                    }
                    OpcionMenu("Cómo jugar") {
                        abierto = false
                        apartado = Apartado.COMO_JUGAR
                    }
                    OpcionMenu("Ajustes") {
                        abierto = false
                        apartado = Apartado.AJUSTES
                    }
                    OpcionMenu("Información") {
                        abierto = false
                        apartado = Apartado.INFORMACION
                    }
                }
            }
        }
    }

    when (apartado) {
        Apartado.COMO_JUGAR -> DialogoComoJugar { apartado = Apartado.NINGUNO }
        Apartado.AJUSTES -> DialogoAjustes(prefs) { apartado = Apartado.NINGUNO }
        Apartado.INFORMACION -> DialogoInformacion { apartado = Apartado.NINGUNO }
        Apartado.NINGUNO -> Unit
    }
}

// Una opción del menú de las rayitas, con el color de
// texto del tema.
@Composable
private fun OpcionMenu(texto: String, onClick: () -> Unit) {
    val tema = Temas.actual
    Text(
        texto,
        color = tema.secondary,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    )
}

@Composable
private fun DialogoComoJugar(onCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Cómo jugar") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Cada jugador tiene un personaje secreto que los " +
                        "demás eligieron para él. Tú no sabes cuál es el tuyo.\n\n" +
                        "• En tu turno preguntas en voz alta algo que se " +
                        "responda solo sí o no. Ejemplo: «¿Soy hombre?»\n" +
                        "• Con la respuesta descartas en tu tablero los " +
                        "personajes que ya no pueden ser.\n" +
                        "• Solo quien tiene el turno puede descartar y " +
                        "adivinar. Los demás pueden marcar sospechosos.\n" +
                        "• Al terminar, toca «Ya pregunté · Pasar turno».\n" +
                        "• Si adivinas y fallas, ese personaje queda " +
                        "descartado y el turno pasa al siguiente.\n" +
                        "• Gana el primero que acierta su personaje secreto."
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onCerrar) { Text("Entendido") }
        }
    )
}

@Composable
private fun DialogoAjustes(prefs: SharedPreferences, onCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Ajustes") },
        text = {
            Column {
                Text(
                    "Temas",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "El tema cambia solo en tu teléfono y queda guardado.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(12.dp))
                Temas.lista.forEach { tema ->
                    FilaTema(
                        tema = tema,
                        elegido = Temas.actual.id == tema.id,
                        onClick = { Temas.aplicar(prefs, tema) }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCerrar) { Text("Cerrar") }
        }
    )
}

@Composable
private fun FilaTema(tema: TemaApp, elegido: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(tema.buttonRadiusDp.dp))
            .background(tema.surface)
            .border(
                if (elegido) 2.dp else 1.dp,
                if (elegido) tema.border else tema.border.copy(alpha = 0.4f),
                RoundedCornerShape(tema.buttonRadiusDp.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            tema.nombre,
            color = tema.secondary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        if (elegido) {
            Text("✓", color = tema.border, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DialogoInformacion(onCerrar: () -> Unit) {
    val context = LocalContext.current
    val version = remember {
        try {
            context.packageManager
                .getPackageInfo(context.packageName, 0).versionName ?: "3.1"
        } catch (e: Exception) {
            "3.1"
        }
    }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Información") },
        text = {
            Text(
                "Adivina Quién LH\n" +
                    "Versión $version\n\n" +
                    "El juego de Jony, Néstor y Erick, hecho entre los " +
                    "tres y solo para jugar entre ellos.\n\n" +
                    "Fuente del tema SansTill: Sans Forgetica, de RMIT " +
                    "University (licencia CC BY-NC, uso no comercial).\n\n" +
                    "Fuente del tema 10/17: Ninja Naruto, de sk89q " +
                    "(fuente de fans, no oficial; uso personal o " +
                    "comercial y distribución gratuita sin modificar, " +
                    "según su readme)."
            )
        },
        confirmButton = {
            TextButton(onClick = onCerrar) { Text("Cerrar") }
        }
    )
}
