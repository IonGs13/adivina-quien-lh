package com.jugador.adivinaquien.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jugador.adivinaquien.ui.theme.Temas
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random as KotlinRandom

internal val FondoA: Color get() = Temas.actual.background
internal val FondoB: Color get() = Temas.actual.fondoSecundario
internal val Tarjeta: Color get() = Temas.actual.surface
internal val Dorado: Color get() = Temas.actual.border
internal val Morado: Color get() = Temas.actual.primary
internal val Esmeralda: Color get() = Temas.actual.secondary
internal val TextoSuave: Color get() = Temas.actual.textSecondary
internal val AcentoTurno: Color get() = Temas.actual.colorTurno

private fun Color.mixWith(other: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = red + (other.red - red) * f,
        green = green + (other.green - green) * f,
        blue = blue + (other.blue - blue) * f,
        alpha = alpha + (other.alpha - alpha) * f
    )
}

// ============================================================
// TEXTURA PELUCHE
// ============================================================
private val cacheTexturaPeluche = mutableMapOf<Long, androidx.compose.ui.graphics.ImageBitmap>()

private fun obtenerTexturaPeluche(colorBase: Color): androidx.compose.ui.graphics.ImageBitmap {
    val clave = colorBase.value.toLong()
    cacheTexturaPeluche[clave]?.let { return it }

    val tam = 256
    val bmp = Bitmap.createBitmap(tam, tam, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val rnd = Random(clave + 777L)

    val rBase = (colorBase.red * 255f).toInt().coerceIn(0, 255)
    val gBase = (colorBase.green * 255f).toInt().coerceIn(0, 255)
    val bBase = (colorBase.blue * 255f).toInt().coerceIn(0, 255)

    canvas.drawColor(android.graphics.Color.rgb(rBase, gBase, bBase))

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.style = Paint.Style.STROKE
    paint.strokeCap = Paint.Cap.ROUND

    for (i in 0 until 4200) {
        val x = rnd.nextFloat() * tam
        val y = rnd.nextFloat() * tam
        val largo = 9f + rnd.nextFloat() * 17f
        val ang = Math.toRadians(60.0 + rnd.nextFloat() * 55.0)
        val dx = (cos(ang) * largo).toFloat()
        val dy = (sin(ang) * largo).toFloat()
        val cx = x + dx * 0.5f + (rnd.nextFloat() - 0.5f) * 6f
        val cy = y + dy * 0.5f + (rnd.nextFloat() - 0.5f) * 6f

        val path = Path()
        path.moveTo(x, y)
        path.quadTo(cx, cy, x + dx, y + dy)

        when (rnd.nextInt(3)) {
            0 -> {
                paint.color = android.graphics.Color.argb(
                    125,
                    (rBase + (255 - rBase) * 0.68f).toInt().coerceIn(0, 255),
                    (gBase + (255 - gBase) * 0.68f).toInt().coerceIn(0, 255),
                    (bBase + (255 - bBase) * 0.68f).toInt().coerceIn(0, 255)
                )
            }
            1 -> {
                paint.color = android.graphics.Color.argb(
                    105,
                    (rBase * 0.96f).toInt().coerceIn(0, 255),
                    (gBase * 0.92f).toInt().coerceIn(0, 255),
                    (bBase * 0.96f).toInt().coerceIn(0, 255)
                )
            }
            else -> {
                paint.color = android.graphics.Color.argb(
                    120,
                    (rBase * 0.58f).toInt().coerceIn(0, 255),
                    (gBase * 0.42f).toInt().coerceIn(0, 255),
                    (bBase * 0.66f).toInt().coerceIn(0, 255)
                )
            }
        }
        paint.strokeWidth = 1.0f + rnd.nextFloat() * 1.8f
        canvas.drawPath(path, paint)
    }

    val resultado = bmp.asImageBitmap()
    cacheTexturaPeluche[clave] = resultado
    return resultado
}

internal fun DrawScope.dibujarCosturaPeluche(
    insetPx: Float,
    radioPx: Float,
    color: Color,
    grosorPx: Float,
    alphaSombra: Float = 0.25f
) {
    val ancho = size.width - insetPx * 2f
    val alto = size.height - insetPx * 2f
    if (ancho <= 0f || alto <= 0f) return
    val r = (radioPx - insetPx).coerceAtLeast(0f)
    val guion = 6.dp.toPx()
    val espacio = 5.dp.toPx()

    if (alphaSombra > 0f) {
        drawRoundRect(
            color = Color(0xFF3F0069).copy(alpha = alphaSombra),
            topLeft = Offset(insetPx, insetPx + 1.2.dp.toPx()),
            size = Size(ancho, alto),
            cornerRadius = CornerRadius(r, r),
            style = Stroke(
                width = grosorPx,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(guion, espacio), 0f)
            )
        )
    }
    drawRoundRect(
        color = color,
        topLeft = Offset(insetPx, insetPx),
        size = Size(ancho, alto),
        cornerRadius = CornerRadius(r, r),
        style = Stroke(
            width = grosorPx,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(guion, espacio), 0f)
        )
    )
}

