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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin

// Textura real de peluche generada en código (sin imágenes externas)
private val cachePeluche = mutableMapOf<Long, androidx.compose.ui.graphics.ImageBitmap>()

internal fun texturaPeluche(colorBase: Color): androidx.compose.ui.graphics.ImageBitmap {
    val clave = colorBase.value.toLong()
    cachePeluche[clave]?.let { return it }

    val tam = 256
    val bmp = Bitmap.createBitmap(tam, tam, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val rnd = Random(clave.toInt() + 1234)

    val rBase = (colorBase.red * 255).toInt().coerceIn(0, 255)
    val gBase = (colorBase.green * 255).toInt().coerceIn(0, 255)
    val bBase = (colorBase.blue * 255).toInt().coerceIn(0, 255)
    canvas.drawColor(android.graphics.Color.rgb(rBase, gBase, bBase))

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.style = Paint.Style.STROKE
    paint.strokeCap = Paint.Cap.ROUND

    // Miles de pelitos finos en 3 tonos (brillo, medio, sombra)
    for (i in 0 until 4200) {
        val x = rnd.nextFloat() * tam
        val y = rnd.nextFloat() * tam
        val largo = 8f + rnd.nextFloat() * 18f
        // Dirección mayormente hacia abajo para dar caída de felpa
        val ang = Math.toRadians(65.0 + rnd.nextFloat() * 50.0)
        val dx = (cos(ang) * largo).toFloat()
        val dy = (sin(ang) * largo).toFloat()
        val cx = x + dx * 0.5f + (rnd.nextFloat() - 0.5f) * 6f
        val cy = y + dy * 0.5f + (rnd.nextFloat() - 0.5f) * 6f

        val path = Path()
        path.moveTo(x, y)
        path.quadTo(cx, cy, x + dx, y + dy)

        when (rnd.nextInt(3)) {
            0 -> {
                // Pelito claro (brillo)
                paint.color = android.graphics.Color.argb(
                    130,
                    (rBase + (255 - rBase) * 0.65f).toInt(),
                    (gBase + (255 - gBase) * 0.65f).toInt(),
                    (bBase + (255 - bBase) * 0.65f).toInt()
                )
            }
            1 -> {
                // Pelito base ligeramente más claro/oscuro
                paint.color = android.graphics.Color.argb(
                    110,
                    (rBase * 0.95f).toInt(),
                    (gBase * 0.92f).toInt(),
                    (bBase * 0.95f).toInt()
                )
            }
            else -> {
                // Pelito sombra
                paint.color = android.graphics.Color.argb(
                    125,
                    (rBase * 0.58f).toInt(),
                    (gBase * 0.45f).toInt(),
                    (bBase * 0.68f).toInt()
                )
            }
        }
        paint.strokeWidth = 1.0f + rnd.nextFloat() * 1.8f
        canvas.drawPath(path, paint)
    }

    val img = bmp.asImageBitmap()
    cachePeluche[clave] = img
    return img
}

internal fun DrawScope.dibujarCosturaBlanca(
    insetPx: Float,
    radioPx: Float,
    grosorPx: Float = 1.8.dp.toPx(),
    alpha: Float = 0.92f
) {
    val ancho = size.width - insetPx * 2f
    val alto = size.height - insetPx * 2f
    if (ancho <= 0f || alto <= 0f) return
    val r = (radioPx - insetPx).coerceAtLeast(0f)
    val guion = 6.dp.toPx()
    val espacio = 5.dp.toPx()

    // Sombra leve bajo la costura
    drawRoundRect(
        color = Color(0xFF3F0069).copy(alpha = 0.25f * alpha),
        topLeft = Offset(insetPx, insetPx + 1.2.dp.toPx()),
        size = Size(ancho, alto),
        cornerRadius = CornerRadius(r, r),
        style = Stroke(
            width = grosorPx,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(guion, espacio), 0f)
        )
    )
    // Hilo blanco
    drawRoundRect(
        color = Color.White.copy(alpha = alpha),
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

// Fondo completo de peluche lila con volumen de cojín y costura en el borde
@Composable
internal fun FondoPeluche(colorFondo: Color = Color(0xFFD699FF)) {
    val textura = remember { texturaPeluche(colorFondo) }
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shader = ImageShader(textura, TileMode.Mirror, TileMode.Mirror)
        drawRect(brush = ShaderBrush(shader))

        // Luz de cojín arriba y sombra suave en esquinas
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.25f),
                radius = size.width * 0.95f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color(0xFF5A1A80).copy(alpha = 0.28f)),
                center = Offset(size.width * 0.5f, size.height * 0.55f),
                radius = size.width * 1.15f
            )
        )
        // Costura blanca alrededor de toda la pantalla
        dibujarCosturaBlanca(
            insetPx = 12.dp.toPx(),
            radioPx = 28.dp.toPx(),
            grosorPx = 2.dp.toPx(),
            alpha = 0.65f
        )
    }
}

