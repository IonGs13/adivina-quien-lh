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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jugador.adivinaquien.ui.theme.Temas
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// Colores y piezas visuales que se repiten en todas las pantallas:
// fondo, insignias y botones. Vivían en GameScreens.kt; se separaron
// para que ese archivo se vaya partiendo en piezas chicas, sin
// cambiar cómo se ve ni cómo se juega la aplicación.

// Los colores salen del tema elegido (Neutral, SansTill, 10/17,
// Plush o Morana);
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
        if (Temas.actual.esMorana) {
            FondoMorana()
        }
        content()
    }
}

// Fondo del tema Morana, dibujado en código sin imágenes:
// cúpula de cristal con estrellas arriba, plantas en las
// esquinas y luces moradas de la ciudad abajo. Todo con
// poca opacidad para que el texto se siga leyendo bien.
@Composable
private fun FondoMorana() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val azar = Random(20261223)

        // Estrellas en la parte alta, dentro de la cúpula.
        repeat(170) {
            val x = azar.nextFloat() * w
            val y = azar.nextFloat() * h * 0.55f
            val r = 0.8f + azar.nextFloat() * 1.9f
            val alfa = 0.25f + azar.nextFloat() * 0.65f
            drawCircle(
                color = Color(0xFFEDE9FE).copy(alpha = alfa),
                radius = r,
                center = Offset(x, y)
            )
        }
        // Unos pocos destellos grandes con cruz de luz.
        repeat(14) {
            val x = azar.nextFloat() * w
            val y = azar.nextFloat() * h * 0.42f
            val largo = 5f + azar.nextFloat() * 7f
            val color = Color(0xFFC4B5FD).copy(alpha = 0.55f)
            drawLine(color, Offset(x - largo, y), Offset(x + largo, y), 1.6f, StrokeCap.Round)
            drawLine(color, Offset(x, y - largo), Offset(x, y + largo), 1.6f, StrokeCap.Round)
            drawCircle(Color.White.copy(alpha = 0.8f), 1.8f, Offset(x, y))
        }

        // Cúpula de cristal: arcos concéntricos y nervios
        // que salen del centro alto, como un invernadero.
        val centroCupula = Offset(w / 2f, -h * 0.32f)
        val radioMax = w * 1.05f
        for (i in 1..5) {
            val radio = radioMax * i / 5f
            drawArc(
                color = Color(0xFF2A1660).copy(alpha = 0.85f),
                startAngle = 15f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(centroCupula.x - radio, centroCupula.y - radio),
                size = Size(radio * 2f, radio * 2f),
                style = Stroke(width = 5f)
            )
            drawArc(
                color = Color(0xFF8B5CF6).copy(alpha = 0.16f),
                startAngle = 15f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(centroCupula.x - radio, centroCupula.y - radio),
                size = Size(radio * 2f, radio * 2f),
                style = Stroke(width = 1.4f)
            )
        }
        for (grados in 20..160 step 14) {
            val rad = grados * PI / 180.0
            val fin = Offset(
                centroCupula.x + (radioMax * cos(rad)).toFloat(),
                centroCupula.y + (radioMax * sin(rad)).toFloat()
            )
            drawLine(
                color = Color(0xFF2A1660).copy(alpha = 0.8f),
                start = centroCupula,
                end = fin,
                strokeWidth = 4.5f
            )
        }

        // Plantas en las esquinas de la cúpula y de abajo.
        hojasMorana(Offset(0f, h * 0.30f), -35f, azar)
        hojasMorana(Offset(w, h * 0.30f), 215f, azar)
        hojasMorana(Offset(0f, h), -55f, azar)
        hojasMorana(Offset(w, h), 235f, azar)

        // Ciudad abajo: siluetas de edificios con ventanas
        // y luces moradas y violetas.
        val baseCiudad = h * 0.86f
        var xEdificio = -w * 0.02f
        while (xEdificio < w) {
            val anchoEdificio = w * (0.07f + azar.nextFloat() * 0.09f)
            val altoEdificio = h * (0.05f + azar.nextFloat() * 0.11f)
            drawRect(
                color = Color(0xFF0D0529).copy(alpha = 0.92f),
                topLeft = Offset(xEdificio, h - altoEdificio),
                size = Size(anchoEdificio, altoEdificio)
            )
            val columnas = (anchoEdificio / 16f).toInt().coerceAtLeast(1)
            val filas = (altoEdificio / 20f).toInt().coerceAtLeast(1)
            for (cx in 0 until columnas) {
                for (fy in 0 until filas) {
                    if (azar.nextFloat() < 0.42f) {
                        val tono = when (azar.nextInt(3)) {
                            0 -> Color(0xFFA855F7)
                            1 -> Color(0xFFC084FC)
                            else -> Color(0xFF7C3AED)
                        }
                        drawRect(
                            color = tono.copy(
                                alpha = 0.35f + azar.nextFloat() * 0.55f
                            ),
                            topLeft = Offset(
                                xEdificio + 5f + cx * 16f,
                                h - altoEdificio + 7f + fy * 20f
                            ),
                            size = Size(4.5f, 6f)
                        )
                    }
                }
            }
            xEdificio += anchoEdificio + w * 0.012f
        }
        // Resplandor violeta sobre la ciudad.
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0xFF7C3AED).copy(alpha = 0.20f)
                ),
                startY = baseCiudad,
                endY = h
            ),
            topLeft = Offset(0f, baseCiudad),
            size = Size(w, h - baseCiudad)
        )
        // Lucecitas sueltas entre las plantas de abajo.
        repeat(46) {
            val x = azar.nextFloat() * w
            val y = h * 0.82f + azar.nextFloat() * h * 0.17f
            drawCircle(
                color = Color(0xFFC084FC).copy(
                    alpha = 0.3f + azar.nextFloat() * 0.6f
                ),
                radius = 1.2f + azar.nextFloat() * 2.2f,
                center = Offset(x, y)
            )
        }
    }
}