internal fun Modifier.superficiePeluche(
    colorBase: Color,
    radioDp: Int,
    elevacion: Dp = 8.dp,
    mostrarCostura: Boolean = true
): Modifier {
    val forma = RoundedCornerShape(radioDp.dp)
    val textura = obtenerTexturaPeluche(colorBase)
    return this
        .shadow(
            elevation = elevacion,
            shape = forma,
            ambientColor = Color(0xFF7B2FA8),
            spotColor = Color(0xFF5A1A80)
        )
        .clip(forma)
        .drawBehind {
            val r = radioDp.dp.toPx()
            drawRoundRect(color = colorBase, cornerRadius = CornerRadius(r, r))
            drawRoundRect(
                brush = ShaderBrush(ImageShader(textura, TileMode.Mirror, TileMode.Mirror)),
                cornerRadius = CornerRadius(r, r),
                alpha = 0.92f
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.44f),
                    0.40f to Color.Transparent,
                    0.72f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.18f)
                ),
                cornerRadius = CornerRadius(r, r)
            )
            drawLine(
                color = Color.White.copy(alpha = 0.55f),
                start = Offset(size.width * 0.18f, 4.dp.toPx()),
                end = Offset(size.width * 0.82f, 4.dp.toPx()),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            if (mostrarCostura) {
                dibujarCosturaPeluche(
                    insetPx = 6.dp.toPx(),
                    radioPx = r,
                    color = Color.White.copy(alpha = 0.92f),
                    grosorPx = 1.8.dp.toPx()
                )
            }
        }
}

// ============================================================
// FONDO GENERAL
// ============================================================
@Composable
internal fun FondoJuego(
    prototipoPlushFoto: Boolean = false,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(FondoA, FondoB)))
    ) {
        if (Temas.actual.fondoTexturizado) {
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
        if (Temas.actual.esSansTill) {
            FondoPorcelana()
        }
        if (Temas.actual.esPeluche) {
            val texturaFoto = rememberTexturaPelucheFoto(
                if (prototipoPlushFoto) "fondo" else null
            )
            val textura = texturaFoto
                ?: remember { obtenerTexturaPeluche(FondoA) }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val furBrush = ShaderBrush(
                    ImageShader(textura, TileMode.Mirror, TileMode.Mirror)
                )
                drawRect(brush = furBrush, alpha = 0.98f)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.28f),
                        radius = size.width * 0.95f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color(0xFF5A1A80).copy(alpha = 0.26f)),
                        center = Offset(size.width * 0.5f, size.height * 0.55f),
                        radius = size.width * 1.15f
                    )
                )
                dibujarCosturaPeluche(
                    insetPx = 10.dp.toPx(),
                    radioPx = 28.dp.toPx(),
                    color = Color.White.copy(alpha = 0.65f),
                    grosorPx = 2.dp.toPx(),
                    alphaSombra = 0.15f
                )
            }
        }
        if (Temas.actual.esMorana) {
            FondoMorana()
        }
        if (Temas.actual.esBosque) {
            FondoBosque()
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            content()
        }
    }
}

