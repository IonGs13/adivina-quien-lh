package com.jugador.adivinaquien.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

// ============================================================
// TEXTURAS PELUCHE COMO IMAGEN (prototipo 4.1, solo inicio)
// Las texturas van dentro de la app como .webp.b64 en
// assets/texturas, igual que las fuentes y las imágenes de
// personajes, porque el repo se sube como texto. Si una
// textura no se puede leer, se usa la textura dibujada en
// código de siempre (superficiePeluche), sin romper nada.
// ============================================================

private val cacheTexturasFoto = mutableMapOf<String, ImageBitmap?>()

// Nombres válidos: fondo, cian, rosa, rosa_claro, campo.
@Composable
internal fun rememberTexturaPelucheFoto(nombre: String?): ImageBitmap? {
    val context = LocalContext.current
    return remember(nombre) {
        if (nombre == null) {
            null
        } else if (cacheTexturasFoto.containsKey(nombre)) {
            cacheTexturasFoto[nombre]
        } else {
            val resultado = try {
                val base64 = context.assets
                    .open("texturas/plush_$nombre.webp.b64")
                    .bufferedReader()
                    .use { it.readText() }
                val bytes = Base64.decode(base64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?.asImageBitmap()
            } catch (e: Exception) {
                null
            }
            cacheTexturasFoto[nombre] = resultado
            resultado
        }
    }
}

// Superficie tipo cojín con textura de peluche fotográfica:
// foto repetida en espejo, luz arriba, sombra abajo, brillo
// superior y costura punteada. Sin foto, cae a la dibujada.
internal fun Modifier.superficiePelucheFoto(
    textura: ImageBitmap?,
    colorBase: Color,
    radioDp: Int,
    elevacion: Dp = 8.dp,
    mostrarCostura: Boolean = true
): Modifier {
    if (textura == null) {
        return superficiePeluche(
            colorBase = colorBase,
            radioDp = radioDp,
            elevacion = elevacion,
            mostrarCostura = mostrarCostura
        )
    }
    val forma = RoundedCornerShape(radioDp.dp)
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
                brush = ShaderBrush(
                    ImageShader(textura, TileMode.Mirror, TileMode.Mirror)
                ),
                cornerRadius = CornerRadius(r, r)
            )
            // Volumen de cojín: luz arriba, sombra abajo.
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.38f),
                    0.35f to Color.Transparent,
                    0.70f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.20f)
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
