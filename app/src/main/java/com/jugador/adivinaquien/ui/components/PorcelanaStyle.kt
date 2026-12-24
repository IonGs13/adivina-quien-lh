package com.jugador.adivinaquien.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ============================================================
// FONDO PORCELANA MARFIL CON LUZ SUAVE
// ============================================================
@Composable
internal fun FondoPorcelana() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFF7F2E9),
                    Color(0xFFF1E9DC),
                    Color(0xFFE7DDCC)
                )
            )
        )
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.55f),
                    Color.Transparent,
                    Color(0xFFD8C7AE).copy(alpha = 0.25f)
                ),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height)
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.50f),
                    Color.Transparent,
                    Color(0xFFCBB89B).copy(alpha = 0.22f)
                ),
                center = Offset(size.width * 0.5f, size.height * 0.34f),
                radius = size.width * 1.05f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0xFFBFA988).copy(alpha = 0.18f)
                ),
                center = Offset(size.width * 0.5f, size.height * 0.5f),
                radius = size.width * 1.1f
            )
        )
    }
}

// ============================================================
// ESQUINAS ORNAMENTADAS DORADAS
// ============================================================
private fun DrawScope.dibujarEsquinasDoradas(
    inset: Float,
    color: Color
) {
    val w = size.width
    val h = size.height
    val largo = 14.dp.toPx()
    val trazo = 1.4.dp.toPx()

    fun esquina(x: Float, y: Float, dx: Float, dy: Float) {
        drawLine(
            color = color,
            start = Offset(x, y),
            end = Offset(x, y + dy * largo),
            strokeWidth = trazo,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(x, y),
            end = Offset(x + dx * largo, y),
            strokeWidth = trazo,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = color,
            radius = 1.4.dp.toPx(),
            center = Offset(x + dx * 5.dp.toPx(), y + dy * 5.dp.toPx())
        )
    }

    val x1 = inset + 4.dp.toPx()
    val y1 = inset + 4.dp.toPx()
    val x2 = w - inset - 4.dp.toPx()
    val y2 = h - inset - 4.dp.toPx()

    esquina(x1, y1, 1f, 1f)
    esquina(x2, y1, -1f, 1f)
    esquina(x1, y2, 1f, -1f)
    esquina(x2, y2, -1f, -1f)
}

// ============================================================
// SUPERFICIE DE PORCELANA 3D CON DOBLE BORDE DORADO
// ============================================================
internal fun Modifier.superficiePorcelana(
    radioDp: Int = 14,
    elevacion: Dp = 7.dp,
    esPrincipal: Boolean = true,
    esOscuro: Boolean = false
): Modifier {
    val forma = RoundedCornerShape(radioDp.dp)
    return this
        .shadow(
            elevation = elevacion,
            shape = forma,
            ambientColor = Color(0xFF9E8867),
            spotColor = Color(0xFF8A7350)
        )
        .clip(forma)
        .drawBehind {
            val r = radioDp.dp.toPx()

            if (esOscuro) {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            Color(0xFFEDE4D5),
                            Color(0xFFE2D6C3),
                            Color(0xFFD7C9B2)
                        )
                    ),
                    cornerRadius = CornerRadius(r, r)
                )
            } else {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        0f to Color(0xFFFFFFFF),
                        0.45f to Color(0xFFFFFDF9),
                        0.85f to Color(0xFFF3ECE0),
                        1f to Color(0xFFE7DCCB)
                    ),
                    cornerRadius = CornerRadius(r, r)
                )
            }

            drawRoundRect(
                brush = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (esPrincipal) 0.85f else 0.65f),
                    0.42f to Color.White.copy(alpha = 0.18f),
                    0.43f to Color.Transparent,
                    1f to Color.Transparent
                ),
                cornerRadius = CornerRadius(r, r)
            )

            drawRoundRect(
                brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.75f to Color.Transparent,
                    1f to Color(0xFFBFA982).copy(alpha = 0.42f)
                ),
                cornerRadius = CornerRadius(r, r)
            )

            drawLine(
                color = Color.White.copy(alpha = 0.92f),
                start = Offset(r * 0.8f, 2.2.dp.toPx()),
                end = Offset(size.width - r * 0.8f, 2.2.dp.toPx()),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )

            val dorado = Color(0xFFC2A064)
            val doradoClaro = Color(0xFFDFC696)
            drawRoundRect(
                color = dorado,
                topLeft = Offset(1.2.dp.toPx(), 1.2.dp.toPx()),
                size = Size(size.width - 2.4.dp.toPx(), size.height - 2.4.dp.toPx()),
                cornerRadius = CornerRadius(r, r),
                style = Stroke(width = if (esPrincipal) 2.dp.toPx() else 1.5.dp.toPx())
            )
            val inset2 = 4.5.dp.toPx()
            val r2 = (r - inset2).coerceAtLeast(0f)
            drawRoundRect(
                color = doradoClaro.copy(alpha = 0.75f),
                topLeft = Offset(inset2, inset2),
                size = Size(size.width - inset2 * 2f, size.height - inset2 * 2f),
                cornerRadius = CornerRadius(r2, r2),
                style = Stroke(width = 0.8.dp.toPx())
            )

            dibujarEsquinasDoradas(
                inset = 4.dp.toPx(),
                color = Color(0xFFB89352).copy(alpha = 0.85f)
            )
        }
}

