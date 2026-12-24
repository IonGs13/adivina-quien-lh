package com.jugador.adivinaquien.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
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

internal val FondoA: Color get() = Temas.actual.background
internal val FondoB: Color get() = Temas.actual.fondoSecundario
internal val Tarjeta: Color get() = Temas.actual.surface
internal val Dorado: Color get() = Temas.actual.border
internal val Morado: Color get() = Temas.actual.primary
internal val Esmeralda: Color get() = Temas.actual.secondary
internal val TextoSuave: Color get() = Temas.actual.textSecondary
internal val AcentoTurno: Color get() = Temas.actual.colorTurno

// Mezcla dos colores: 0 = este color, 1 = el otro.
private fun Color.mixWith(other: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = red + (other.red - red) * f,
        green = green + (other.green - green) * f,
        blue = blue + (other.blue - blue) * f,
        alpha = alpha + (other.alpha - alpha) * f
    )
}

// Costura punteada interior típica del tema peluche.
private fun DrawScope.dibujarCosturaPeluche(
    insetPx: Float,
    radioPx: Float,
    color: Color,
    grosorPx: Float
) {
    val ancho = size.width - insetPx * 2f
    val alto = size.height - insetPx * 2f
    if (ancho <= 0f || alto <= 0f) return
    val r = (radioPx - insetPx).coerceAtLeast(0f)
    val guion = 4.dp.toPx()
    val espacio = 3.dp.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(insetPx, insetPx),
        size = Size(ancho, alto),
        cornerRadius = CornerRadius(r, r),
        style = Stroke(
            width = grosorPx,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(
                floatArrayOf(guion, espacio), 0f
            )
        )
    )
}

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
            // Textura de felpa: puntitos y fibras muy suaves,
            // más dos resplandores tipo cojín grande.
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.22f, size.height * 0.16f),
                        radius = size.width * 0.85f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF8E3BC4).copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.88f),
                        radius = size.width * 0.90f
                    )
                )
                val azar = Random(42)
                val baseRadio = 1.dp.toPx()
                repeat(360) {
                    val x = azar.nextFloat() * size.width
                    val y = azar.nextFloat() * size.height
                    val radio = baseRadio * (0.7f + azar.nextFloat() * 1.3f)
                    val colorPunto = if (azar.nextFloat() < 0.6f) {
                        Color.White.copy(
                            alpha = 0.05f + azar.nextFloat() * 0.05f
                        )
                    } else {
                        Color(0xFF6A2C91).copy(
                            alpha = 0.035f + azar.nextFloat() * 0.045f
                        )
                    }
                    drawCircle(
                        color = colorPunto,
                        radius = radio,
                        center = Offset(x, y)
                    )
                }
                repeat(140) {
                    val x = azar.nextFloat() * size.width
                    val y = azar.nextFloat() * size.height
                    val largo = 4.dp.toPx() * (0.6f + azar.nextFloat() * 1.2f)
                    val angulo = (azar.nextFloat() * 2f * PI).toFloat()
                    val dx = cos(angulo.toDouble()).toFloat() * largo
                    val dy = sin(angulo.toDouble()).toFloat() * largo
                    drawLine(
                        color = Color.White.copy(alpha = 0.045f),
                        start = Offset(x, y),
                        end = Offset(x + dx, y + dy),
                        strokeWidth = 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
        if (Temas.actual.esMorana) {
            FondoMorana()
        }
        if (Temas.actual.esBosque) {
            FondoBosque()
        }
        // El fondo llega de borde a borde (también bajo la
        // barra transparente), pero el contenido se acomoda
        // dentro de la zona segura para que nada quede tapado
        // por la hora, la batería o los botones del teléfono.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            content()
        }
    }
}