// ============================================================
// FONDO MORANA
// ============================================================
@Composable
private fun FondoMorana() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val azar = KotlinRandom(20261223)

        repeat(170) {
            val x = azar.nextFloat() * w
            val y = azar.nextFloat() * h * 0.55f
            val r = 0.8f + azar.nextFloat() * 1.9f
            val alfa = 0.25f + azar.nextFloat() * 0.65f
            drawCircle(color = Color(0xFFEDE9FE).copy(alpha = alfa), radius = r, center = Offset(x, y))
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
                startAngle = 15f, sweepAngle = 150f, useCenter = false,
                topLeft = Offset(centroCupula.x - radio, centroCupula.y - radio),
                size = Size(radio * 2f, radio * 2f),
                style = Stroke(width = 5f)
            )
            drawArc(
                color = Color(0xFF8B5CF6).copy(alpha = 0.16f),
                startAngle = 15f, sweepAngle = 150f, useCenter = false,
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
            drawLine(color = Color(0xFF2A1660).copy(alpha = 0.8f), start = centroCupula, end = fin, strokeWidth = 4.5f)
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
                            color = tono.copy(alpha = 0.35f + azar.nextFloat() * 0.55f),
                            topLeft = Offset(xEdificio + 5f + cx * 16f, h - altoEdificio + 7f + fy * 20f),
                            size = Size(4.5f, 6f)
                        )
                    }
                }
            }
            xEdificio += anchoEdificio + w * 0.012f
        }
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color(0xFF7C3AED).copy(alpha = 0.20f)),
                startY = baseCiudad, endY = h
            ),
            topLeft = Offset(0f, baseCiudad),
            size = Size(w, h - baseCiudad)
        )
        repeat(46) {
            val x = azar.nextFloat() * w
            val y = h * 0.82f + azar.nextFloat() * h * 0.17f
            drawCircle(
                color = Color(0xFFC084FC).copy(alpha = 0.3f + azar.nextFloat() * 0.6f),
                radius = 1.2f + azar.nextFloat() * 2.2f,
                center = Offset(x, y)
            )
        }
    }
}

private fun DrawScope.hojasMorana(esquina: Offset, direccion: Float, azar: KotlinRandom) {
    val w = size.width
    repeat(16) { i ->
        val angulo = direccion + (i - 8) * 9f + azar.nextFloat() * 6f
        val largo = w * (0.16f + azar.nextFloat() * 0.22f)
        val ancho = largo * 0.30f
        val rad = angulo * PI / 180.0
        val centro = Offset(
            esquina.x + (largo * 0.5f * cos(rad)).toFloat(),
            esquina.y + (largo * 0.5f * sin(rad)).toFloat()
        )
        val colorHoja = if (i % 3 == 0) Color(0xFF2E1065) else Color(0xFF123524)
        rotate(degrees = angulo, pivot = centro) {
            drawOval(
                color = colorHoja.copy(alpha = 0.75f),
                topLeft = Offset(centro.x - largo / 2f, centro.y - ancho / 2f),
                size = Size(largo, ancho)
            )
        }
    }
}