// ============================================================
// LOGO REDONDO DE PORCELANA
// ============================================================
@Composable
internal fun BotonPorcelanaRedondo(
    texto: String,
    tamanoDp: Int = 74,
    fontSizeSp: Int = 32,
    onClick: (() -> Unit)? = null
) {
    val forma = CircleShape
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(tamanoDp.dp)
            .shadow(
                elevation = 7.dp,
                shape = forma,
                ambientColor = Color(0xFF9E8867),
                spotColor = Color(0xFF8A7350)
            )
            .clip(forma)
            .drawBehind {
                drawCircle(
                    brush = Brush.verticalGradient(
                        listOf(
                            Color(0xFFFFFFFF),
                            Color(0xFFF9F4EB),
                            Color(0xFFE5D9C5)
                        )
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.95f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.42f, size.height * 0.28f),
                        radius = size.width * 0.55f
                    )
                )
                drawCircle(
                    color = Color(0xFFC2A064),
                    radius = (size.minDimension / 2f) - 1.5.dp.toPx(),
                    style = Stroke(width = 2.2.dp.toPx())
                )
                drawCircle(
                    color = Color(0xFFDFC696).copy(alpha = 0.75f),
                    radius = (size.minDimension / 2f) - 5.dp.toPx(),
                    style = Stroke(width = 0.9.dp.toPx())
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
            color = Color(0xFF7A5C34),
            fontSize = fontSizeSp.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

// ============================================================
// SELECTOR WIFI LOCAL / ONLINE DE PORCELANA
// ============================================================
@Composable
internal fun SelectorPorcelana(
    izquierda: String,
    derecha: String,
    esIzquierda: Boolean,
    onIzquierda: () -> Unit,
    onDerecha: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .superficiePorcelana(
                    radioDp = 12,
                    elevacion = if (esIzquierda) 6.dp else 3.dp,
                    esPrincipal = esIzquierda
                )
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onIzquierda
                )
        ) {
            Text(
                izquierda,
                color = if (esIzquierda) Color(0xFF4A3520) else Color(0xFF8C765A),
                fontWeight = if (esIzquierda) FontWeight.ExtraBold else FontWeight.SemiBold,
                fontSize = 14.sp
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .superficiePorcelana(
                    radioDp = 12,
                    elevacion = if (!esIzquierda) 6.dp else 3.dp,
                    esPrincipal = !esIzquierda
                )
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onDerecha
                )
        ) {
            Text(
                derecha,
                color = if (!esIzquierda) Color(0xFF4A3520) else Color(0xFF8C765A),
                fontWeight = if (!esIzquierda) FontWeight.ExtraBold else FontWeight.SemiBold,
                fontSize = 14.sp
            )
        }
    }
}

// ============================================================
// CAMPO DE TEXTO PORCELANA
// ============================================================
@Composable
internal fun CampoTextoPorcelana(
    valor: String,
    etiqueta: String,
    isError: Boolean = false,
    supportingText: (@Composable () -> Unit)? = null,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = valor,
        onValueChange = onValueChange,
        label = {
            Text(
                etiqueta,
                color = Color(0xFF7A6448),
                fontWeight = FontWeight.SemiBold
            )
        },
        singleLine = true,
        isError = isError,
        supportingText = supportingText,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color(0xFFFFFDF9),
            unfocusedContainerColor = Color(0xFFFFFCF6),
            focusedTextColor = Color(0xFF4A3520),
            unfocusedTextColor = Color(0xFF4A3520),
            focusedBorderColor = Color(0xFFC2A064),
            unfocusedBorderColor = Color(0xFFC2A064).copy(alpha = 0.75f),
            cursorColor = Color(0xFFB89352)
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(12.dp),
                ambientColor = Color(0xFF9E8867),
                spotColor = Color(0xFF8A7350)
            )
    )
}