// Fondo del tema Morana, dibujado en código sin imágenes:
// cúpula de cristal con estrellas arriba, plantas en las
// esquinas y luces moradas de la ciudad abajo.
@Composable
private fun FondoMorana() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val azar = Random(20261223)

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
        repeat(14) {
            val x = azar.nextFloat() * w
            val y = azar.nextFloat() * h * 0.42f
            val largo = 5f + azar.nextFloat() * 7f
            val color = Color(0xFFC4B5FD).copy(alpha = 0.55f)
            drawLine(color, Offset(x - largo, y), Offset(x + largo, y), 1.6f, StrokeCap.Round)
            drawLine(color, Offset(x, y - largo), Offset(x, y + largo), 1.6f, StrokeCap.Round)
            drawCircle(Color.White.copy(alpha = 0.8f), 1.8f, Offset(x, y))
        }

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

        hojasMorana(Offset(0f, h * 0.30f), -35f, azar)
        hojasMorana(Offset(w, h * 0.30f), 215f, azar)
        hojasMorana(Offset(0f, h), -55f, azar)
        hojasMorana(Offset(w, h), 235f, azar)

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
    val forma = RoundedCornerShape(Temas.actual.buttonRadiusDp.dp)
    if (Temas.actual.esPeluche) {
        Box(
            modifier = Modifier
                .shadow(
                    elevation = 3.dp,
                    shape = forma,
                    ambientColor = Color(0xFF8E3BC4),
                    spotColor = Color(0xFF6A2C91)
                )
                .clip(forma)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            color.mixWith(Color.White, 0.45f),
                            color.mixWith(Color.White, 0.15f)
                        )
                    )
                )
                .drawWithContent {
                    drawLine(
                        color = Color.White.copy(alpha = 0.5f),
                        start = Offset(size.width * 0.2f, 2.5.dp.toPx()),
                        end = Offset(size.width * 0.8f, 2.5.dp.toPx()),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    dibujarCosturaPeluche(
                        insetPx = 3.dp.toPx(),
                        radioPx = Temas.actual.buttonRadiusDp.dp.toPx(),
                        color = Temas.actual.text.copy(alpha = 0.35f),
                        grosorPx = 1.2.dp.toPx()
                    )
                    drawContent()
                }
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                texto,
                color = Temas.actual.text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    } else {
        Box(
            modifier = Modifier
                .clip(forma)
                .background(color.copy(alpha = 0.16f))
                .border(1.dp, color.copy(alpha = 0.55f), forma)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(texto, color = color, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
internal fun BotonPrincipal(
    texto: String,
    enabled: Boolean = true,
    color: Color = Temas.actual.primary,
    // Altura del botón; en el tablero se usa más bajito
    // para que se vean más personajes.
    alturaDp: Int = 54,
    onClick: () -> Unit
) {
    val forma = RoundedCornerShape(Temas.actual.buttonRadiusDp.dp)
    val esPeluche = Temas.actual.esPeluche
    val esMorana = Temas.actual.esMorana
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (esMorana || esPeluche) Color.Transparent else color,
            contentColor = Temas.actual.onPrimary,
            disabledContainerColor = if (esMorana || esPeluche) Color.Transparent else Tarjeta,
            disabledContentColor = TextoSuave
        ),
        shape = forma,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(alturaDp.dp)
            .then(
                when {
                    esPeluche -> Modifier
                        .shadow(
                            elevation = if (enabled) 9.dp else 2.dp,
                            shape = forma,
                            ambientColor = Color(0xFF8E3BC4),
                            spotColor = Color(0xFF6A2C91)
                        )
                        .clip(forma)
                        .background(
                            if (enabled) {
                                Brush.verticalGradient(
                                    listOf(
                                        color.mixWith(Color.White, 0.42f),
                                        color,
                                        color.mixWith(Color.Black, 0.12f)
                                    )
                                )
                            } else {
                                Brush.verticalGradient(
                                    listOf(
                                        Tarjeta.mixWith(Color.White, 0.20f),
                                        Tarjeta
                                    )
                                )
                            }
                        )
                        .drawWithContent {
                            drawLine(
                                color = Color.White.copy(
                                    alpha = if (enabled) 0.45f else 0.20f
                                ),
                                start = Offset(size.width * 0.22f, 5.dp.toPx()),
                                end = Offset(size.width * 0.78f, 5.dp.toPx()),
                                strokeWidth = 2.5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            dibujarCosturaPeluche(
                                insetPx = 6.dp.toPx(),
                                radioPx = Temas.actual.buttonRadiusDp.dp.toPx(),
                                color = Temas.actual.text.copy(
                                    alpha = if (enabled) 0.42f else 0.20f
                                ),
                                grosorPx = 1.8.dp.toPx()
                            )
                            drawContent()
                        }
                    esMorana -> Modifier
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
    val forma = RoundedCornerShape(Temas.actual.buttonRadiusDp.dp)
    if (Temas.actual.esPeluche) {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            shape = forma,
            border = null,
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color.Transparent,
                contentColor = Temas.actual.text,
                disabledContainerColor = Color.Transparent,
                disabledContentColor = TextoSuave
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .shadow(
                    elevation = if (enabled) 5.dp else 1.dp,
                    shape = forma,
                    ambientColor = Color(0xFF8E3BC4),
                    spotColor = Color(0xFF6A2C91)
                )
                .clip(forma)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Temas.actual.fondoSecundario.mixWith(Color.White, 0.35f),
                            Temas.actual.surface.mixWith(Color.White, 0.15f)
                        )
                    )
                )
                .drawWithContent {
                    drawLine(
                        color = Color.White.copy(alpha = 0.50f),
                        start = Offset(size.width * 0.20f, 4.dp.toPx()),
                        end = Offset(size.width * 0.80f, 4.dp.toPx()),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    dibujarCosturaPeluche(
                        insetPx = 5.dp.toPx(),
                        radioPx = Temas.actual.buttonRadiusDp.dp.toPx(),
                        color = Temas.actual.secondary.copy(alpha = 0.55f),
                        grosorPx = 1.6.dp.toPx()
                    )
                    drawContent()
                }
        ) { Text(texto, fontWeight = FontWeight.SemiBold) }
    } else {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            shape = forma,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) { Text(texto) }
    }
}

// Fondo del tema Bosque, dibujado en código sin imágenes:
// luna pálida arriba, luciérnagas doradas y verdes flotando,
// niebla suave y pinos oscuros abajo, como mirar el bosque
// de noche. Todo muy suave para no tapar el tablero.
@Composable
private fun FondoBosque() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val azar = Random(20261224)

        // Resplandor suave de luna en la esquina superior.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFF5EFD0).copy(alpha = 0.16f),
                    Color.Transparent
                ),
                center = Offset(w * 0.85f, h * 0.08f),
                radius = w * 0.75f
            )
        )
        // Luna pálida con halo.
        drawCircle(
            color = Color(0xFFF5EFD0).copy(alpha = 0.18f),
            radius = 34.dp.toPx(),
            center = Offset(w * 0.85f, h * 0.08f)
        )
        drawCircle(
            color = Color(0xFFF5EFD0).copy(alpha = 0.85f),
            radius = 22.dp.toPx(),
            center = Offset(w * 0.85f, h * 0.08f)
        )

        // Luciérnagas doradas y verdes flotando.
        repeat(70) {
            val x = azar.nextFloat() * w
            val y = azar.nextFloat() * h * 0.85f
            val r = 1f + azar.nextFloat() * 2.2f
            val alfa = 0.15f + azar.nextFloat() * 0.5f
            val color = if (azar.nextFloat() < 0.55f) {
                Color(0xFFD4AF37)
            } else {
                Color(0xFF95D5B2)
            }
            drawCircle(color.copy(alpha = alfa * 0.35f), r * 2.6f, Offset(x, y))
            drawCircle(color.copy(alpha = alfa), r, Offset(x, y))
        }

        // Niebla suave en dos franjas, apenas visible.
        drawOval(
            color = Color(0xFFB7D8C2).copy(alpha = 0.07f),
            topLeft = Offset(-w * 0.15f, h * 0.30f),
            size = androidx.compose.ui.geometry.Size(w * 1.3f, h * 0.09f)
        )
        drawOval(
            color = Color(0xFFB7D8C2).copy(alpha = 0.05f),
            topLeft = Offset(-w * 0.10f, h * 0.62f),
            size = androidx.compose.ui.geometry.Size(w * 1.2f, h * 0.08f)
        )

        // Pinos oscuros en la parte baja, en dos filas:
        // la de atrás más clara y alta, la de adelante
        // más oscura, para dar profundidad.
        fun pinos(baseY: Float, altoMin: Float, altoMax: Float, color: Color, semilla: Int) {
            val azarPinos = Random(semilla)
            var x = -20f
            while (x < w + 20f) {
                val anchoPino = 34f + azarPinos.nextFloat() * 30f
                val altoPino = altoMin + azarPinos.nextFloat() * (altoMax - altoMin)
                // Tres triángulos apilados forman el pino.
                for (nivel in 0..2) {
                    val anchoNivel = anchoPino * (1f - nivel * 0.22f)
                    val baseNivel = baseY - altoPino * nivel * 0.26f
                    val puntaY = baseNivel - altoPino * 0.52f
                    val camino = androidx.compose.ui.graphics.Path().apply {
                        moveTo(x - anchoNivel / 2f, baseNivel)
                        lineTo(x + anchoNivel / 2f, baseNivel)
                        lineTo(x, puntaY)
                        close()
                    }
                    drawPath(camino, color)
                }
                x += anchoPino * 0.62f
            }
        }
        pinos(h, h * 0.10f, h * 0.17f, Color(0xFF0E2E1F).copy(alpha = 0.75f), 7)
        pinos(h, h * 0.06f, h * 0.11f, Color(0xFF06150E).copy(alpha = 0.9f), 13)
    }
}