// ============================================================
// FONDO BOSQUE
// ============================================================
@Composable
private fun FondoBosque() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val azar = KotlinRandom(20261224)

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF143D2B).copy(alpha = 0.55f),
                    Color(0xFF071A12).copy(alpha = 0.85f)
                )
            )
        )
        repeat(28) { i ->
            val x = (i / 27f) * w + (azar.nextFloat() - 0.5f) * 24f
            val alto = h * (0.35f + azar.nextFloat() * 0.35f)
            val ancho = w * (0.14f + azar.nextFloat() * 0.10f)
            val color = if (i % 2 == 0) {
                Color(0xFF0B2419).copy(alpha = 0.65f)
            } else {
                Color(0xFF133828).copy(alpha = 0.45f)
            }
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(x, h - alto)
                lineTo(x - ancho, h)
                lineTo(x + ancho, h)
                close()
            }
            drawPath(path = path, color = color)
        }
        repeat(40) {
            val x = azar.nextFloat() * w
            val y = h * 0.35f + azar.nextFloat() * h * 0.60f
            drawCircle(
                color = Color(0xFFB7F5C8).copy(alpha = 0.25f + azar.nextFloat() * 0.55f),
                radius = 1.5f + azar.nextFloat() * 2.5f,
                center = Offset(x, y)
            )
        }
    }
}

