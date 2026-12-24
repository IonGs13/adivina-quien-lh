package com.jugador.adivinaquien.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jugador.adivinaquien.ui.theme.Temas

// Colores y piezas visuales que se repiten en todas las pantallas:
// fondo, insignias y botones. Vivían en GameScreens.kt; se separaron
// para que ese archivo se vaya partiendo en piezas chicas, sin
// cambiar cómo se ve ni cómo se juega la aplicación.

// Los colores salen del tema elegido (Neutral, SansTill, 10/17 o Plush);
// al cambiar de tema, toda la app se repinta al momento.
internal val FondoA: Color get() = Temas.actual.background
internal val FondoB: Color get() = Temas.actual.fondoSecundario
internal val Tarjeta: Color get() = Temas.actual.surface
internal val Dorado: Color get() = Temas.actual.border
internal val Morado: Color get() = Temas.actual.primary
internal val Esmeralda: Color get() = Temas.actual.secondary
internal val TextoSuave: Color get() = Temas.actual.textSecondary
// Acento de turno y ganador (en 10/17 es el dorado pálido).
internal val AcentoTurno: Color get() = Temas.actual.colorTurno


@Composable
internal fun FondoJuego(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(FondoA, FondoB)))
    ) {
        if (Temas.actual.fondoTexturizado) {
            // Textura sutil tipo fibra de carbono: rayas
            // diagonales apenas visibles, sin imágenes.
            Canvas(modifier = Modifier.fillMaxSize()) {
                val paso = 14.dp.toPx()
                val trazo = 5.dp.toPx()
                var x = -size.height
                while (x < size.width) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.035f),
                        start = Offset(x, size.height),
                        end = Offset(x + size.height, 0f),
                        strokeWidth = trazo
                    )
                    x += paso
                }
            }
        }
        if (Temas.actual.esPeluche) {
            // Textura de tela sutil: trama cruzada apenas
            // visible y puntos suaves, sin imágenes.
            Canvas(modifier = Modifier.fillMaxSize()) {
                val paso = 10.dp.toPx()
                var x = 0f
                while (x < size.width) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.05f),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1.5f
                    )
                    x += paso
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.05f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.5f
                    )
                    y += paso
                }
            }
        }
        content()
    }
}

@Composable
internal fun Insignia(texto: String, color: Color = Temas.actual.border) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(Temas.actual.buttonRadiusDp.dp))
            .background(color.copy(alpha = 0.16f))
            .border(
                1.dp, color.copy(alpha = 0.55f),
                RoundedCornerShape(Temas.actual.buttonRadiusDp.dp)
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(texto, color = color, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun BotonPrincipal(
    texto: String,
    enabled: Boolean = true,
    color: Color = Temas.actual.primary,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = Temas.actual.onPrimary,
            disabledContainerColor = Tarjeta,
            disabledContentColor = TextoSuave
        ),
        shape = RoundedCornerShape(Temas.actual.buttonRadiusDp.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .then(
                if (Temas.actual.esPeluche) {
                    Modifier.shadow(
                        elevation = 8.dp,
                        shape = RoundedCornerShape(
                            Temas.actual.buttonRadiusDp.dp
                        )
                    )
                } else {
                    Modifier
                }
            )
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
        shape = RoundedCornerShape(Temas.actual.buttonRadiusDp.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
    ) { Text(texto) }
}