// Hojas alargadas oscuras con un toque morado, saliendo
// de una esquina del fondo Morana.
private fun DrawScope.hojasMorana(
    esquina: Offset,
    direccion: Float,
    azar: Random
) {
    val w = size.width
    repeat(16) { i ->
        val angulo = direccion + (i - 8) * 9f +
            azar.nextFloat() * 6f
        val largo = w * (0.16f + azar.nextFloat() * 0.22f)
        val ancho = largo * 0.30f
        val rad = angulo * PI / 180.0
        val centro = Offset(
            esquina.x + (largo * 0.5f * cos(rad)).toFloat(),
            esquina.y + (largo * 0.5f * sin(rad)).toFloat()
        )
        val colorHoja = if (i % 3 == 0) {
            Color(0xFF2E1065)
        } else {
            Color(0xFF123524)
        }
        rotate(degrees = angulo, pivot = centro) {
            drawOval(
                color = colorHoja.copy(alpha = 0.75f),
                topLeft = Offset(
                    centro.x - largo / 2f,
                    centro.y - ancho / 2f
                ),
                size = Size(largo, ancho)
            )
        }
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
    val forma = RoundedCornerShape(Temas.actual.buttonRadiusDp.dp)
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            // En Morana el fondo es el degradado de abajo,
            // así que el botón en sí va transparente.
            containerColor = if (Temas.actual.esMorana) {
                Color.Transparent
            } else {
                color
            },
            contentColor = Temas.actual.onPrimary,
            disabledContainerColor = if (Temas.actual.esMorana) {
                Color.Transparent
            } else {
                Tarjeta
            },
            disabledContentColor = TextoSuave
        ),
        shape = forma,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .then(
                when {
                    Temas.actual.esPeluche -> Modifier.shadow(
                        elevation = 8.dp,
                        shape = forma
                    )
                    Temas.actual.esMorana -> Modifier
                        .shadow(
                            elevation = 10.dp,
                            shape = forma,
                            ambientColor = Color(0xFF7C3AED),
                            spotColor = Color(0xFFA855F7)
                        )
                        .clip(forma)
                        .background(
                            if (enabled) {
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFF5B21B6),
                                        Color(0xFF9333EA),
                                        Color(0xFFA855F7)
                                    )
                                )
                            } else {
                                Brush.horizontalGradient(
                                    listOf(Tarjeta, Tarjeta)
                                )
                            }
                        )
                    else -> Modifier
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