// ============================================================
// INSIGNIAS
// ============================================================
@Composable
internal fun Insignia(texto: String, color: Color = Temas.actual.border) {
    val forma = RoundedCornerShape(Temas.actual.buttonRadiusDp.dp)
    if (Temas.actual.esSansTill) {
        Box(
            modifier = Modifier
                .superficiePorcelana(
                    radioDp = Temas.actual.buttonRadiusDp,
                    elevacion = 3.dp,
                    esPrincipal = false
                )
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text(
                texto,
                color = Temas.actual.textSecondary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    } else if (Temas.actual.esPeluche) {
        Box(
            modifier = Modifier
                .superficiePeluche(
                    colorBase = color.mixWith(Color.White, 0.25f),
                    radioDp = Temas.actual.buttonRadiusDp,
                    elevacion = 4.dp
                )
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text(
                texto,
                color = Color(0xFF3F0069),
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

// ============================================================
// BOTÓN PRINCIPAL
// ============================================================
@Composable
internal fun BotonPrincipal(
    texto: String,
    enabled: Boolean = true,
    color: Color = Temas.actual.primary,
    alturaDp: Int = 54,
    texturaFoto: String? = null,
    onClick: () -> Unit
) {
    val forma = RoundedCornerShape(Temas.actual.buttonRadiusDp.dp)
    val esPeluche = Temas.actual.esPeluche
    val esMorana = Temas.actual.esMorana
    val esSansTill = Temas.actual.esSansTill
    val texturaBotonFoto = rememberTexturaPelucheFoto(
        if (esPeluche) texturaFoto else null
    )
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (esMorana || esPeluche || esSansTill) Color.Transparent else color,
            contentColor = if (esPeluche) Color(0xFF06166B) else Temas.actual.onPrimary,
            disabledContainerColor = if (esMorana || esPeluche || esSansTill) Color.Transparent else Tarjeta,
            disabledContentColor = TextoSuave
        ),
        shape = forma,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(alturaDp.dp)
            .then(
                when {
                    esSansTill -> Modifier.superficiePorcelana(
                        radioDp = Temas.actual.buttonRadiusDp,
                        elevacion = if (enabled) 7.dp else 2.dp,
                        esPrincipal = enabled
                    )
                    esPeluche && texturaFoto != null ->
                        Modifier.superficiePelucheFoto(
                            textura = if (enabled) texturaBotonFoto else null,
                            colorBase = if (enabled) color else Color(0xFFD7B8F0),
                            radioDp = Temas.actual.buttonRadiusDp,
                            elevacion = if (enabled) 9.dp else 2.dp
                        )
                    esPeluche -> Modifier.superficiePeluche(
                        colorBase = if (enabled) color else Color(0xFFD7B8F0),
                        radioDp = Temas.actual.buttonRadiusDp,
                        elevacion = if (enabled) 9.dp else 2.dp
                    )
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
                                    listOf(Color(0xFF5B21B6), Color(0xFF9333EA), Color(0xFFA855F7))
                                )
                            } else {
                                Brush.horizontalGradient(listOf(Tarjeta, Tarjeta))
                            }
                        )
                    else -> Modifier
                }
            )
    ) {
        Text(
            texto,
            fontWeight = FontWeight.Bold,
            fontSize = if (esPeluche) 16.sp else 14.sp
        )
    }
}

// ============================================================
// BOTÓN SECUNDARIO
// ============================================================
@Composable
internal fun BotonSecundario(
    texto: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val forma = RoundedCornerShape(Temas.actual.buttonRadiusDp.dp)
    if (Temas.actual.esSansTill) {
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
                .superficiePorcelana(
                    radioDp = Temas.actual.buttonRadiusDp,
                    elevacion = if (enabled) 5.dp else 2.dp,
                    esPrincipal = false
                )
        ) {
            Text(texto, fontWeight = FontWeight.Bold)
        }
    } else if (Temas.actual.esPeluche) {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            shape = forma,
            border = null,
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color.Transparent,
                contentColor = Color(0xFF3F0069),
                disabledContainerColor = Color.Transparent,
                disabledContentColor = TextoSuave
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .superficiePeluche(
                    colorBase = Temas.actual.surface,
                    radioDp = Temas.actual.buttonRadiusDp,
                    elevacion = if (enabled) 8.dp else 2.dp
                )
        ) {
            Text(texto, fontWeight = FontWeight.Bold)
        }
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

// ============================================================
// COMPONENTES PELUCHE
// ============================================================
@Composable
internal fun BotonPelucheRedondo(
    texto: String,
    colorBase: Color,
    tamanoDp: Int = 62,
    fontSizeSp: Int = 26,
    colorTexto: Color = Color(0xFF3F0069),
    texturaFoto: String? = null,
    onClick: (() -> Unit)? = null
) {
    val forma = CircleShape
    val texturaFotoBitmap = rememberTexturaPelucheFoto(
        if (Temas.actual.esPeluche) texturaFoto else null
    )
    val textura = texturaFotoBitmap
        ?: remember(colorBase) { obtenerTexturaPeluche(colorBase) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(tamanoDp.dp)
            .then(
                if (Temas.actual.esPeluche) {
                    Modifier
                        .shadow(
                            elevation = 8.dp,
                            shape = forma,
                            ambientColor = Color(0xFF7B2FA8),
                            spotColor = Color(0xFF5A1A80)
                        )
                        .clip(forma)
                        .drawBehind {
                            drawCircle(color = colorBase)
                            drawCircle(
                                brush = ShaderBrush(ImageShader(textura, TileMode.Mirror, TileMode.Mirror)),
                                alpha = 0.95f
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.45f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.16f)
                                    ),
                                    center = Offset(size.width * 0.42f, size.height * 0.35f),
                                    radius = size.width * 0.65f
                                )
                            )
                            val inset = 5.dp.toPx()
                            drawCircle(
                                color = Color.White.copy(alpha = 0.90f),
                                radius = (size.minDimension / 2f) - inset,
                                style = Stroke(
                                    width = 1.8.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(
                                        floatArrayOf(5.dp.toPx(), 4.dp.toPx()), 0f
                                    )
                                )
                            )
                        }
                } else {
                    Modifier
                        .clip(forma)
                        .background(colorBase)
                        .border(2.dp, Temas.actual.border, forma)
                }
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = onClick
                    )
                } else Modifier
            )
    ) {
        Text(
            text = texto,
            color = colorTexto,
            fontSize = fontSizeSp.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
internal fun SelectorPeluche(
    izquierda: String,
    derecha: String,
    esIzquierda: Boolean,
    colorActivo: Color = Color(0xFF00FFFF),
    colorInactivo: Color = Color(0xFFFF8AF1),
    foto: Boolean = false,
    onIzquierda: () -> Unit,
    onDerecha: () -> Unit
) {
    val forma = RoundedCornerShape(24.dp)
    val texturaRosaFoto = rememberTexturaPelucheFoto(if (foto) "rosa" else null)
    val texturaCianFoto = rememberTexturaPelucheFoto(if (foto) "cian" else null)
    val texturaRosa = texturaRosaFoto
        ?: remember(colorInactivo) { obtenerTexturaPeluche(colorInactivo) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .shadow(5.dp, forma, ambientColor = Color(0xFF7B2FA8), spotColor = Color(0xFF5A1A80))
            .clip(forma)
            .drawBehind {
                drawRoundRect(color = colorInactivo, cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()))
                drawRoundRect(
                    brush = ShaderBrush(ImageShader(texturaRosa, TileMode.Mirror, TileMode.Mirror)),
                    cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx())
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.30f),
                        1f to Color.Black.copy(alpha = 0.10f)
                    ),
                    cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx())
                )
                dibujarCosturaPeluche(
                    insetPx = 5.dp.toPx(),
                    radioPx = 24.dp.toPx(),
                    color = Color.White.copy(alpha = 0.90f),
                    grosorPx = 1.8.dp.toPx()
                )
            }
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .padding(4.dp)
                    .then(
                        if (esIzquierda) {
                            if (foto) {
                                Modifier.superficiePelucheFoto(
                                    textura = texturaCianFoto,
                                    colorBase = colorActivo,
                                    radioDp = 20,
                                    elevacion = 4.dp
                                )
                            } else {
                                Modifier.superficiePeluche(colorBase = colorActivo, radioDp = 20, elevacion = 4.dp)
                            }
                        } else Modifier
                    )
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = onIzquierda
                    )
            ) {
                Text(
                    izquierda,
                    color = if (esIzquierda) Color.White else Color(0xFF3F0069),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .padding(4.dp)
                    .then(
                        if (!esIzquierda) {
                            if (foto) {
                                Modifier.superficiePelucheFoto(
                                    textura = texturaCianFoto,
                                    colorBase = colorActivo,
                                    radioDp = 20,
                                    elevacion = 4.dp
                                )
                            } else {
                                Modifier.superficiePeluche(colorBase = colorActivo, radioDp = 20, elevacion = 4.dp)
                            }
                        } else Modifier
                    )
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = onDerecha
                    )
            ) {
                Text(
                    derecha,
                    color = if (!esIzquierda) Color.White else Color(0xFF3F0069),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
internal fun CampoNombrePeluche(
    valor: String,
    etiqueta: String,
    foto: Boolean = false,
    onValueChange: (String) -> Unit
) {
    val forma = RoundedCornerShape(16.dp)
    val texturaFoto = rememberTexturaPelucheFoto(if (foto) "campo" else null)
    val textura = texturaFoto
        ?: remember { obtenerTexturaPeluche(Color(0xFFE6BAFF)) }
    TextField(
        value = valor,
        onValueChange = onValueChange,
        label = {
            Text(etiqueta, color = Color(0xFF08107A), fontWeight = FontWeight.Bold)
        },
        singleLine = true,
        shape = forma,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = if (Temas.actual.esPeluche) Color(0xFFE6BAFF) else Temas.actual.surface,
            unfocusedContainerColor = if (Temas.actual.esPeluche) Color(0xFFE6BAFF) else Temas.actual.surface,
            focusedTextColor = Color(0xFF3F0069),
            unfocusedTextColor = Color(0xFF3F0069),
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        ),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (Temas.actual.esPeluche) {
                    Modifier.drawBehind {
                        drawRoundRect(
                            brush = ShaderBrush(ImageShader(textura, TileMode.Mirror, TileMode.Mirror)),
                            cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                            alpha = if (texturaFoto != null) 0.85f else 0.30f
                        )
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.14f),
                                0.35f to Color.Transparent,
                                1f to Color.White.copy(alpha = 0.28f)
                            ),
                            cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
                        )
                        drawRoundRect(
                            color = Color(0xFF06166B).copy(alpha = 0.85f),
                            topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                            size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()),
                            cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                            style = Stroke(
                                width = 1.8.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(
                                    floatArrayOf(5.dp.toPx(), 4.dp.toPx()), 0f
                                )
                            )
                        )
                    }
                } else Modifier
            )
    )
}
