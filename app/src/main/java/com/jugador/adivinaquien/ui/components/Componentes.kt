package com.jugador.adivinaquien.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// Colores y piezas visuales que se repiten en todas las pantallas:
// fondo, insignias y botones. Vivían en GameScreens.kt; se separaron
// para que ese archivo se vaya partiendo en piezas chicas, sin
// cambiar cómo se ve ni cómo se juega la aplicación.

// Paleta del diseño: carbón azulado, dorado sutil, morado y esmeralda.
internal val FondoA = Color(0xFF121622)
internal val FondoB = Color(0xFF181E2E)
internal val Tarjeta = Color(0xFF1E2638)
internal val Dorado = Color(0xFFF5C451)
internal val Morado = Color(0xFF8B5CF6)
internal val Esmeralda = Color(0xFF10B981)
internal val TextoSuave = Color(0xFFAEB8CC)


@Composable
internal fun FondoJuego(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(FondoA, FondoB)))
    ) { content() }
}

@Composable
internal fun Insignia(texto: String, color: Color = Dorado) {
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
internal fun BotonPrincipal(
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
internal fun BotonSecundario(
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