// Modificador para convertir cualquier botón/tarjeta en cojín de peluche
internal fun Modifier.pelucheCojin(
    colorBase: Color,
    radioDp: Int,
    elevacion: Dp = 8.dp,
    conCostura: Boolean = true
): Modifier {
    val forma = RoundedCornerShape(radioDp.dp)
    val textura = texturaPeluche(colorBase)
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
                cornerRadius = CornerRadius(r, r)
            )
            // Volumen: brillo arriba, sombra abajo
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.42f),
                    0.42f to Color.Transparent,
                    0.72f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.18f)
                ),
                cornerRadius = CornerRadius(r, r)
            )
            // Línea de brillo superior
            drawLine(
                color = Color.White.copy(alpha = 0.55f),
                start = Offset(size.width * 0.18f, 4.dp.toPx()),
                end = Offset(size.width * 0.82f, 4.dp.toPx()),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            if (conCostura) {
                dibujarCosturaBlanca(
                    insetPx = 6.dp.toPx(),
                    radioPx = r,
                    grosorPx = 2.dp.toPx()
                )
            }
        }
}

// Botón circular de peluche (para el logo "?" y botón de menú)
@Composable
internal fun BotonPelucheRedondo(
    texto: String,
    colorBase: Color,
    tamanoDp: Int = 64,
    fontSizeSp: Int = 26,
    colorTexto: Color = Color(0xFF3F0069),
    onClick: (() -> Unit)? = null
) {
    val forma = CircleShape
    val textura = texturaPeluche(colorBase)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(tamanoDp.dp)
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
                    brush = ShaderBrush(ImageShader(textura, TileMode.Mirror, TileMode.Mirror))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            Color.White.copy(alpha = 0.45f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.18f)
                        ),
                        center = Offset(size.width * 0.42f, size.height * 0.35f),
                        radius = size.width * 0.65f
                    )
                )
                val inset = 5.dp.toPx()
                drawCircle(
                    color = Color.White.copy(alpha = 0.92f),
                    radius = (size.minDimension / 2f) - inset,
                    style = Stroke(
                        width = 1.8.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(5.dp.toPx(), 4.dp.toPx()), 0f
                        )
                    )
                )
            }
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

// Selector WiFi Local / Online estilo cojines
@Composable
internal fun SelectorPeluche(
    izquierda: String,
    derecha: String,
    esIzquierda: Boolean,
    colorActivo: Color,
    colorInactivo: Color,
    onIzquierda: () -> Unit,
    onDerecha: () -> Unit
) {
    val forma = RoundedCornerShape(24.dp)
    val texturaRosa = remember { texturaPeluche(colorInactivo) }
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
                dibujarCosturaBlanca(5.dp.toPx(), 24.dp.toPx(), 1.8.dp.toPx())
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
                        if (esIzquierda) Modifier.pelucheCojin(colorActivo, 20, 4.dp)
                        else Modifier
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
                        if (!esIzquierda) Modifier.pelucheCojin(colorActivo, 20, 4.dp)
                        else Modifier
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
